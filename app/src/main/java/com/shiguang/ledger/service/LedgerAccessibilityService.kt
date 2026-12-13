package com.shiguang.ledger.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.annotation.RequiresApi
import com.shiguang.ledger.ocr.UiNode
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 只做两件事：读当前窗口的文字、在用户主动点击时截一张图。
 *
 * 不在后台监听内容，不模拟点击，不读输入框 —— [onAccessibilityEvent] 是空的，
 * 所有读取都由用户点悬浮球触发。
 *
 * **只读「当前活动的应用窗口」**。这一条是准确率的前提：一旦把状态栏、通知栏、
 * 输入法、别的应用残留窗口一起读进来，"中国移动"、"14:14"、"73.2 K/s" 就会混进
 * 候选里，商户名和金额都会认错。
 */
class LedgerAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var inst: LedgerAccessibilityService? = null

        /** 服务已连上（能真正读屏） */
        fun isRunning(): Boolean = inst != null

        /** 拿到当前连着的服务实例，没连上返回 null */
        fun current(): LedgerAccessibilityService? = inst

        /** 用户是否在系统设置里勾选了本服务（勾了但没连上也返回 true） */
        fun isEnabled(ctx: Context): Boolean {
            val expected = ComponentName(ctx, LedgerAccessibilityService::class.java)
            val raw = runCatching {
                Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            }.getOrNull() ?: return false
            val a = expected.flattenToString()
            val b = expected.flattenToShortString()
            return raw.split(':').any { it.equals(a, true) || it.equals(b, true) }
        }

        /** 系统界面（状态栏、导航栏、通知栏）的包名，一律不读 */
        private const val SYSTEM_UI = "com.android.systemui"
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        inst = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (inst === this) inst = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (inst === this) inst = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 故意留空：不在后台抓任何东西
    }

    override fun onInterrupt() {}

    /** 当前屏幕的像素高度，给解析器判断"金额在页面上半部"用 */
    fun screenHeight(): Int = resources.displayMetrics.heightPixels

    fun screenWidth(): Int = resources.displayMetrics.widthPixels

    /** 当前读到的是谁家的页面，用来在确认卡上标来源 */
    fun foregroundPackage(): String? = runCatching { pickRoot()?.packageName?.toString() }.getOrNull()

    /**
     * 当前活动窗口属于哪个应用。和 [foregroundPackage] 的区别：这里不做过滤，
     * 本 App 自己的包名也会返回（用来判断「你现在就停在账本里」）。
     */
    fun activePackage(): String? {
        val wins = runCatching { windows }.getOrNull().orEmpty()
        val appWins = wins.filter { w ->
            runCatching { w.type == AccessibilityWindowInfo.TYPE_APPLICATION }.getOrDefault(false)
        }
        val chosen = appWins.firstOrNull { runCatching { it.isActive }.getOrDefault(false) }
            ?: appWins.firstOrNull()
        return runCatching { chosen?.root?.packageName?.toString() }.getOrNull()
    }

    /**
     * 把当前页面能读到的文字连同位置一起吐出来，最多 400 块，防止极端页面把主线程卡住。
     *
     * 读不到（页面是纯自绘、或被防截屏保护）时返回空列表，由调用方降级到 OCR。
     */
    fun dumpNodes(): List<UiNode> {
        val root = pickRoot() ?: return emptyList()
        val out = ArrayList<UiNode>(96)
        collect(root, out, 0)
        return out
    }

    /**
     * 挑出「当前活动的应用窗口」的根节点。
     * 明确排除：状态栏/导航栏/通知栏（systemui）、输入法、悬浮窗、以及本 App 自己。
     */
    private fun pickRoot(): AccessibilityNodeInfo? {
        val myPkg = packageName
        val wins = runCatching { windows }.getOrNull().orEmpty()

        val appWins = wins.filter { w ->
            runCatching { w.type == AccessibilityWindowInfo.TYPE_APPLICATION }.getOrDefault(false)
        }
        val chosen = appWins.firstOrNull { runCatching { it.isActive }.getOrDefault(false) }
            ?: appWins.firstOrNull()

        val root = runCatching { chosen?.root }.getOrNull()
            ?: runCatching { rootInActiveWindow }.getOrNull()
            ?: return null

        val pkg = runCatching { root.packageName?.toString() }.getOrNull()
        // 自己的窗口不读：确认卡、设置页都在前台时没必要自我识别
        if (pkg == null || pkg == myPkg || pkg == SYSTEM_UI) return null
        return root
    }

    private fun collect(node: AccessibilityNodeInfo?, out: MutableList<UiNode>, depth: Int) {
        if (node == null || depth > 30 || out.size >= 400) return

        val visible = runCatching { node.isVisibleToUser }.getOrDefault(true)
        if (visible) {
            val t = runCatching { node.text?.toString() }.getOrNull()?.trim()
                ?: runCatching { node.contentDescription?.toString() }.getOrNull()?.trim()
            if (!t.isNullOrBlank() && t.length <= 200) {
                val r = Rect()
                runCatching { node.getBoundsInScreen(r) }
                if (r.width() > 0 && r.height() > 0) {
                    // 「同一块文字同一个位置」只留一条
                    val dup = out.any { it.text == t && it.left == r.left && it.top == r.top }
                    if (!dup) out.add(UiNode(t, r.left, r.top, r.right, r.bottom))
                }
            }
        }

        val n = runCatching { node.childCount }.getOrDefault(0)
        for (i in 0 until n) {
            if (out.size >= 400) return
            val c = runCatching { node.getChild(i) }.getOrNull() ?: continue
            collect(c, out, depth + 1)
        }
    }

    /**
     * 截一张当前屏幕。API 30+ 才有，且被 FLAG_SECURE 的页面会返回 null。
     * 注意系统有节流：连续两次调用间隔太短会直接失败。
     */
    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun captureScreen(): Bitmap? = suspendCancellableCoroutine { cont ->
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        val hb = result.hardwareBuffer
                        val bmp = try {
                            Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                                ?.copy(Bitmap.Config.ARGB_8888, false)
                        } catch (t: Throwable) {
                            null
                        } finally {
                            runCatching { hb.close() }
                        }
                        if (cont.isActive) cont.resume(bmp)
                    }

                    override fun onFailure(errorCode: Int) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            )
        } catch (t: Throwable) {
            if (cont.isActive) cont.resume(null)
        }
    }
}

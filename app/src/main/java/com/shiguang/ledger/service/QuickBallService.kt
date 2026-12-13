package com.shiguang.ledger.service

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.shiguang.ledger.R
import com.shiguang.ledger.data.prefs.QuickPrefs
import com.shiguang.ledger.ocr.ScreenAnalyzer
import com.shiguang.ledger.ui.component.ballStyleOf
import com.shiguang.ledger.ui.page.quick.QuickConfirmActivity
import com.shiguang.ledger.ui.page.quick.QuickSettingsActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/**
 * 一键记账的悬浮球。
 *
 * 交互：
 * - 拖动可以挪位置，松手自动吸附到左右边缘
 * - 贴边后 1.5 秒自动收进去，只露一道 24dp 的边
 * - 收进去时点一下 → 只是滑出来（不识别），要再点一下才识别。这样贴边那条窄边
 *   就不会因为误触直接弹确认卡
 */
class QuickBallService : Service() {

    companion object {
        private const val CHANNEL = "quick_record"
        private const val NOTIF_ID = 1001

        /** 贴边收起后露在屏幕内的宽度。13dp 太窄，手指点不准，加宽到 24dp */
        private const val EDGE_VISIBLE_DP = 24f

        /** 收起状态的透明度：别太淡，不然看着像没有东西 */
        private const val EDGE_ALPHA = 0.72f

        /** 贴边时点一下滑出来之后，隔多久再自动收回去 */
        private const val RE_COLLAPSE_MS = 4_000L

        fun start(ctx: Context) {
            val i = Intent(ctx, QuickBallService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(i)
            } else {
                ctx.startService(i)
            }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, QuickBallService::class.java))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var wm: WindowManager
    private var ball: TextView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var cfg = QuickPrefs.Ball()

    private var busy = false
    /** 只在本次服务里提示一次「再点一下」，不烦人 */
    private var expandHinted = false
    private var edgeHidden = false
    private var hiddenForCard = false
    private var touchSlop = 8
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false
    private var downAt = 0L
    private var pulse: ObjectAnimator? = null
    private val collapseTask = Runnable { ball?.let { collapse(it) } }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        QuickBus.hideBall = { hideForCard() }
        QuickBus.showBall = { showAfterCard() }
        scope.launch {
            QuickPrefs.flow(this@QuickBallService).collect { c ->
                val wasNull = ball == null
                cfg = c
                when {
                    !c.enabled -> removeBall()
                    wasNull -> attachBall()
                    else -> applyConfig()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        QuickBus.hideBall = null
        QuickBus.showBall = null
        handler.removeCallbacksAndMessages(null)
        pulse?.cancel()
        removeBall()
        scope.cancel()
        super.onDestroy()
    }

    // ---------------- 前台通知 ----------------

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL,
                getString(R.string.quick_channel_name),
                NotificationManager.IMPORTANCE_MIN
            )
            ch.setShowBadge(false)
            ch.enableVibration(false)
            nm.createNotificationChannel(ch)
        }
        val tap = PendingIntent.getActivity(
            this, 0,
            Intent(this, QuickSettingsActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_quick_notif)
            .setContentTitle(getString(R.string.quick_notif_title))
            .setContentText(getString(R.string.quick_notif_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(tap)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    // ---------------- 悬浮球视图 ----------------

    private fun sizePx(): Int = when (cfg.size) {
        0 -> dp(38f)
        2 -> dp(54f)
        else -> dp(46f)
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()

    private fun edgeVisiblePx(): Int = dp(EDGE_VISIBLE_DP)

    private fun attachBall() {
        if (ball != null) return
        val size = sizePx()
        val metrics = resources.displayMetrics
        val v = TextView(this)
        v.gravity = Gravity.CENTER
        v.includeFontPadding = false
        v.elevation = dp(6f).toFloat()
        styleBall(v)
        v.setOnTouchListener(touch)

        val params = WindowManager.LayoutParams(
            size, size,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (cfg.side == 0) 0 else metrics.widthPixels - size
            y = if (cfg.posY >= 0) cfg.posY.coerceIn(0, metrics.heightPixels - size)
            else (metrics.heightPixels * 0.42f).toInt()
            alpha = cfg.alpha
        }

        val ok = runCatching { wm.addView(v, params) }.isSuccess
        if (!ok) {
            toast("悬浮窗权限没给，球显示不出来")
            return
        }
        ball = v
        lp = params
        // 贴边状态开局就收进去
        if (cfg.edgeHide) {
            handler.postDelayed(collapseTask, 1200)
        }
    }

    private fun removeBall() {
        val v = ball ?: return
        handler.removeCallbacks(collapseTask)
        runCatching { wm.removeView(v) }
        ball = null
        lp = null
        edgeHidden = false
    }

    /** 确认卡弹出时把球整个摘掉，不然会压住卡片上的按钮 */
    private fun hideForCard() {
        val v = ball ?: return
        if (hiddenForCard) return
        hiddenForCard = true
        handler.removeCallbacks(collapseTask)
        runCatching { wm.removeView(v) }
        // 兜底：万一卡片没回调到，15 秒后自己回来
        handler.postDelayed({ showAfterCard() }, 15_000)
    }

    private fun showAfterCard() {
        val v = ball ?: return
        val p = lp ?: return
        if (!hiddenForCard) return
        hiddenForCard = false
        runCatching { wm.addView(v, p) }
        if (cfg.edgeHide) handler.postDelayed(collapseTask, 1500)
    }

    private fun applyConfig() {
        if (hiddenForCard) return
        val v = ball ?: return
        val p = lp ?: return
        styleBall(v)
        val size = sizePx()
        p.width = size
        p.height = size
        p.alpha = if (edgeHidden) EDGE_ALPHA else cfg.alpha
        runCatching { wm.updateViewLayout(v, p) }
    }

    /** 按 [BALL_STYLES] 的规格画球，设置页的预览用的是同一张表 */
    private fun styleBall(v: TextView) {
        val spec = ballStyleOf(cfg.style)
        val bg = GradientDrawable()
        bg.shape = if (spec.round) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
        if (!spec.round) bg.cornerRadius = dp(spec.cornerDp).toFloat()
        if (spec.colors.size >= 2) {
            bg.orientation = GradientDrawable.Orientation.TOP_BOTTOM
            bg.colors = spec.colors.toIntArray()
        } else {
            bg.setColor(spec.colors.first())
        }
        if (spec.strokeDp > 0f) bg.setStroke(dp(spec.strokeDp), spec.strokeColor)

        v.text = spec.glyph
        v.setTextColor(spec.textColor)
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp() * spec.textScale)
        v.setTypeface(null, if (spec.bold) Typeface.BOLD else Typeface.NORMAL)
        v.background = bg
    }

    private fun textSp(): Float = when (cfg.size) {
        0 -> 15f
        2 -> 21f
        else -> 18f
    }

    // ---------------- 拖动 ----------------

    private val touch = View.OnTouchListener { v, e ->
        val p = lp ?: return@OnTouchListener false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handler.removeCallbacks(collapseTask)
                downRawX = e.rawX
                downRawY = e.rawY
                startX = p.x
                startY = p.y
                moved = false
                downAt = SystemClock.uptimeMillis()
                v.animate().alpha(1f).setDuration(120).start()
                true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = (e.rawX - downRawX).toInt()
                val dy = (e.rawY - downRawY).toInt()
                if (!moved && (abs(dx) > touchSlop || abs(dy) > touchSlop)) moved = true
                if (moved) {
                    edgeHidden = false
                    p.x = startX + dx
                    p.y = (startY + dy).coerceIn(0, maxY())
                    runCatching { wm.updateViewLayout(v, p) }
                }
                true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val quick = SystemClock.uptimeMillis() - downAt < 500
                if (!moved && quick) {
                    onTap(v)
                } else {
                    snap(v)
                }
                // 先把状态定下来再同步透明度，否则贴边状态下点一下会先暗一下再亮起来
                v.animate().alpha(if (edgeHidden) EDGE_ALPHA else cfg.alpha).setDuration(140).start()
                true
            }

            else -> false
        }
    }

    private fun maxY(): Int {
        val size = sizePx()
        val h = resources.displayMetrics.heightPixels
        return (h - size).coerceAtLeast(0)
    }

    private fun snap(v: View) {
        val p = lp ?: return
        val w = resources.displayMetrics.widthPixels
        val size = sizePx()
        val toLeft = p.x + size / 2 < w / 2
        val target = if (toLeft) 0 else w - size
        animateX(v, target)
        p.y = p.y.coerceIn(0, maxY())
        scope.launch { QuickPrefs.savePlace(this@QuickBallService, p.y, if (toLeft) 0 else 1) }
        if (cfg.edgeHide) handler.postDelayed(collapseTask, 1500)
    }

    /** 收进边缘，只露一道边 */
    private fun collapse(v: View) {
        if (!cfg.edgeHide || edgeHidden || busy) return
        val p = lp ?: return
        val w = resources.displayMetrics.widthPixels
        val size = sizePx()
        val toLeft = p.x + size / 2 < w / 2
        edgeHidden = true
        v.animate().alpha(EDGE_ALPHA).setDuration(160).start()
        animateX(v, if (toLeft) -size + edgeVisiblePx() else w - edgeVisiblePx())
    }

    /** 从边缘滑出来 */
    private fun expand(v: View) {
        if (!edgeHidden) return
        val p = lp ?: return
        val w = resources.displayMetrics.widthPixels
        val size = sizePx()
        val toLeft = p.x + size / 2 < w / 2
        edgeHidden = false
        v.animate().alpha(cfg.alpha).setDuration(140).start()
        animateX(v, if (toLeft) 0 else w - size)
    }

    private fun animateX(v: View, target: Int) {
        val p = lp ?: return
        val from = p.x
        if (from == target) return
        handler.removeCallbacks(collapseTask)
        ValueAnimator.ofInt(from, target).apply {
            duration = 180
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                p.x = it.animatedValue as Int
                runCatching { wm.updateViewLayout(v, p) }
            }
            start()
        }
    }

    // ---------------- 点一下记账 ----------------

    private fun onTap(v: View) {
        if (busy) return
        if (cfg.vibrate) v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        if (edgeHidden) {
            // 贴边收起时这一下只负责把球滑出来，不识别。
            // 贴在边上只剩一条窄缝能点到，误触概率比正常点高得多，
            // 一下就把确认卡糊上来会打断用户手上正在干的事。
            expand(v)
            // animateX 会清掉原来的收起倒计时，这里重新挂一个（留够时间让用户点第二下）
            if (cfg.edgeHide) handler.postDelayed(collapseTask, RE_COLLAPSE_MS)
            if (!expandHinted) {
                expandHinted = true
                toast("球出来了，再点一下开始识别")
            }
            return
        }
        capture()
    }

    private fun capture() {
        if (busy) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            toast("截图识别需要 Android 11 及以上")
            return
        }
        if (!LedgerAccessibilityService.isRunning()) {
            toast(if (LedgerAccessibilityService.isEnabled(this)) "无障碍服务还没连上，稍等一下再点" else "先打开「无障碍服务」才能读屏")
            if (!LedgerAccessibilityService.isEnabled(this)) {
                startActivity(
                    Intent(this, QuickSettingsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }
        busy = true
        setBusy(true)
        scope.launch {
            // 提醒一次：识别已经改成默认走 AI，但还没填 Key 时只能退回本地规则
            val aiCfg = runCatching { QuickPrefs.aiNow(this@QuickBallService) }.getOrNull()
            if (aiCfg?.enabled == true && aiCfg.apiKey.isBlank()) {
                toast("还没填 API Key，这次先用本地识别")
            }
            // 兜底超时：文本路由 9s + 视觉兜底 14s + 截图 OCR，30 秒还没回来一定是出了问题，
            // 这时候宁可让用户手动补，也不能把球卡死在转圈状态
            val r = withTimeoutOrNull(30_000) { ScreenAnalyzer.analyze(this@QuickBallService) }
                ?: ScreenAnalyzer.Result(null, false, "这一页读得太慢，先手动记一笔吧")
            busy = false
            setBusy(false)
            val p = r.parsed
            hideForCard()
            val intent = Intent(this@QuickBallService, QuickConfirmActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(QuickConfirmActivity.EXTRA_AMOUNT, p?.amountCents ?: -1L)
                .putExtra(QuickConfirmActivity.EXTRA_MERCHANT, p?.merchant)
                .putExtra(QuickConfirmActivity.EXTRA_NOTE, p?.note)
                .putExtra(QuickConfirmActivity.EXTRA_PAY, p?.payMethod)
                .putExtra(QuickConfirmActivity.EXTRA_TIME, p?.occurredAt ?: System.currentTimeMillis())
                .putExtra(QuickConfirmActivity.EXTRA_SOURCE, p?.sourceLabel)
                .putExtra(QuickConfirmActivity.EXTRA_CATEGORY, p?.suggestCategory)
                .putExtra(QuickConfirmActivity.EXTRA_TYPE, p?.type ?: 0)
                .putExtra(QuickConfirmActivity.EXTRA_CONF, p?.confidence ?: 0)
                .putExtra(QuickConfirmActivity.EXTRA_USED_OCR, r.usedOcr)
                .putExtra(QuickConfirmActivity.EXTRA_AI_MODE, r.aiMode)
                .putExtra(QuickConfirmActivity.EXTRA_FAIL, r.failure)
            startActivity(intent)
        }
    }

    private fun setBusy(on: Boolean) {
        val v = ball ?: return
        pulse?.cancel()
        pulse = null
        if (on) {
            pulse = ObjectAnimator.ofFloat(v, View.ALPHA, 1f, 0.35f).apply {
                duration = 420
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                start()
            }
        } else {
            v.alpha = if (edgeHidden) EDGE_ALPHA else cfg.alpha
        }
    }

    private fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }
}

package com.shiguang.ledger.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 离线中文 OCR。模型随 APK 一起打包，不依赖 Google Play 服务，也不联网。
 *
 * 返回带坐标的行，而不是一串纯文本 —— 坐标是后面判断"哪一行是金额"、
 * "哪一块是商户"的唯一依据，丢了坐标识别率会掉一半。
 */
object MlKitOcr {

    private val client by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    suspend fun recognize(bitmap: Bitmap): List<UiNode> = suspendCancellableCoroutine { cont ->
        val image = try {
            InputImage.fromBitmap(bitmap, 0)
        } catch (t: Throwable) {
            if (cont.isActive) cont.resume(emptyList())
            return@suspendCancellableCoroutine
        }
        client.process(image)
            .addOnSuccessListener { result ->
                val out = ArrayList<UiNode>(96)
                for (block in result.textBlocks) {
                    for (line in block.lines) {
                        val t = (line.text ?: "").trim()
                        if (t.isEmpty()) continue
                        val box = line.boundingBox ?: block.boundingBox ?: continue
                        if (box.width() <= 0 || box.height() <= 0) continue
                        val dup = out.any { it.text == t && it.top == box.top }
                        if (!dup) out.add(UiNode(t, box.left, box.top, box.right, box.bottom))
                        if (out.size >= 400) break
                    }
                    if (out.size >= 400) break
                }
                if (cont.isActive) cont.resume(out)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(emptyList())
            }
    }
}

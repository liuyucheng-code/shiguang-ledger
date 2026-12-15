package com.shiguang.ledger.ocr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 一个够用的 OpenAI 兼容客户端（/chat/completions）。
 *
 * 故意不引 OkHttp / Retrofit：整条链路只发一个 POST，加两个库不划算，也会让包体再涨 1MB。
 * JSON 用系统自带的 org.json，不额外引 Gson。
 *
 * 所有失败都换成一句人话返回，绝不给调用方抛异常——识别链路上任何一处崩了都应该安静地退回本地规则。
 */
object LlmClient {

    data class Cfg(
        /** 不带 /chat/completions，例如 https://api.deepseek.com */
        val baseUrl: String,
        val apiKey: String,
        val model: String
    ) {
        val ready: Boolean get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()
    }

    data class Out(val text: String?, val error: String?)

    /** 单个币种的余额（字段值保持接口返回的字符串，如 "110.00"） */
    data class BalanceInfo(
        val currency: String,
        val total: String,
        val granted: String,
        val toppedUp: String
    )

    data class BalanceOut(
        val available: Boolean = false,
        val infos: List<BalanceInfo> = emptyList(),
        val error: String? = null
    )

    /**
     * 查账户余额：等价于
     * curl -s {baseUrl}/user/balance -H "Authorization: Bearer {apiKey}"
     *
     * 目前 DeepSeek 的 /user/balance 返回 { is_available, balance_infos: [...] }；
     * 换成别的 OpenAI 兼容服务时该地址可能 404，会返回一句人话的错误。
     */
    suspend fun balance(cfg: Cfg): BalanceOut = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            if (cfg.apiKey.isBlank()) return@withContext BalanceOut(error = "先填 API Key")
            val url = cfg.baseUrl.trimEnd('/') + "/user/balance"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey.trim()}")
                setRequestProperty("Accept", "application/json")
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty()
                val hint = if (code == 404) "（当前接口地址不支持余额查询）" else ""
                return@withContext BalanceOut(
                    error = "查询失败：接口返回 $code$hint${if (msg.isNotBlank()) "，${msg.take(80)}" else ""}"
                )
            }

            val root = runCatching { JSONObject(raw) }.getOrNull()
                ?: return@withContext BalanceOut(error = "查询失败：返回内容不是 JSON")
            val arr = root.optJSONArray("balance_infos") ?: JSONArray()
            val infos = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        BalanceInfo(
                            currency = o.optString("currency", ""),
                            total = o.optString("total_balance", "0"),
                            granted = o.optString("granted_balance", "0"),
                            toppedUp = o.optString("topped_up_balance", "0")
                        )
                    )
                }
            }
            if (infos.isEmpty()) return@withContext BalanceOut(error = "接口没有返回余额信息")
            BalanceOut(available = root.optBoolean("is_available", true), infos = infos, error = null)
        } catch (t: Throwable) {
            BalanceOut(error = "查询失败：${t.message?.take(80) ?: "网络请求失败"}")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    /**
     * 发一次对话请求，要求模型输出 JSON。
     *
     * @param imageJpegB64 传了就走多模态（image_url + base64 data URL）
     */
    suspend fun chat(
        cfg: Cfg,
        system: String,
        user: String,
        imageJpegB64: String? = null,
        maxTokens: Int = 400
    ): Out = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val body = JSONObject().apply {
                put("model", cfg.model)
                put("temperature", 0)
                put("max_tokens", maxTokens)
                put("stream", false)
                put("response_format", JSONObject().put("type", "json_object"))
                put(
                    "messages",
                    JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", system))
                        val content: Any = if (imageJpegB64 == null) {
                            user
                        } else {
                            JSONArray().apply {
                                put(JSONObject().put("type", "text").put("text", user))
                                put(
                                    JSONObject().put("type", "image_url").put(
                                        "image_url",
                                        JSONObject().put(
                                            "url",
                                            "data:image/jpeg;base64,$imageJpegB64"
                                        )
                                    )
                                )
                            }
                        }
                        put(JSONObject().put("role", "user").put("content", content))
                    }
                )
            }

            conn = (URL(cfg.baseUrl.trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty()
                return@withContext Out(null, "接口返回 $code${if (msg.isNotBlank()) "：${msg.take(80)}" else ""}")
            }

            val content = runCatching {
                JSONObject(raw).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content", "")
            }.getOrNull().orEmpty()

            // JSON 模式下模型偶尔会返回一串空格，这里当成失败，交给上层回退
            if (content.isBlank()) return@withContext Out(null, "模型没返回内容")
            Out(content, null)
        } catch (t: Throwable) {
            Out(null, t.message?.take(80) ?: "网络请求失败")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}

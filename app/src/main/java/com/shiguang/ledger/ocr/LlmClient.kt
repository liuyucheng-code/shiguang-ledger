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
 * 一个够用的 OpenAI 兼容客户端（/chat/completions），以及各家的余额查询。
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
        val model: String,
        /** 厂商 id，见 [AiProviders]；决定余额查询方式 */
        val provider: String = AiProviders.DEEPSEEK.id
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
        val error: String? = null,
        /** 该厂商没有公开的余额接口（不是出错，是查不了） */
        val unsupported: Boolean = false
    )

    // ---------------- 余额 ----------------

    /**
     * 查账户余额，按厂商走不同地址、解析不同结构：
     * - DeepSeek / 自定义：GET {baseUrl}/user/balance
     * - Kimi（Moonshot）：GET {baseUrl}/users/me/balance
     * - 硅基流动：GET {baseUrl}/user/info
     * - 通义千问 / 智谱：没有公开余额接口，直接返回 unsupported
     */
    suspend fun balance(cfg: Cfg): BalanceOut = withContext(Dispatchers.IO) {
        val p = AiProviders.byId(cfg.provider)
        if (p.balance == BalanceKind.NONE) {
            return@withContext BalanceOut(
                error = "${p.name}没有公开的余额查询接口，请到官网控制台查看",
                unsupported = true
            )
        }
        if (cfg.apiKey.isBlank()) return@withContext BalanceOut(error = "先填 API Key")

        val path = when (p.balance) {
            BalanceKind.DEEPSEEK -> "/user/balance"
            BalanceKind.MOONSHOT -> "/users/me/balance"
            BalanceKind.SILICONFLOW -> "/user/info"
            BalanceKind.NONE -> ""
        }
        val (code, raw) = httpGet(cfg.baseUrl.trimEnd('/') + path, cfg.apiKey.trim())
            ?: return@withContext BalanceOut(error = "查询失败：网络请求失败")

        if (code !in 200..299) {
            val msg = errMsg(raw)
            val hint = if (code == 404) "（当前接口地址不支持余额查询）" else ""
            return@withContext BalanceOut(
                error = "查询失败：接口返回 $code$hint${if (msg.isNotBlank()) "，${msg.take(80)}" else ""}"
            )
        }

        val root = runCatching { JSONObject(raw) }.getOrNull()
            ?: return@withContext BalanceOut(error = "查询失败：返回内容不是 JSON")

        when (p.balance) {
            BalanceKind.DEEPSEEK -> parseDeepSeek(root)
            BalanceKind.MOONSHOT -> parseMoonshot(root)
            BalanceKind.SILICONFLOW -> parseSiliconFlow(root, cfg.baseUrl)
            BalanceKind.NONE -> BalanceOut(error = "不支持", unsupported = true)
        }
    }

    /** DeepSeek：{ is_available, balance_infos: [{ currency, total_balance, granted_balance, topped_up_balance }] } */
    private fun parseDeepSeek(root: JSONObject): BalanceOut {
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
        if (infos.isEmpty()) return BalanceOut(error = "接口没有返回余额信息")
        return BalanceOut(available = root.optBoolean("is_available", true), infos = infos, error = null)
    }

    /** Kimi：{ code: 0, status: true, data: { available_balance, voucher_balance, cash_balance } }（单位：人民币元） */
    private fun parseMoonshot(root: JSONObject): BalanceOut {
        if (root.has("code") && root.optInt("code", -1) != 0) {
            val msg = root.optString("message", "").ifBlank { "code=${root.optInt("code")}" }
            return BalanceOut(error = "查询失败：$msg")
        }
        val data = root.optJSONObject("data") ?: return BalanceOut(error = "接口没有返回余额信息")
        val avail = data.optDouble("available_balance", Double.NaN)
        if (avail.isNaN()) return BalanceOut(error = "接口没有返回余额信息")
        val info = BalanceInfo(
            currency = "CNY",
            total = "%.2f".format(avail),
            granted = "%.2f".format(data.optDouble("voucher_balance", 0.0)),
            toppedUp = "%.2f".format(data.optDouble("cash_balance", 0.0))
        )
        return BalanceOut(available = avail > 0.0, infos = listOf(info), error = null)
    }

    /**
     * 硅基流动：{ code: 20000, data: { balance, chargeBalance, totalBalance } }
     * balance 是赠送/代金券，chargeBalance 是充值余额，totalBalance 是合计；
     * 国际站（api.siliconflow.com）是美元，国内站（api.siliconflow.cn）是人民币。
     */
    private fun parseSiliconFlow(root: JSONObject, baseUrl: String): BalanceOut {
        val code = root.optInt("code", -1)
        if (code != 20000) {
            val msg = root.optString("message", "").ifBlank { "code=$code" }
            return BalanceOut(error = "查询失败：$msg")
        }
        val data = root.optJSONObject("data") ?: return BalanceOut(error = "接口没有返回余额信息")
        val totalStr = data.optString("totalBalance", "").ifBlank { data.optString("chargeBalance", "") }
        if (totalStr.isBlank()) return BalanceOut(error = "接口没有返回余额信息")
        val total = totalStr.toDoubleOrNull() ?: 0.0
        val currency = if (baseUrl.lowercase().contains("siliconflow.com")) "USD" else "CNY"
        val info = BalanceInfo(
            currency = currency,
            total = totalStr,
            granted = data.optString("balance", "0").ifBlank { "0" },
            toppedUp = data.optString("chargeBalance", "0").ifBlank { "0" }
        )
        return BalanceOut(available = total > 0.0, infos = listOf(info), error = null)
    }

    /** @return (HTTP code, body)；网络异常返回 null */
    private fun httpGet(url: String, apiKey: String): Pair<Int, String>? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()
            code to raw
        } catch (t: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    /** 各家错误结构不一样：OpenAI 风格在 error.message，硅基流动在顶层 message */
    private fun errMsg(raw: String): String = runCatching {
        val o = JSONObject(raw)
        o.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            ?: o.optString("message").takeIf { it.isNotBlank() }
            ?: ""
    }.getOrDefault("")

    // ---------------- 对话 ----------------

    /**
     * 发一次对话请求，要求模型输出 JSON。
     *
     * 兼容处理：部分厂商 / 模型不认 response_format 或 temperature，第一次带 400/422 时
     * 去掉这两个字段再试一次，尽量让每家都能跑通。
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
        val first = chatOnce(cfg, system, user, imageJpegB64, maxTokens, relaxed = false)
        if (first.error == null) return@withContext first
        // 只有参数层面的 400/422 才值得换个精简请求体重试，401/404/超时直接返回
        if (first.error.startsWith("接口返回 400") || first.error.startsWith("接口返回 422")) {
            chatOnce(cfg, system, user, imageJpegB64, maxTokens, relaxed = true)
        } else {
            first
        }
    }

    private fun chatOnce(
        cfg: Cfg,
        system: String,
        user: String,
        imageJpegB64: String?,
        maxTokens: Int,
        relaxed: Boolean
    ): Out {
        var conn: HttpURLConnection? = null
        return try {
            val body = JSONObject().apply {
                put("model", cfg.model)
                if (!relaxed) {
                    put("temperature", 0)
                    put("response_format", JSONObject().put("type", "json_object"))
                }
                put("max_tokens", maxTokens)
                put("stream", false)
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
                val msg = errMsg(raw)
                return Out(null, "接口返回 $code${if (msg.isNotBlank()) "：${msg.take(80)}" else ""}")
            }

            val content = runCatching {
                JSONObject(raw).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content", "")
            }.getOrNull().orEmpty()

            // JSON 模式下模型偶尔会返回一串空格，这里当成失败，交给上层回退
            if (content.isBlank()) return Out(null, "模型没返回内容")
            Out(content, null)
        } catch (t: Throwable) {
            Out(null, t.message?.take(80) ?: "网络请求失败")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}

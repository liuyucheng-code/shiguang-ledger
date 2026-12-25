package com.shiguang.ledger.ocr

/** 余额查询方式：各家地址和返回结构都不一样，没有公开接口的标 NONE */
enum class BalanceKind { DEEPSEEK, MOONSHOT, SILICONFLOW, NONE }

/**
 * 一个可接入的模型厂商（都走 OpenAI 兼容的 /chat/completions）。
 * 选厂商只是带出默认接口地址、默认模型和候选模型，三个字段仍然可以手改。
 */
data class AiProvider(
    val id: String,
    val name: String,
    /** 不带 /chat/completions 的默认地址；自定义为空 */
    val baseUrl: String,
    val defaultModel: String,
    val models: List<String>,
    val balance: BalanceKind,
    val keyHint: String,
    val visionNote: String
)

object AiProviders {

    val DEEPSEEK = AiProvider(
        id = "deepseek",
        name = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-flash",
        models = listOf("deepseek-flash", "deepseek-v4-pro"),
        balance = BalanceKind.DEEPSEEK,
        keyHint = "sk-… 粘进来就行",
        visionNote = "deepseek-flash 原生支持识图"
    )

    val QWEN = AiProvider(
        id = "qwen",
        name = "通义千问",
        baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
        defaultModel = "qwen3.8-flash",
        models = listOf("qwen3.8-flash", "qwen3-vl-plus", "qwen4-max"),
        balance = BalanceKind.NONE,
        keyHint = "百炼 API Key（sk-…）",
        visionNote = "识图用 qwen3-vl-plus"
    )

    val KIMI = AiProvider(
        id = "kimi",
        name = "Kimi",
        baseUrl = "https://api.moonshot.cn/v1",
        defaultModel = "kimi-k2.6",
        models = listOf("kimi-k2.6", "kimi-k3", "kimi-k3.1-pro"),
        balance = BalanceKind.MOONSHOT,
        keyHint = "Moonshot API Key（sk-…）",
        visionNote = "识图用 kimi-k3 / kimi-k3.1-pro"
    )

    val GLM = AiProvider(
        id = "glm",
        name = "智谱 GLM",
        baseUrl = "https://open.bigmodel.cn/api/paas/v4",
        defaultModel = "glm-4.6v-flash",
        models = listOf("glm-4.6v-flash", "glm-4.6v", "glm-5.4"),
        balance = BalanceKind.NONE,
        keyHint = "智谱 API Key",
        visionNote = "glm-4.6v-flash 免费且支持识图"
    )

    val SILICONFLOW = AiProvider(
        id = "siliconflow",
        name = "硅基流动",
        baseUrl = "https://api.siliconflow.cn/v1",
        defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
        models = listOf("deepseek-ai/DeepSeek-V4.1-Flash", "Qwen/Qwen3.8-27B"),
        balance = BalanceKind.SILICONFLOW,
        keyHint = "硅基流动 API Key（sk-…）",
        visionNote = "选原生多模态模型才能识图（如 DeepSeek-V4.1-Flash）"
    )

    val CUSTOM = AiProvider(
        id = "custom",
        name = "自定义",
        baseUrl = "",
        defaultModel = "",
        models = emptyList(),
        balance = BalanceKind.DEEPSEEK,
        keyHint = "对应平台的 API Key",
        visionNote = "任何 OpenAI 兼容接口；余额查询按 DeepSeek 格式尝试"
    )

    val all: List<AiProvider> = listOf(DEEPSEEK, QWEN, KIMI, GLM, SILICONFLOW, CUSTOM)

    fun byId(id: String): AiProvider = all.firstOrNull { it.id == id } ?: DEEPSEEK

    /** 老配置没存厂商时，按接口地址认一下 */
    fun detect(baseUrl: String): AiProvider {
        val u = baseUrl.lowercase()
        return when {
            u.contains("dashscope") || u.contains("aliyuncs") -> QWEN
            u.contains("moonshot") || u.contains("kimi.ai") -> KIMI
            u.contains("bigmodel") -> GLM
            u.contains("siliconflow") -> SILICONFLOW
            else -> DEEPSEEK
        }
    }
}

package com.temizetiket.app.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gemini Nano (Android AICore) — ML Kit GenAI Prompt API.
 * Yalnızca desteklenen cihazlarda çalışır; model sistem tarafından yönetilir (APK küçük kalır).
 * NOT: Prompt API'nin doğrulanmış dilleri belgelerde İngilizce/Korece; Türkçe kalite cihazında test edilmeli.
 * Bağlam penceresi ~4000 token → istemler kısa tutulur.
 */
class GeminiNanoAssistant : AiAssistant {
    override val backend = AiBackend.GEMINI_NANO
    private val model by lazy { Generation.getClient() }

    override suspend fun status(): AiStatus = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> AiStatus.Ready(backend)
            FeatureStatus.DOWNLOADABLE -> AiStatus.NeedsModel(backend, "Gemini Nano indirilebilir")
            FeatureStatus.DOWNLOADING -> AiStatus.NeedsModel(backend, "Gemini Nano indiriliyor")
            else -> AiStatus.Unavailable("Bu cihaz Gemini Nano'yu desteklemiyor")
        }
    } catch (e: Exception) {
        AiStatus.Unavailable("Gemini Nano kontrolü başarısız: ${e.message}")
    }

    /** Model indirilebilir durumdaysa indirir; ilerleme baytlarla bildirilir. */
    suspend fun download(onProgress: (Long) -> Unit = {}): Boolean {
        var ok = false
        try {
            model.download().collect { s ->
                when (s) {
                    is DownloadStatus.DownloadProgress -> onProgress(s.totalBytesDownloaded)
                    is DownloadStatus.DownloadCompleted -> ok = true
                    is DownloadStatus.DownloadFailed -> ok = false
                    else -> Unit
                }
            }
        } catch (_: Exception) { ok = false }
        return ok
    }

    override suspend fun generate(system: String, user: String, maxOutputTokens: Int): String? = try {
        // Prompt API'de ayrı sistem talimatı alanı yok; talimat istemin başına eklenir.
        val prompt = "$system\n\n$user"
        withTimeoutOrNull(45_000) {
            val resp = model.generateContent(
                generateContentRequest(TextPart(prompt)) {
                    temperature = 0.2f
                    topK = 10
                    candidateCount = 1
                    this.maxOutputTokens = maxOutputTokens
                }
            )
            resp.candidates.firstOrNull()?.text
        }
    } catch (_: Exception) {
        null // kota, meşgul AICore, arka plan kısıtı vb.
    }
}

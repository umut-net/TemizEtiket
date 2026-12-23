package com.temizetiket.app.ai

/** Doğrulanmış yapay zeka çıktıları. Doğrulanamayan çıktı kullanıcıya ASLA gösterilmez. */
class AiPipeline(private val pick: suspend () -> AiAssistant?) {

    data class Explained(val text: String, val backend: AiBackend)
    data class Cleaned(val text: String, val backend: AiBackend)

    /** OCR metnini düzeltir; yalnızca harf hatası düzeltmelerini kabul eder (bkz. AiGuardrails). */
    suspend fun cleanOcr(rawOcr: String): Cleaned? {
        if (rawOcr.isBlank()) return null
        val ai = pick() ?: return null
        val out = ai.generate(Prompts.SYSTEM, Prompts.ocrCleanup(rawOcr), maxOutputTokens = 400)
        val ok = AiGuardrails.validateOcrCleanup(rawOcr, out) ?: return null
        return Cleaned(ok, ai.backend)
    }

    /** Deterministik sonucu sade Türkçe ile açıklar; uydurma sayı/E-kodu içeren çıktı reddedilir. */
    suspend fun explain(factSheet: String): Explained? {
        val ai = pick() ?: return null
        val out = ai.generate(Prompts.SYSTEM, Prompts.explain(factSheet), maxOutputTokens = 220)
        val ok = AiGuardrails.validateExplanation(factSheet, out) ?: return null
        return Explained(ok, ai.backend)
    }
}

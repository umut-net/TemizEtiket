package com.temizetiket.app.ai

enum class AiBackend { GEMINI_NANO, GEMMA }

sealed interface AiStatus {
    /** Model hazır. */
    data class Ready(val backend: AiBackend) : AiStatus
    /** Cihaz destekliyor ama model indirilmeli / içe aktarılmalı. */
    data class NeedsModel(val backend: AiBackend, val detail: String) : AiStatus
    /** Bu cihazda kullanılamıyor; uygulama yapay zekasız tam çalışır. */
    data class Unavailable(val reason: String) : AiStatus
}

/**
 * Cihaz içi dil modeli için en küçük arayüz. Arayüz bilerek "dar" tutuldu:
 * model yalnızca metin üretir; PUAN HESAPLAMAZ ve çıktısı [AiPipeline] içinde doğrulanmadan kullanılmaz.
 */
interface AiAssistant {
    val backend: AiBackend
    suspend fun status(): AiStatus

    /** Ham model çıktısını döndürür; hata/zaman aşımı/kota durumunda null. */
    suspend fun generate(system: String, user: String, maxOutputTokens: Int): String?

    fun close() {}
}

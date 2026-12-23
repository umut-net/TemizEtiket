package com.temizetiket.app.ai

import com.temizetiket.app.profile.Prefs

enum class AiPreference { AUTO, NANO, GEMMA, OFF }

/** Hangi yerel modelin kullanılacağına karar verir. Varsayılan: Gemini Nano hazırsa o, değilse Gemma, değilse yok. */
class AiRouter(
    private val nano: GeminiNanoAssistant,
    private val gemma: GemmaAssistant,
    private val prefs: Prefs,
) {
    suspend fun pick(): AiAssistant? {
        suspend fun ready(a: AiAssistant) = a.status() is AiStatus.Ready
        return when (prefs.aiPreference) {
            AiPreference.OFF -> null
            AiPreference.NANO -> nano.takeIf { ready(it) }
            AiPreference.GEMMA -> gemma.takeIf { ready(it) }
            AiPreference.AUTO -> nano.takeIf { ready(it) } ?: gemma.takeIf { ready(it) }
        }
    }

    suspend fun statuses(): Pair<AiStatus, AiStatus> = nano.status() to gemma.status()
}

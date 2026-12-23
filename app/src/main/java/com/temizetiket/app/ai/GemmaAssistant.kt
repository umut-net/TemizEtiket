package com.temizetiket.app.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gemma (LiteRT-LM). Gemini Nano'nun desteklemediği cihazlar için yedek.
 * Model dosyası [ModelStore] içinden yüklenir. Motor ilk kullanımda yüklenir (birkaç sn sürebilir)
 * ve bellekte tutulur; uygulama arka plana atıldığında [close] çağrılmalıdır.
 */
class GemmaAssistant(private val context: Context, private val store: ModelStore) : AiAssistant {
    override val backend = AiBackend.GEMMA
    private val lock = Mutex()
    private var engine: Engine? = null

    override suspend fun status(): AiStatus = when {
        !store.ramLooksSufficient() -> AiStatus.Unavailable("Yetersiz RAM (en az ~5 GB önerilir)")
        !store.isInstalled() -> AiStatus.NeedsModel(backend, "Gemma model dosyası (.litertlm) içe aktarılmalı")
        else -> AiStatus.Ready(backend)
    }

    private fun ensureEngine(): Engine {
        engine?.let { return it }
        val cfg = EngineConfig(
            modelPath = store.modelFile.absolutePath,
            backend = Backend.CPU(),            // en uyumlu seçenek; GPU için Backend.GPU() denenebilir
            cacheDir = context.cacheDir.path,   // 2. yüklemeyi hızlandırır
        )
        return Engine(cfg).also { it.initialize(); engine = it }
    }

    override suspend fun generate(system: String, user: String, maxOutputTokens: Int): String? =
        lock.withLock {
            withContext(Dispatchers.Default) {
                try {
                    withTimeoutOrNull(120_000) {
                        val conv = ensureEngine().createConversation(
                            ConversationConfig(
                                systemInstruction = Contents.of(system),
                                samplerConfig = SamplerConfig(topK = 10, topP = 0.95, temperature = 0.2),
                                maxOutputToken = maxOutputTokens,
                            )
                        )
                        conv.use { it.sendMessage(user).toString() }
                    }
                } catch (_: Throwable) {
                    null // OOM, bozuk model dosyası, yerel kütüphane hatası vb. → yapay zekasız devam
                }
            }
        }

    override fun close() {
        try { engine?.close() } catch (_: Throwable) {}
        engine = null
    }
}

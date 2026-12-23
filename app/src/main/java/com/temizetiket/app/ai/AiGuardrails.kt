package com.temizetiket.app.ai

import com.temizetiket.app.engine.Analysis
import com.temizetiket.app.engine.DisplayNote
import com.temizetiket.app.engine.Tier
import com.temizetiket.app.engine.TrText
import com.temizetiket.app.engine.Verdict

/** Küçük yerel modellerin uydurma (halüsinasyon) riskine karşı doğrulayıcılar ve istemler. */
object Prompts {
    const val SYSTEM =
        "You help consumers understand packaged-food labels in Turkey. " +
            "Use ONLY the facts given in the user message. " +
            "Never invent ingredients, numbers, E-numbers, health or medical claims, or product names. " +
            "Do not change the score; you may restate it. If something is not in the facts, say it is unknown. " +
            "Answer in Turkish, in plain words, at most 4 short sentences, no lists, no markdown."

    private const val MAX_OCR_CHARS = 2500

    fun ocrCleanup(rawOcr: String): String =
        "Task: The text below was read by OCR from a Turkish food label. Extract ONLY the ingredient list. " +
            "Fix obvious OCR character errors (for example 1/l/I, rn/m, 0/O, missing Turkish diacritics). " +
            "Do NOT translate. Do NOT add or remove ingredients. Keep E-numbers and percentages exactly as written. " +
            "Ignore the nutrition table and any other text. Output one ingredient per line and nothing else.\n\n" +
            "OCR TEXT:\n<<<\n" + rawOcr.take(MAX_OCR_CHARS) + "\n>>>"

    fun explain(factSheet: String): String =
        "FACTS:\n$factSheet\n\n" +
            "Task: Summarize for a shopper, in Turkish: why the product got this score, the one or two things to watch, " +
            "and one practical tip. If 'Profil uyarıları' exist, mention them first."
}

object FactSheet {
    private fun verdictTr(v: Verdict) = when (v) {
        Verdict.SAFE -> "TEMİZ"; Verdict.CAUTION -> "DİKKAT"; Verdict.RISKY -> "RİSKLİ"; Verdict.UNKNOWN -> "BELİRSİZ"
    }
    private fun tierTr(t: Tier) = when (t) { Tier.RISKY -> "riskli"; Tier.CAUTION -> "dikkat"; Tier.SAFE -> "doğal/güvenli" }
    private fun f(v: Double?, unit: String) = v?.let { String.format(java.util.Locale.US, "%.1f %s", it, unit) }

    fun build(a: Analysis, productName: String?, profileWarnings: List<String>): String {
        val sb = StringBuilder()
        sb.append("Ürün: ").append(productName ?: "bilinmiyor").append('\n')
        sb.append("Genel puan: ${a.score}/100 (${verdictTr(a.verdict)}). Kategori: ${a.breakdown.category}.\n")
        sb.append("Alt puanlar: temiz etiket ${a.breakdown.cleanLabel}, işlenmişlik ${a.breakdown.processing}")
        a.breakdown.nutrition?.let { sb.append(", besin $it") }
        sb.append('\n')
        a.novaEstimate?.let { sb.append("NOVA işlenmişlik grubu: ${it.group}${if (it.source != null) " (resmi)" else " (tahmini)"}\n") }
        a.nutriEstimate?.grade?.let { sb.append("Tahmini Nutri-Score: $it\n") }
        if (a.matched.isNotEmpty()) {
            sb.append("Tespit edilen bileşenler:\n")
            for (m in a.matched.take(12)) {
                sb.append("- ${m.item.display} [${tierTr(m.tier)}]: ${DisplayNote.of(m.item).take(140)}\n")
            }
        }
        val n = a.nutrition
        val nut = listOfNotNull(
            f(n.sugars, "g")?.let { "şeker $it" }, f(n.fat, "g")?.let { "yağ $it" },
            f(n.saturatedFat, "g")?.let { "doymuş yağ $it" }, f(n.salt, "g")?.let { "tuz $it" },
            f(n.proteins, "g")?.let { "protein $it" }, f(n.fiber, "g")?.let { "lif $it" },
        )
        if (nut.isNotEmpty()) sb.append("Besin (100 g/ml): ").append(nut.joinToString("; ")).append('\n')
        if (a.breakdown.issues.isNotEmpty()) sb.append("Puanı düşüren: ").append(a.breakdown.issues.joinToString("; ")).append('\n')
        if (a.breakdown.caps.isNotEmpty()) sb.append("Sınırlayıcı kurallar: ").append(a.breakdown.caps.joinToString("; ")).append('\n')
        if (a.breakdown.positives.isNotEmpty()) sb.append("Olumlu: ").append(a.breakdown.positives.joinToString("; ")).append('\n')
        if (profileWarnings.isNotEmpty()) sb.append("Profil uyarıları: ").append(profileWarnings.joinToString("; ")).append('\n')
        return sb.toString().trim()
    }
}

object AiGuardrails {
    private val WORD = Regex("[a-z]{4,}")
    private val NUM = Regex("\\d+(?:[.,]\\d+)?")
    private val ECODE = Regex("\\be\\s?-?\\d{3,4}[a-z]?\\b", RegexOption.IGNORE_CASE)
    private val BULLET = Regex("^[\\s\\-*•·\\d.)]+")

    /**
     * OCR temizleme çıktısını doğrular. Amaç: model yalnızca harf hatalarını düzeltsin,
     * ASLA yeni bileşen uydurmasın. Her çıktı kelimesi ham metindeki bir kelimeye yakın olmalı.
     * Başarılıysa "İçindekiler: a, b, c" biçiminde metin, değilse null döner.
     */
    fun validateOcrCleanup(rawOcr: String, modelOutput: String?): String? {
        if (modelOutput.isNullOrBlank() || modelOutput.length > 3000) return null
        val rawWords = WORD.findAll(TrText.normalize(rawOcr)).map { it.value }.toSet()
        if (rawWords.isEmpty()) return null
        val items = modelOutput.lines().map { it.replace(BULLET, "").trim() }.filter { it.length >= 2 }
        if (items.isEmpty()) return null
        var checked = 0
        var bad = 0
        var outWords = 0
        for (item in items) {
            for (w in WORD.findAll(TrText.normalize(item)).map { it.value }) {
                outWords++
                checked++
                val ok = rawWords.any { r ->
                    TrText.levenshtein(w, r) <= maxOf(1, w.length / 4) ||
                        (w.length >= 5 && r.length >= 5 && (r.contains(w) || w.contains(r)))
                }
                if (!ok) bad++
            }
        }
        val rawCount = WORD.findAll(TrText.normalize(rawOcr)).count()
        if (outWords > rawCount * 1.25 + 3) return null
        if (checked > 0 && bad.toDouble() / checked > 0.10) return null
        return "İçindekiler: " + items.joinToString(", ")
    }

    /**
     * Açıklama çıktısını doğrular: FactSheet'te geçmeyen sayı veya E-kodu içeriyorsa reddedilir.
     * Başarılıysa temizlenmiş metni, değilse null döner.
     */
    fun validateExplanation(factSheet: String, modelOutput: String?): String? {
        if (modelOutput.isNullOrBlank()) return null
        val text = modelOutput.replace(Regex("[*_#`>]+"), "").replace(Regex("\\s+"), " ").trim()
        if (text.length < 20 || text.length > 900) return null
        if (text.contains("http", ignoreCase = true)) return null
        fun nums(s: String) = NUM.findAll(s).map { it.value.replace(',', '.').trimEnd('0').trimEnd('.') }.toSet()
        val allowedNums = nums(factSheet)
        if (!nums(text).all { it in allowedNums }) return null
        fun ecodes(s: String) = ECODE.findAll(s).map { it.value.lowercase().replace(Regex("[\\s-]"), "") }.toSet()
        val allowedE = ecodes(factSheet)
        if (!ecodes(text).all { it in allowedE }) return null
        return text
    }
}

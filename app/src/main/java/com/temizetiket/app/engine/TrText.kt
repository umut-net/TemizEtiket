package com.temizetiket.app.engine

/**
 * Türkçe metin yardımcıları. JS motoruyla (temiz-etiket v9.1) birebir davranış için yazıldı.
 *
 * ÖNEMLİ: Türkçe büyük İ/I harfleri varsayılan lowercase ile yanlış katlanır
 * ("İ".lowercase() -> "i̇" iki karakter). Bu yüzden karakter karakter, UZUNLUĞU KORUYAN
 * bir katlama kullanıyoruz; böylece bulunan index'ler ham metinde birebir geçerli kalır.
 */
object TrText {
    private val NON_ALLOWED = Regex("[^a-z0-9\\s()%.,;:+-]")
    private val WS = Regex("\\s+")

    private fun foldChar(c: Char): Char = when (c) {
        'İ', 'ı', 'I' -> 'i'
        'Ç', 'ç' -> 'c'
        'Ğ', 'ğ' -> 'g'
        'Ö', 'ö' -> 'o'
        'Ş', 'ş' -> 's'
        'Ü', 'ü' -> 'u'
        else -> c.lowercaseChar()
    }

    /** Uzunluğu koruyan Türkçe katlama (küçük harf + aksan temizleme). */
    fun foldPreserveLength(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(foldChar(c))
        return sb.toString()
    }

    /** Eşleştirme için normalizasyon: katla, izinli olmayan karakterleri boşluğa çevir, boşlukları sıkıştır. */
    fun normalize(s: String?): String {
        if (s == null) return ""
        return NON_ALLOWED.replace(foldPreserveLength(s), " ").replace(WS, " ").trim()
    }

    /** JS'teki escapeRegExp: . * + ? ^ $ { } ( ) | [ ] \ karakterlerini kaçırır. */
    fun escapeRegExp(s: String): String {
        val sb = StringBuilder()
        for (c in s) {
            if (c in ".*+?^\${}()|[]\\") sb.append('\\')
            sb.append(c)
        }
        return sb.toString()
    }

    private val E_CODE = Regex("^e(\\d{3})([a-z]?)$")
    private val regexCache = HashMap<String, Regex>()

    /**
     * Alias için kelime-sınırlı regex. E-kodları ('e211') OCR'ın araya koyduğu
     * boşluk/tireye toleranslıdır ("E 211", "E-211").
     */
    fun variantRegex(variant: String): Regex = regexCache.getOrPut(variant) {
        val m = E_CODE.find(variant)
        if (m != null) {
            Regex("\\be[\\s-]?${m.groupValues[1]}${m.groupValues[2]}\\b", RegexOption.IGNORE_CASE)
        } else {
            val body = escapeRegExp(variant).replace(WS) { "\\s+" }
            Regex("\\b$body\\b", RegexOption.IGNORE_CASE)
        }
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /** JS Math.round ile aynı: floor(x + 0.5). */
    fun jsRound(x: Double): Int = Math.floor(x + 0.5).toInt()
}

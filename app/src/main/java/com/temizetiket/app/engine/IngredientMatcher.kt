package com.temizetiket.app.engine

/**
 * "Ingredient Intelligence" katmanı: tam eşleşme -> Türkçe morfolojik eşleşme -> bulanık eşleşme.
 * Olumsuzlama ("şekersiz", "içermez", "sugar free") koruması içerir.
 */
class IngredientMatcher(private val db: List<Ingredient>) {

    private val roots = HashSet<String>()
    private val aliasNorm = HashMap<String, String>()
    private val aliasStem = HashMap<String, List<String>>()

    init {
        val ws = Regex("\\s+")
        for (item in db) for (a in item.match) {
            if (a.isEmpty()) continue
            for (t in TrText.normalize(a).split(ws)) if (t.length >= 4) roots.add(t)
        }
        val suffixRoots = Regex("(yagi|suyu|tozu|lifi|unu)$")
        val finalIU = Regex("(i|u)$")
        for (t in roots.toList()) {
            if (suffixRoots.containsMatchIn(t) && t.length >= 4) roots.add(t.replace(finalIU, ""))
        }
    }

    private val finalIU = Regex("[iu]$")
    private val negSuffix = Regex("(siz|sız|suz|süz)$")
    private val nonAlnum = Regex("[^a-z0-9]")

    fun lightStem(token: String): String {
        val w = TrText.normalize(token).replace(nonAlnum, "")
        if (w.length < 4) return w
        val noFinal = w.replace(finalIU, "")
        if (finalIU.containsMatchIn(w) && roots.contains(noFinal)) return noFinal
        if (roots.contains(w)) return w
        if (negSuffix.containsMatchIn(w)) return w
        for (suf in SUFFIXES) {
            if (w.length - suf.length >= 3 && w.endsWith(suf)) return w.substring(0, w.length - suf.length)
        }
        return w
    }

    fun stemmedTokens(text: String): List<String> =
        TrText.normalize(text).split(WS).filter { it.isNotEmpty() }.map { lightStem(it) }

    private fun normAlias(a: String) = aliasNorm.getOrPut(a) { TrText.normalize(a) }
    private fun stemAlias(a: String) = aliasStem.getOrPut(a) { stemmedTokens(normAlias(a)) }

    // ---- olumsuzlama -----------------------------------------------------------------
    private val negLeft = Regex(
        "(?:yok|yoktur|yokdur|icermez|icermezler|icermezdir|icermeyen|icermiyor|ilavesiz|ilave edilmemis|ilave edilmemiş|" +
            "sekersiz|tuzsuz|unsuz|without|free from|free-of|no added|no|does not contain|doesn't contain)\\s*$"
    )
    private val negRight = Regex(
        "^\\s*(?:yok|yoktur|yokdur|icermez|icermezler|icermezdir|icermeyen|icermiyor|ilavesiz|ilave edilmemis|" +
            "ilave edilmemiş|free|free-of|sugar-free|sugar free)"
    )
    private val mayLeft = Regex("(?:eser miktarda|iz miktarda|may contain|may contain traces|traces of)\\s*$")
    private val mayRight = Regex("(?:icerebilir|bulunabilir|may contain)")

    /** [n] ve [a] zaten normalize edilmiş olmalı. */
    fun hasNegatedContext(n: String, a: String): Boolean {
        if (a.isEmpty()) return false
        val idx = n.indexOf(a)
        if (idx < 0) return false
        val left = n.substring(maxOf(0, idx - 48), idx)
        val right = n.substring(idx + a.length, minOf(n.length, idx + a.length + 55))
        val nl = negLeft.containsMatchIn(left)
        val nr = negRight.containsMatchIn(right)
        val may = mayLeft.containsMatchIn(left) && mayRight.containsMatchIn(right)
        return nl || nr || may
    }

    data class Hit(val confidence: String, val method: String, val alias: String, val ratio: Double = 0.0)

    /** Bir analiz boyunca değişmeyen, önceden hesaplanmış metin görünümü. */
    class TextView(val norm: String, val segments: List<List<String>>, val pieces: List<String>)

    fun view(norm: String): TextView {
        val segs = norm.split(SEG).map { stemmedTokens(it) }.filter { it.isNotEmpty() }
        val pcs = norm.split(SEG).map { it.trim() }.filter { it.isNotEmpty() }
        return TextView(norm, segs, pcs)
    }

    private fun direct(item: Ingredient, v: TextView): Hit? {
        for (raw in item.match) {
            if (raw.isEmpty()) continue
            val a = normAlias(raw)
            if (a.isEmpty()) continue
            if (TrText.variantRegex(a).containsMatchIn(v.norm) && !hasNegatedContext(v.norm, a)) {
                return Hit("yüksek", "exact", a)
            }
        }
        return null
    }

    private fun morphology(item: Ingredient, v: TextView): Hit? {
        if (v.segments.isEmpty()) return null
        for (raw in item.match) {
            if (raw.isEmpty()) continue
            val a = normAlias(raw)
            val at = stemAlias(raw)
            if (at.isEmpty() || (at.size == 1 && at[0].length < 4)) continue
            for (seg in v.segments) {
                var start = 0
                while (start <= seg.size - at.size) {
                    var ok = true
                    for (j in at.indices) if (seg[start + j] != at[j]) { ok = false; break }
                    if (ok && !hasNegatedContext(v.norm, a)) return Hit("yüksek", "morphology", a)
                    start++
                }
            }
        }
        return null
    }

    private val parenPct = Regex("\\([^)]*\\d+\\s*%[^)]*\\)")

    private fun fuzzy(item: Ingredient, v: TextView): Hit? {
        var best: Hit? = null
        for (raw in item.match) {
            if (raw.isEmpty()) continue
            val a = normAlias(raw)
            if (a.length < 5 || (!a.contains(' ') && a.length < 6)) continue
            for (piece in v.pieces) {
                val p = piece.replace(parenPct, "").trim()
                val d = TrText.levenshtein(a, p)
                val max = maxOf(a.length, p.length)
                val ratio = d.toDouble() / max
                if (d <= 2 && ratio <= 0.22 && !hasNegatedContext(v.norm, a)) {
                    if (best == null || ratio < best.ratio) best = Hit("düşük", "fuzzy", a, ratio)
                }
            }
        }
        return best
    }

    fun match(item: Ingredient, v: TextView): Hit? = direct(item, v) ?: morphology(item, v) ?: fuzzy(item, v)

    companion object {
        private val WS = Regex("\\s+")
        private val SEG = Regex("[,;\\n]+")
        val SUFFIXES = listOf(
            "lerinizden", "larinizdan", "lerimizden", "larimizdan", "lerinizde", "larinizda", "lerimizde", "larimizda",
            "lerden", "lardan", "lerde", "larda", "lerinde", "larinda", "lerinde", "larinda", "leriniz", "lariniz", "lerimiz", "larimiz", "ler", "lar",
            "lerden", "lardan", "lerin", "larin", "leri", "lari", "lere", "lara", "ler", "lar",
            "inda", "inde", "unda", "unde", "indan", "inden", "undan", "unden", "ine", "una", "une", "ini", "unu",
            "imiz", "ımız", "umuz", "ümüz", "iniz", "ınız", "unuz", "ünüz", "imizde", "ımızda", "umuzda", "ümüzda",
            "imizden", "ımızdan", "umuzdan", "ümüzden", "inizden", "ınızdan", "unuzdan", "ünüzden",
            "lerle", "larla", "yle", "yla", "ile", "den", "dan", "ten", "tan", "de", "da", "te", "ta", "e", "a", "in", "ın", "un", "ün", "i", "ı", "u", "ü",
        )
    }
}

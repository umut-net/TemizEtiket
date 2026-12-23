package com.temizetiket.app.engine

/** Puanlama bileşenleri. JS motoru (v9.1) ile aynı eşikler/ağırlıklar kullanılır. */
object Scoring {
    private val ADDITIVE_CATEGORIES = Regex(
        "koruyucu|renklendirici|emulgator|kivam|jellestirici|kabartici|asitlik|antioksidan|topaklanma|kopuk|humektan|glaz|enzim|stabiliz|aroma",
        RegexOption.IGNORE_CASE
    )
    private val NATURAL_EXCL = Regex("dogal|meyve|bitkisel bilesen|temel bilesen")
    private val NATURAL_CAT = Regex("temel|baklagil|sebze|meyve|hayvansal|kuruyemis|lif|tahil|sut urunu|protein|tohum|yag", RegexOption.IGNORE_CASE)
    private val RISKY_CAT = Regex("renklendirici|koruyucu|tatlandırıcı|antioksidan", RegexOption.IGNORE_CASE)
    private val NOVA_SIGNALS = listOf(
        "maltodekstrin", "modifiye nisasta", "aroma verici", "renklendirici", "emulgator", "emulsifier",
        "yuksek fruktozlu misir surubu", "glikoz surubu", "invert seker", "tatlandirici",
        "hidrojene", "kismen hidrojene", "protein izolati", "protein izolesi", "fruktoz surubu",
    )
    private val PLANT_POS = Regex("(?:meyve|sebze|baklagil|fruit|vegetable|legume|mercimek|nohut|fasulye|findik|badem|ceviz)")

    fun clampScore(v: Double): Int = maxOf(0, minOf(99, TrText.jsRound(v)))

    fun isAdditive(m: Ingredient): Boolean {
        if (m.isFoodAdditive) return true
        if (m.isFoodIngredient) return false
        val c = TrText.normalize(m.cat)
        return ADDITIVE_CATEGORIES.containsMatchIn(c) && !NATURAL_EXCL.containsMatchIn(c)
    }

    fun isNatural(m: Ingredient): Boolean =
        m.isFoodIngredient || (m.tier == Tier.SAFE && !m.isFoodAdditive && NATURAL_CAT.containsMatchIn(m.cat))

    private fun thresholdPoints(v: Double?, th: DoubleArray): Int? {
        if (v == null) return null
        var p = 0
        for (i in th.indices) { if (v > th[i]) p = i + 1 else break }
        return p
    }

    private val KJ = doubleArrayOf(335.0, 670.0, 1005.0, 1340.0, 1675.0, 2010.0, 2345.0, 2680.0, 3015.0, 3350.0)
    private val SUG = doubleArrayOf(3.4, 6.8, 10.0, 14.0, 17.0, 20.0, 24.0, 27.0, 31.0, 34.0, 38.0, 42.0, 45.0, 49.0, 53.0, 56.0, 60.0, 64.0)
    private val SAT = DoubleArray(20) { (it + 1).toDouble() }
    private val SALT = doubleArrayOf(0.2, 0.4, 0.6, 0.8, 1.0, 1.2, 1.4, 1.6, 1.8, 2.0, 2.2, 2.4, 2.6, 2.8, 3.0, 3.2, 3.4, 3.6, 3.8, 4.0)
    private val FIB = doubleArrayOf(3.0, 4.1, 5.2, 6.3, 7.4)
    private val PRO = doubleArrayOf(2.4, 4.8, 7.2, 9.6, 12.0, 14.0, 17.0)

    /** Resmi logo değil; yeterli ve doğrulanmış 100 g/100 ml verisi varsa Nutri-Score'a yakın TAHMİN. */
    fun estimateNutriScore(n: Nutrition?, rawText: String?): NutriEstimate? {
        if (n == null) return null
        if (n.columnAmbiguous || n.columnMode == "serving-only") {
            return NutriEstimate(null, null, "düşük", "100 g sütunu doğrulanamadı", n.found.size, 7, true)
        }
        val energyKj = n.energyKj ?: n.energyKcal?.let { it * 4.184 }
        val available = listOf(n.sugars, n.fat, n.saturatedFat, n.salt, n.proteins, n.fiber).count { it != null } +
            (if (energyKj != null) 1 else 0)
        if (available < 5) return NutriEstimate(null, null, "düşük", "Yetersiz besin verisi", available, 7)
        val negative = (thresholdPoints(energyKj, KJ) ?: 0) + (thresholdPoints(n.sugars, SUG) ?: 0) +
            (thresholdPoints(n.saturatedFat, SAT) ?: 0) + (thresholdPoints(n.salt, SALT) ?: 0)
        var positive = (if (n.fiber != null) thresholdPoints(n.fiber, FIB) ?: 0 else 0) +
            (if (n.proteins != null) thresholdPoints(n.proteins, PRO) ?: 0 else 0)
        if (PLANT_POS.containsMatchIn(TrText.normalize(rawText))) positive += 2
        val ns = negative - positive
        val grade = when {
            ns <= -1 -> "A"; ns <= 2 -> "B"; ns <= 10 -> "C"; ns <= 18 -> "D"; else -> "E"
        }
        return NutriEstimate(grade, ns, if (n.confidence == "yüksek") "orta-yüksek" else "orta", null, available, 7, false)
    }

    fun estimateNova(rawText: String?, matched: List<MatchedIngredient>): NovaEstimate? {
        val norm = TrText.normalize(rawText)
        if (norm.isEmpty()) return null
        val tokenCount = LabelParser.countIngredientLikeTokens(rawText)
        val additiveCount = matched.count { isAdditive(it.item) }
        val signalCount = NOVA_SIGNALS.count { norm.contains(TrText.normalize(it)) }
        val riskyAdditive = matched.any { it.tier == Tier.RISKY && RISKY_CAT.containsMatchIn(it.item.cat) }
        var nova = 1
        if (riskyAdditive || (additiveCount >= 4 && signalCount >= 2) || (tokenCount >= 10 && signalCount >= 2)) nova = 4
        else if (additiveCount >= 2 || signalCount >= 1 || tokenCount >= 8) nova = 3
        else if (tokenCount >= 4) nova = 2
        return NovaEstimate(nova, if (signalCount + additiveCount >= 2) "orta" else "düşük", tokenCount, additiveCount)
    }

    fun categoryProfile(meta: AnalysisMeta?): CategoryProfile {
        val x = TrText.normalize((meta?.productName ?: "") + " " + (meta?.categoryText ?: ""))
        fun has(p: String) = Regex(p).containsMatchIn(x)
        return when {
            has("çikolata|cikolata|kakao|chocolate") -> CategoryProfile("çikolata", 1.2, 1.0, .8, 1.1)
            has("biskuvi|bisküvi|kraker|gofret|kurabiye|cerez|cips|snack|atıştırmal") -> CategoryProfile("atıştırmalık", 1.1, 1.1, 1.15, 1.15)
            has("yoğurt|yogurt|ayran|kefir|süt|sut|milk") -> CategoryProfile("süt ürünü", 1.0, 1.0, .9, 1.0)
            has("ekmek|sandviç|sandvic|lavaş|lavas|wrap") -> CategoryProfile("ekmek", .9, .9, 1.25, 1.2)
            has("granola|müsli|musli|muesli|kahvaltılık gevrek|cereal") -> CategoryProfile("granola", 1.15, 1.0, 1.05, 1.1)
            has("içecek|icecek|gazoz|kola|cola|meyve suyu|juice|drink") -> CategoryProfile("icecek", 1.35, .5, 1.0, 1.0)
            has("et|sucuk|salam|sosis|şarküteri|sarkuteri|jambon") -> CategoryProfile("işlenmiş et", .7, 1.15, 1.35, 1.2)
            else -> CategoryProfile()
        }
    }

    data class NutriQuality(
        val score: Int?, val confidence: String, val issues: List<String>, val positives: List<String>,
        val penalty: Int = 0, val bonus: Int = 0, val available: Int = 0,
    )

    fun nutritionQuality(n: Nutrition, profile: CategoryProfile): NutriQuality {
        val issues = ArrayList<String>(); val positives = ArrayList<String>()
        var penalty = 0; var bonus = 0; var available = 0
        val beverage = profile.name == "icecek"
        n.sugars?.let { s ->
            available++
            val hs = if (beverage) doubleArrayOf(2.5, 5.0, 7.5, 10.0, 12.5, 15.0) else doubleArrayOf(5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 35.0)
            if (s > hs[0]) penalty += 3
            if (s > hs[1]) penalty += 5
            if (s > hs[2]) penalty += 7
            if (s > hs[3]) penalty += 8
            if (s > hs[4]) penalty += 7
            if (s > hs[5]) penalty += 6
            if (s >= (if (beverage) 7.5 else 15.0)) issues.add("Yüksek şeker")
            else if (s >= (if (beverage) 5.0 else 10.0)) issues.add("Şeker miktarı dikkat gerektiriyor")
            Unit // Son if/else dalı eksik olduğundan lambda dönüşünü açıkça Unit yap.
        }
        n.saturatedFat?.let { sf ->
            available++
            if (sf > 3) penalty += 2
            if (sf > 5) penalty += 4
            if (sf > 7.5) penalty += 6
            if (sf > 10) penalty += 7
            if (sf > 15) penalty += 7
            if (sf > 5) issues.add("Yüksek doymuş yağ")
        }
        n.salt?.let { sl ->
            available++
            if (sl > 0.5) penalty += 2
            if (sl > 1) penalty += 4
            if (sl > 1.5) penalty += 5
            if (sl > 2) penalty += 6
            if (sl > 3) penalty += 7
            if (sl > 1.5) issues.add("Yüksek tuz")
        }
        n.energyKcal?.let { e ->
            available++
            if (beverage && e > 40) penalty += 3
            if (e > 500) penalty += 3
            if (e > 650) penalty += 4
        }
        n.fiber?.let { f ->
            available++
            if (f >= 3) bonus += 2
            if (f >= 6) bonus += 3
            if (f >= 10) bonus += 2
            if (f >= 6) positives.add("İyi lif kaynağı")
        }
        n.proteins?.let { p ->
            available++
            if (p >= 5) bonus += 1
            if (p >= 10) bonus += 2
            if (p >= 15) bonus += 1
            if (p >= 10) positives.add("Protein katkısı olumlu")
        }
        val conf = if (available >= 6) "yüksek" else if (available >= 4) "orta" else "düşük"
        return NutriQuality(
            if (available == 0) null else clampScore((70 + bonus - penalty).toDouble()),
            if (available == 0) "yok" else conf, issues, positives, penalty, bonus, available
        )
    }

    data class CleanQuality(
        val score: Int, val additiveCount: Int, val risky: Int, val caution: Int, val naturalCount: Int,
        val issues: List<String>, val positives: List<String>,
    )

    fun cleanLabelQuality(matched: List<MatchedIngredient>, pieces: List<String>, pct: List<PercentEvidence>): CleanQuality {
        var score = 100.0
        var additive = 0; var risky = 0; var caution = 0; var natural = 0
        val issues = ArrayList<String>(); val positives = ArrayList<String>()
        for (mi in matched) {
            val m = mi.item
            if (m.tier == Tier.RISKY) { risky++; score -= 18 + (m.weight ?: 0) * 2 }
            else if (m.tier == Tier.CAUTION) { caution++; score -= 3 + minOf(4, m.weight ?: 0) }
            if (isAdditive(m)) additive++
            if (isNatural(m)) natural++
        }
        if (additive >= 5) score -= 8 else if (additive >= 3) score -= 4 else if (additive == 2) score -= 2
        if (risky > 0) issues.add("$risky riskli katkı/işlenmiş bileşen")
        if (caution > 0) issues.add("$caution dikkat bileşeni")
        if (additive == 0) positives.add("Belirgin katkı maddesi tespit edilmedi")
        if (natural >= 3) positives.add("Temel gıda bileşenleri ağırlıklı")
        if (pieces.size > 18) score -= 2
        if (pieces.size > 28) score -= 2
        if (pct.any { it.pct >= 20 }) positives.add("Bazı ana bileşenlerin oranı etikette belirtilmiş")
        return CleanQuality(clampScore(score), additive, risky, caution, natural, issues, positives)
    }

    fun processingQuality(nova: NovaEstimate?, pieces: List<String>): Pair<Int, Int> {
        var score = 100.0; var signals = 0
        if (nova != null) {
            when (nova.group) { 4 -> score -= 35; 3 -> score -= 18; 2 -> score -= 6 }
        }
        val text = pieces.joinToString(" ").lowercase()
        for (x in listOf("maltodekstrin", "modifiye nisasta", "aroma verici", "renklendirici", "emulgator", "glikoz surubu", "invert seker", "hidrojene", "tatlandirici")) {
            if (text.contains(x)) { signals++; score -= 3 }
        }
        return clampScore(score) to signals
    }

    fun applyNutritionCaps(scoreIn: Double, n: Nutrition, profile: CategoryProfile): Pair<Double, List<String>> {
        var score = scoreIn
        val caps = ArrayList<String>()
        val beverage = profile.name == "icecek"
        n.sugars?.let { s ->
            if (beverage && s >= 10) { score = minOf(score, 35.0); caps.add("Şekerli içecek kırmızı çizgisi") }
            else if (beverage && s >= 7.5) { score = minOf(score, 48.0); caps.add("Yüksek şekerli içecek") }
            else if (!beverage && s >= 30) { score = minOf(score, 45.0); caps.add("Çok yüksek şeker") }
            else if (!beverage && s >= 20) { score = minOf(score, 58.0); caps.add("Yüksek şeker") }
            Unit // Let bloğu bir if-ifadesi döndürmesin.
        }
        val sf = n.saturatedFat
        if (sf != null && sf >= 10) { score = minOf(score, 62.0); caps.add("Yüksek doymuş yağ") }
        val sl = n.salt
        if (sl != null && sl >= 2) { score = minOf(score, 62.0); caps.add("Yüksek tuz") }
        return score to caps
    }
}

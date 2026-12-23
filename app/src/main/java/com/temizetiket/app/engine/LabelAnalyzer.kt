package com.temizetiket.app.engine

/**
 * Deterministik analiz motoru: aynı girdi her zaman aynı puanı verir.
 * Yapay zeka katmanı bu sonucu DEĞİŞTİRMEZ; yalnızca açıklar/yapılandırır.
 */
class LabelAnalyzer(db: List<Ingredient>) {
    private val database = db
    private val matcher = IngredientMatcher(db)

    private val pctA = Regex("(?:^|[\\s(])%\\s*(\\d{1,3}(?:[.,]\\d+)?)\\s*(?=\\)|$|[,;])")
    private val pctB = Regex("(?:^|[\\s(])(\\d{1,3}(?:[.,]\\d+)?)\\s*%")
    private val genericIds = setOf("kuruyemis", "sutyogurt", "kakao", "un")
    private val catchall = mapOf("koruyucu" to "koruyucu", "renklendirici" to "renklendirici")

    /**
     * @param nutritionOverride OCR yerine hazır besin verisi (ör. Open Food Facts, 100 g başına)
     * @param officialNova Open Food Facts'in resmi NOVA grubu; varsa tahminin yerine kullanılır
     */
    fun analyze(
        rawText: String?,
        meta: AnalysisMeta? = null,
        nutritionOverride: Nutrition? = null,
        officialNova: Int? = null,
    ): Analysis {
        val raw = rawText ?: ""
        val section = LabelParser.extractIngredientSection(raw)
        val analysisText = section.text
        val norm = TrText.normalize(analysisText)
        val profile = Scoring.categoryProfile(meta)
        val view = matcher.view(norm)

        var matched = ArrayList<MatchedIngredient>()
        for (item in database) {
            val hit = matcher.match(item, view) ?: continue
            matched.add(MatchedIngredient(item, hit.confidence, hit.method, hit.alias))
        }

        // 1) Aynı canonical ailede EN RİSKLİ kayıt kalır.
        val best = HashMap<String, MatchedIngredient>()
        for (m in matched) {
            val key = m.item.canonicalId.ifEmpty { m.id }
            val cur = best[key]
            if (cur == null || m.tier.rank < cur.tier.rank) best[key] = m
        }
        matched = ArrayList(matched.filter { best[it.item.canonicalId.ifEmpty { it.id }] === it })

        // 2) güven (yüksek önce) + eşleşen alias uzunluğu (uzun önce); sıralama kararlıdır.
        matched = ArrayList(matched.sortedWith { a, b ->
            val ar = if (a.confidence == "yüksek") 2 else 1
            val br = if (b.confidence == "yüksek") 2 else 1
            if (ar != br) br - ar else b.alias.length - a.alias.length
        })

        // 3) aynı (>=5 karakter) alias ikinci kez gösterilmez.
        val seen = HashSet<String>()
        matched = ArrayList(matched.filter { m ->
            val aliases = m.item.match.filter { it.isNotEmpty() }.map { TrText.normalize(it) }.filter { it.length >= 5 }
            if (aliases.any { it in seen }) false else { seen.addAll(aliases); true }
        })

        // 4) genel kayıt (kuruyemiş) varken daha özgül/uzun alias (badem) varsa genel olan elenir.
        val snap = matched.toList()
        matched = ArrayList(snap.filterIndexed { idx, item ->
            val v = TrText.normalize(item.alias.ifEmpty { item.item.match.firstOrNull() ?: "" })
            if (v.isEmpty()) true else !snap.withIndex().any { (j, other) ->
                if (j == idx) return@any false
                val ov = TrText.normalize(other.alias.ifEmpty { other.item.match.firstOrNull() ?: "" })
                if (ov.isEmpty()) return@any false
                if (ov == v && item.id in genericIds && other.id !in genericIds) return@any true
                if (ov.length <= v.length) return@any false
                if (ov.contains(v)) return@any true
                (item.id == "cevizYagi" && other.id == "hindistanCeviziYagi") || (item.id == "ceviz" && other.id == "hindistanCevizi")
            }
        })

        // 5) genel "Koruyucu"/"Renklendirici" yakalayıcıları, aynı kategoriden özgül madde varsa elenir.
        val snap2 = matched.toList()
        matched = ArrayList(snap2.filter { item ->
            val cc = catchall[item.id] ?: return@filter true
            snap2.none { other -> other.id != item.id && TrText.normalize(other.item.cat).contains(cc) }
        })

        matched = ArrayList(matched.sortedBy { it.tier.rank })

        val pieces = section.pieces
        val explicit = ArrayList<PercentEvidence>()
        for (piece in pieces) {
            val pm = pctA.find(piece) ?: pctB.find(piece)
            if (pm != null) {
                val pct = pm.groupValues[1].replaceFirst(',', '.').toDoubleOrNull()
                if (pct != null && pct.isFinite() && pct >= 0 && pct <= 100) explicit.add(PercentEvidence(piece, pct))
            }
        }

        val nutrition = nutritionOverride ?: LabelParser.parseNutritionFromOCR(raw)
        val nsEstimate = Scoring.estimateNutriScore(nutrition, raw)
        val nova = if (officialNova != null) {
            NovaEstimate(officialNova, "yüksek", source = "Open Food Facts")
        } else {
            Scoring.estimateNova(analysisText, matched)
        }
        val clean = Scoring.cleanLabelQuality(matched, pieces, explicit)
        val nutri = Scoring.nutritionQuality(nutrition, profile)
        val (processingScore, _) = Scoring.processingQuality(nova, pieces)

        val verified = meta?.verifiedIngredients == true
        val strong = (section.foundHeader || verified) && pieces.size >= 2
        val enoughNutrition = nutrition.found.size >= 5 && !nutrition.columnAmbiguous && nutrition.columnMode != "serving-only"
        var dataPenalty = 0
        if (!strong) dataPenalty += 8
        if (!enoughNutrition) dataPenalty += 4
        if (!strong && !enoughNutrition) dataPenalty += 8

        var overall: Double = if (nutri.score != null) {
            nutri.score.toDouble() * .45 + clean.score.toDouble() * .35 + processingScore.toDouble() * .20
        } else {
            clean.score.toDouble() * .65 + processingScore.toDouble() * .35
        }
        overall -= dataPenalty

        if (nsEstimate?.grade == "D" && nsEstimate.confidence != "düşük") overall -= 5
        if (nsEstimate?.grade == "E" && nsEstimate.confidence != "düşük") overall -= 10
        if (nova?.group == 4) overall -= 8 else if (nova?.group == 3) overall -= 3

        val (capped, caps) = Scoring.applyNutritionCaps(overall, nutrition, profile)
        overall = capped
        if (clean.risky > 0) overall = minOf(overall, 59.0)
        if (clean.risky >= 2) overall = minOf(overall, 44.0)
        if (nutri.score != null && nutrition.sugars != null && profile.name == "icecek" && nutrition.sugars >= 7.5) overall = minOf(overall, 48.0)

        val fuzzyMatches = matched.count { it.confidence == "düşük" }
        if (fuzzyMatches >= 2) overall = minOf(overall, 84.0)
        if (fuzzyMatches >= 4) overall = minOf(overall, 76.0)
        if (!strong && !enoughNutrition) overall = minOf(overall, 69.0)
        if (!enoughNutrition) overall = minOf(overall, 84.0)
        if (section.confidence == "düşük" && !verified) overall = minOf(overall, 59.0)
        if (matched.isEmpty() && !enoughNutrition) overall = minOf(overall, 54.0)

        val finalScore = Scoring.clampScore(overall)
        val weak = !strong && !enoughNutrition && matched.isEmpty()
        val verdict = when {
            weak -> Verdict.UNKNOWN
            finalScore >= 80 -> Verdict.SAFE
            finalScore >= 60 -> Verdict.CAUTION
            else -> Verdict.RISKY
        }
        val breakdown = ScoreBreakdown(
            cleanLabel = clean.score, nutrition = nutri.score, processing = processingScore, overall = finalScore,
            category = profile.name, nutritionConfidence = nutri.confidence, caps = caps,
            issues = clean.issues + nutri.issues, positives = clean.positives + nutri.positives,
        )
        return Analysis(
            matched = matched, score = finalScore, verdict = verdict, raw = raw, ingredientText = analysisText,
            nutrition = nutrition, nutriEstimate = nsEstimate, novaEstimate = nova,
            ingredientTokenCount = pieces.size, naturalCount = clean.naturalCount, additiveCount = clean.additiveCount,
            explicitPercentages = explicit,
            matchQuality = MatchQuality(
                matched.count { it.method == "exact" }, matched.count { it.method == "morphology" }, fuzzyMatches
            ),
            confidence = if (weak) "düşük" else if (verified) "yüksek" else section.confidence,
            section = section, categoryProfile = profile, breakdown = breakdown,
        )
    }
}

object IngredientDb {
    @Suppress("UNCHECKED_CAST")
    fun fromJson(json: String): List<Ingredient> {
        val arr = MiniJson.parse(json) as List<Map<String, Any?>>
        return arr.map { o ->
            Ingredient(
                id = o["id"] as String,
                display = o["display"] as String,
                cat = o["cat"] as String,
                tier = Tier.parse(o["tier"] as String),
                weight = (o["weight"] as? Double)?.toInt(),
                match = (o["match"] as List<Any?>).map { it as String },
                note = o["note"] as? String,
                flags = (o["flags"] as? List<Any?>)?.map { it as String } ?: emptyList(),
                canonicalId = (o["canonicalId"] as? String) ?: (o["id"] as String),
                isFoodIngredient = o["isFoodIngredient"] == true,
                isFoodAdditive = o["isFoodAdditive"] == true,
            )
        }
    }
}

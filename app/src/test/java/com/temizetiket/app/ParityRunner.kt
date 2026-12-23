package com.temizetiket.app

import com.temizetiket.app.engine.*
import kotlin.math.abs

/**
 * JS motoru (temiz-etiket v9.1) ile Kotlin motorunun aynı girdilerde aynı sonucu verdiğini doğrular.
 * golden.json, `node gen_golden.js` ile gerçek JS motorundan üretilmiştir.
 * JUnit'e bağımlı değildir: hem Gradle testinde hem düz JVM'de çalışır.
 */
object ParityRunner {
    @Suppress("UNCHECKED_CAST")
    fun run(dbJson: String, goldenJson: String): List<String> {
        val analyzer = LabelAnalyzer(IngredientDb.fromJson(dbJson))
        val cases = MiniJson.parse(goldenJson) as List<Map<String, Any?>>
        val errors = ArrayList<String>()
        for (c in cases) {
            val name = c["name"] as String
            val meta = (c["meta"] as? Map<String, Any?>)?.let {
                AnalysisMeta(it["productName"] as? String, it["categoryText"] as? String, it["verifiedIngredients"] == true)
            }
            val a = analyzer.analyze(c["text"] as String, meta)
            val e = c["expect"] as Map<String, Any?>
            fun chk(field: String, exp: Any?, act: Any?) {
                val ok = if (exp is Double && act is Number) abs(exp - act.toDouble()) < 1e-9 else exp == act
                if (!ok) errors.add("[$name] $field: beklenen=$exp gerçek=$act")
            }
            fun num(x: Any?) = (x as? Double)
            chk("score", num(e["score"])?.toInt(), a.score)
            chk("verdict", e["verdict"], a.verdict.name.lowercase())
            chk("confidence", e["confidence"], a.confidence)
            chk("matchedIds", e["matchedIds"], a.matched.map { it.id })
            chk("matchMethods", e["matchMethods"], a.matched.map { it.method })
            chk("tokenCount", num(e["tokenCount"])?.toInt(), a.ingredientTokenCount)
            chk("naturalCount", num(e["naturalCount"])?.toInt(), a.naturalCount)
            chk("additiveCount", num(e["additiveCount"])?.toInt(), a.additiveCount)
            chk("percentCount", num(e["percentCount"])?.toInt(), a.explicitPercentages.size)
            val nv = e["nova"] as? Map<String, Any?>
            chk("nova.group", num(nv?.get("group"))?.toInt(), a.novaEstimate?.group)
            chk("nova.confidence", nv?.get("confidence"), a.novaEstimate?.confidence)
            chk("nutriGrade", e["nutriGrade"], a.nutriEstimate?.grade)
            chk("nutriScore", num(e["nutriScore"])?.toInt(), a.nutriEstimate?.score)
            chk("nutriConfidence", e["nutriConfidence"], a.nutriEstimate?.confidence)
            chk("nutritionFound", e["nutritionFound"], a.nutrition.found)
            chk("columnMode", e["columnMode"], a.nutrition.columnMode.takeIf { it != "unknown" } ?: e["columnMode"].takeIf { it == "unknown" })
            val nu = e["nutrition"] as Map<String, Any?>
            chk("n.kcal", nu["energyKcal"], a.nutrition.energyKcal); chk("n.kj", nu["energyKj"], a.nutrition.energyKj)
            chk("n.sugars", nu["sugars"], a.nutrition.sugars); chk("n.fat", nu["fat"], a.nutrition.fat)
            chk("n.sat", nu["saturatedFat"], a.nutrition.saturatedFat); chk("n.salt", nu["salt"], a.nutrition.salt)
            chk("n.protein", nu["proteins"], a.nutrition.proteins); chk("n.fiber", nu["fiber"], a.nutrition.fiber)
            val bd = e["breakdown"] as Map<String, Any?>
            chk("bd.clean", num(bd["cleanLabel"])?.toInt(), a.breakdown.cleanLabel)
            chk("bd.nutrition", num(bd["nutrition"])?.toInt(), a.breakdown.nutrition)
            chk("bd.processing", num(bd["processing"])?.toInt(), a.breakdown.processing)
            chk("bd.category", bd["category"], a.breakdown.category)
            chk("bd.caps", bd["caps"], a.breakdown.caps)
            chk("bd.issues", bd["issues"], a.breakdown.issues)
            chk("bd.positives", bd["positives"], a.breakdown.positives)
            chk("section.header", e["sectionFoundHeader"], a.section.foundHeader)
            chk("section.confidence", e["sectionConfidence"], a.section.confidence)
        }
        errors.add(0, "${cases.size} vaka karşılaştırıldı")
        return errors
    }
}

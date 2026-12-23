package com.temizetiket.app.engine

enum class Tier(val rank: Int) {
    RISKY(0), CAUTION(1), SAFE(2);

    companion object {
        fun parse(s: String): Tier = when (s) {
            "risky" -> RISKY
            "caution" -> CAUTION
            else -> SAFE
        }
    }
}

enum class Verdict { SAFE, CAUTION, RISKY, UNKNOWN }

/** Veritabanındaki tek bir bileşen/katkı kaydı (assets/ingredients.json). */
data class Ingredient(
    val id: String,
    val display: String,
    val cat: String,
    val tier: Tier,
    val weight: Int?,
    val match: List<String>,
    val note: String?,
    val flags: List<String>,
    val canonicalId: String,
    val isFoodIngredient: Boolean,
    val isFoodAdditive: Boolean,
)

data class MatchedIngredient(
    val item: Ingredient,
    /** "yüksek" (tam/morfolojik eşleşme) veya "düşük" (bulanık eşleşme) */
    val confidence: String,
    /** exact | morphology | fuzzy */
    val method: String,
    val alias: String,
) {
    val id: String get() = item.id
    val tier: Tier get() = item.tier
}

data class Nutrition(
    val energyKcal: Double? = null,
    val energyKj: Double? = null,
    val sugars: Double? = null,
    val fat: Double? = null,
    val saturatedFat: Double? = null,
    val salt: Double? = null,
    val sodium: Double? = null,
    val proteins: Double? = null,
    val fiber: Double? = null,
    val isBeverage: Boolean = false,
    val found: List<String> = emptyList(),
    val source: String = "ocr",
    val columnMode: String = "unknown",
    val columnAmbiguous: Boolean = false,
    val confidence: String = "düşük",
)

data class NutriEstimate(
    val grade: String?,
    val score: Int?,
    val confidence: String,
    val reason: String? = null,
    val available: Int = 0,
    val total: Int = 7,
    val dualColumnRisk: Boolean = false,
)

data class NovaEstimate(
    val group: Int,
    val confidence: String,
    val tokenCount: Int = 0,
    val additiveCount: Int = 0,
    val source: String? = null,
)

data class CategoryProfile(
    val name: String = "genel",
    val sugar: Double = 1.0,
    val fat: Double = 1.0,
    val salt: Double = 1.0,
    val firstIngredient: Double = 1.0,
)

data class SectionResult(
    val text: String,
    val foundHeader: Boolean,
    val confidence: String,
    val pieces: List<String>,
)

data class PercentEvidence(val piece: String, val pct: Double)

data class AnalysisMeta(
    val productName: String? = null,
    val categoryText: String? = null,
    /** İçindekiler metni güvenilir kaynaktan (ör. Open Food Facts) geldiyse true */
    val verifiedIngredients: Boolean = false,
)

data class ScoreBreakdown(
    val cleanLabel: Int,
    val nutrition: Int?,
    val processing: Int,
    val overall: Int,
    val category: String,
    val nutritionConfidence: String?,
    val caps: List<String>,
    val issues: List<String>,
    val positives: List<String>,
)

data class MatchQuality(val exact: Int, val morphology: Int, val fuzzy: Int)

data class Analysis(
    val matched: List<MatchedIngredient>,
    val score: Int,
    val verdict: Verdict,
    val raw: String,
    val ingredientText: String,
    val nutrition: Nutrition,
    val nutriEstimate: NutriEstimate?,
    val novaEstimate: NovaEstimate?,
    val ingredientTokenCount: Int,
    val naturalCount: Int,
    val additiveCount: Int,
    val explicitPercentages: List<PercentEvidence>,
    val matchQuality: MatchQuality,
    val confidence: String,
    val section: SectionResult,
    val categoryProfile: CategoryProfile,
    val breakdown: ScoreBreakdown,
)

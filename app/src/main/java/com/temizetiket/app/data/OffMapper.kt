package com.temizetiket.app.data

import com.temizetiket.app.engine.MiniJson
import com.temizetiket.app.engine.Nutrition

/** Open Food Facts ürün yanıtının, motorun anlayacağı biçime çevrilmiş hali. */
data class OffProduct(
    val barcode: String,
    val name: String?,
    val brands: String?,
    val ingredientsText: String,
    val additiveCodes: List<String>,
    val categoryText: String,
    val nutriScoreGrade: String?,
    val novaGroup: Int?,
    val nutrition: Nutrition?,
)

object OffMapper {
    const val FIELDS = "product_name,brands,ingredients_text,ingredients_text_tr,ingredients_text_en," +
        "additives_tags,quantity,nutriments,nutriscore_grade,nutrition_grades,nova_group,categories_tags"

    private val LANG_PREFIX = Regex("^[a-z]{2,3}:")

    /** Yanıt "bulunamadı" ise null. */
    @Suppress("UNCHECKED_CAST")
    fun parse(json: String, barcode: String): OffProduct? {
        val root = MiniJson.parse(json) as? Map<String, Any?> ?: return null
        if ((root["status"] as? Double)?.toInt() != 1) return null
        val p = root["product"] as? Map<String, Any?> ?: return null
        fun str(k: String) = (p[k] as? String)?.takeIf { it.isNotBlank() }
        val ing = str("ingredients_text_tr") ?: str("ingredients_text") ?: str("ingredients_text_en") ?: ""
        val additives = (p["additives_tags"] as? List<Any?>)?.mapNotNull { (it as? String)?.replace(LANG_PREFIX, "") } ?: emptyList()
        val cats = (p["categories_tags"] as? List<Any?>)?.mapNotNull { it as? String }?.joinToString(" ") ?: ""
        val grade = (str("nutriscore_grade") ?: str("nutrition_grades"))?.lowercase()?.takeIf { it.length == 1 && it[0] in 'a'..'e' }
        return OffProduct(
            barcode = barcode, name = str("product_name"), brands = str("brands"),
            ingredientsText = ing, additiveCodes = additives, categoryText = cats,
            nutriScoreGrade = grade, novaGroup = (p["nova_group"] as? Double)?.toInt()?.takeIf { it in 1..4 },
            nutrition = nutrition(p["nutriments"] as? Map<String, Any?>),
        )
    }

    /** v9 buildAnalysisTextFromOFF: içindekiler + katkı kodları, " , " ile birleştirilir. */
    fun analysisText(p: OffProduct): String {
        val parts = ArrayList<String>()
        if (p.ingredientsText.isNotEmpty()) parts.add(p.ingredientsText)
        if (p.additiveCodes.isNotEmpty()) parts.add(p.additiveCodes.joinToString(" "))
        return parts.joinToString(" , ")
    }

    /** OFF nutriments (100 g/100 ml başına). v9'daki 'energy' ↔ 'energyKcal' uyuşmazlığı burada giderildi. */
    fun nutrition(n: Map<String, Any?>?): Nutrition? {
        if (n == null) return null
        fun pick(vararg keys: String): Double? {
            for (k in keys) (n[k] as? Double)?.let { return it }
            return null
        }
        val kcal = pick("energy-kcal_100g", "energy-kcal", "energy_100g")
        val kj = pick("energy-kj_100g", "energy-kj")
        val sugars = pick("sugars_100g", "sugars")
        val fat = pick("fat_100g", "fat")
        val sat = pick("saturated-fat_100g", "saturated-fat")
        var salt = pick("salt_100g", "salt")
        val sodium = pick("sodium_100g", "sodium")
        if (salt == null && sodium != null) salt = sodium * 2.5
        val proteins = pick("proteins_100g", "proteins")
        val fiber = pick("fiber_100g", "fiber")
        val vals = linkedMapOf(
            "energyKcal" to kcal, "energyKj" to kj, "sugars" to sugars, "fat" to fat,
            "saturatedFat" to sat, "salt" to salt, "proteins" to proteins, "fiber" to fiber,
        )
        val found = vals.filterValues { it != null }.keys.toList()
        if (found.isEmpty()) return null
        return Nutrition(
            energyKcal = kcal, energyKj = kj, sugars = sugars, fat = fat, saturatedFat = sat, salt = salt,
            sodium = sodium, proteins = proteins, fiber = fiber, found = found, source = "openfoodfacts",
            columnMode = "100g-only", columnAmbiguous = false,
            confidence = if (found.size >= 6) "yüksek" else if (found.size >= 4) "orta" else "düşük",
        )
    }
}

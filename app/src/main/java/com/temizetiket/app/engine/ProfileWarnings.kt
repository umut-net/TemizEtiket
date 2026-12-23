package com.temizetiket.app.engine

/** Kullanıcının beslenme tercihi ve alerjenleri. Yalnızca cihazda saklanır. */
data class UserProfile(val diet: Set<String> = emptySet(), val allergens: Set<String> = emptySet())

object ProfileWarnings {
    val DIET_FLAG = mapOf("vegan" to "not_vegan", "vejetaryen" to "not_vegetarian", "glutensiz" to "gluten", "laktozsuz" to "milk")
    val DIET_LABEL = mapOf("vegan" to "Vegan", "vejetaryen" to "Vejetaryen", "glutensiz" to "Glütensiz", "laktozsuz" to "Laktozsuz")
    val ALLERGEN_LABEL = mapOf("gluten" to "Gluten", "milk" to "Süt", "egg" to "Yumurta", "soy" to "Soya", "nuts" to "Kuruyemiş", "sesame" to "Susam")

    fun check(matched: List<MatchedIngredient>, profile: UserProfile): List<String> {
        val out = ArrayList<String>()
        for (d in profile.diet) {
            val flag = DIET_FLAG[d] ?: continue
            val off = matched.filter { flag in it.item.flags }
            if (off.isNotEmpty()) out.add("${DIET_LABEL[d]} tercihine uymayabilir: " + off.joinToString(", ") { it.item.display })
        }
        for (a in profile.allergens) {
            val off = matched.filter { a in it.item.flags }
            if (off.isNotEmpty()) out.add("${ALLERGEN_LABEL[a] ?: a} alerjeni olabilir: " + off.joinToString(", ") { it.item.display })
        }
        return out
    }
}

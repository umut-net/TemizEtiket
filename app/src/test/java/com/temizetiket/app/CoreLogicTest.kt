package com.temizetiket.app

import com.temizetiket.app.ai.AiGuardrails
import com.temizetiket.app.data.OffMapper
import com.temizetiket.app.engine.AnalysisMeta
import com.temizetiket.app.engine.Barcode
import com.temizetiket.app.engine.IngredientDb
import com.temizetiket.app.engine.LabelAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {
    private val analyzer by lazy {
        LabelAnalyzer(IngredientDb.fromJson(javaClass.classLoader!!.getResourceAsStream("ingredients.json")!!.bufferedReader(Charsets.UTF_8).readText()))
    }

    @Test fun aspartameIsNotShadowed() {
        val a = analyzer.analyze("İçindekiler: Su, tatlandırıcılar (aspartam, asesülfam K), asitlik düzenleyici (sitrik asit), aroma", AnalysisMeta(verifiedIngredients = true))
        assertTrue(a.matched.any { it.id == "e951" })
        assertTrue(a.score < 60)
    }

    @Test fun capitalTurkishIHeaderIsDetected() {
        assertTrue(analyzer.analyze("İÇİNDEKİLER: SU, TUZ").section.foundHeader)
        assertTrue(analyzer.analyze("İçindekiler: su, tuz").section.foundHeader)
    }

    @Test fun barcodeValidation() {
        assertEquals("4006381333931", Barcode.normalize("4006 3813 33931"))
        assertNull(Barcode.normalize("4006381333932"))
    }

    @Test fun offNutritionKeepsKcal() {
        val json = """{"status":1,"product":{"product_name":"X","ingredients_text":"şeker, un","nutriments":{"energy-kcal_100g":520,"sugars_100g":38,"fat_100g":26,"saturated-fat_100g":13,"salt_100g":0.4,"proteins_100g":5}}}"""
        val p = OffMapper.parse(json, "1")!!
        assertEquals(520.0, p.nutrition!!.energyKcal!!, 1e-9)
    }

    @Test fun aiExplanationWithInventedNumberIsRejected() {
        val facts = "Genel puan: 59/100 (DİKKAT)."
        assertNull(AiGuardrails.validateExplanation(facts, "Ürün 59 puan aldı ve günlük ihtiyacın %80'i karşılanıyor, dikkat et."))
        assertNotNull(AiGuardrails.validateExplanation(facts, "Ürün 59 puan aldı; dikkatli tüketmek mantıklı olur."))
    }

    @Test fun aiOcrCleanupRejectsInventedIngredients() {
        val raw = "Bugday unu, sekeı, palm yagi"
        assertNull(AiGuardrails.validateOcrCleanup(raw, "Süt tozu\nKakao\nFındık\nVanilin"))
        assertNotNull(AiGuardrails.validateOcrCleanup(raw, "Buğday unu\nŞeker\nPalm yağı"))
    }
}

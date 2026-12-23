package com.temizetiket.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * JS motoru (temiz-etiket v9.1) ile Kotlin motoru arasındaki birebir uyumu doğrular.
 * golden*.json dosyaları `node gen_golden.js` / `node gen_fuzz.js` ile gerçek JS motorundan üretildi.
 * Puanlama kurallarını bilerek değiştirirsen bu testler kırılır: JS tarafını değiştirip golden dosyalarını yeniden üret.
 */
class EngineParityTest {
    private fun res(name: String) = javaClass.classLoader!!.getResourceAsStream(name)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun handWrittenCases() {
        val errors = ParityRunner.run(res("ingredients.json"), res("golden.json"))
        assertEquals(errors.drop(1).joinToString("\n"), 0, errors.size - 1)
    }

    @Test fun fuzzCases() {
        val errors = ParityRunner.run(res("ingredients.json"), res("golden_fuzz.json"))
        assertEquals(errors.drop(1).take(20).joinToString("\n"), 0, errors.size - 1)
    }
}

package com.temizetiket.app.engine

/** OCR metninden "İçindekiler" bölümünü ve besin tablosunu ayıklar. */
object LabelParser {
    private val HEADER = Regex("(?:^|\\n|\\b)(?:icindekiler|ingredients|bilesenler)\\s*[:\\-]?")
    private val STOP = Regex(
        "(?:\\n\\s*)?(?:besin\\s+degerleri|nutrition\\s+facts|nutritional\\s+information|enerji\\s+ve\\s+besin|" +
            "net\\s+miktar|saklama\\s+kosullari|son\\s+tuketim|tavsiye\\s+edilen\\s+tuketim)\\s*[:\\-]?"
    )
    private val NUTRITION_LINE = Regex(
        "(?:enerji|energy|protein|yag|doymus|seker|karbonhidrat|lif|tuz|sodyum|fat|saturates|sugars|salt)" +
            "\\s*[^0-9]{0,8}[0-9]+(?:[,.][0-9]+)?\\s*(?:g|mg|kj|kcal)\\b",
        RegexOption.IGNORE_CASE
    )
    private val NUTRITION_TITLE = Regex("^(?:besin degerleri|nutrition facts|nutrition|enerji|energy|kalori)$", RegexOption.IGNORE_CASE)
    private val SIGNAL = Regex(
        "\\b(?:e\\s*\\d{3}|un|su|seker|tuz|yag|nisasta|süt|sut|yumurta|kakao|pirinc|yulaf|aroma|koruyucu|renklendirici|" +
            "emulgator|tatlandirici|sirke|baharat|meyve|sebze|baklagil)\\b",
        RegexOption.IGNORE_CASE
    )
    private val NL = Regex("\\n+")
    private val SEG = Regex("[,;\\n]+")
    private val TABS_SPACES = Regex("[\\t ]+")

    fun extractIngredientSection(rawText: String?): SectionResult {
        val raw = (rawText ?: "").replace("\r", "\n").replace(TABS_SPACES, " ")
        if (raw.isBlank()) return SectionResult("", false, "düşük", emptyList())

        val folded = TrText.foldPreserveLength(raw)
        val hm = HEADER.find(folded)
        val found = hm != null
        var text = if (hm != null) raw.substring(hm.range.first + hm.value.length) else raw
        val foldedStop = TrText.foldPreserveLength(text)
        val sm = STOP.find(foldedStop)
        if (sm != null && sm.range.first > 10) text = text.substring(0, sm.range.first)

        var lines = text.split(NL).map { it.trim() }.filter { it.isNotEmpty() }
        lines = lines.filter { line ->
            val n = TrText.normalize(line)
            when {
                NUTRITION_LINE.containsMatchIn(n) -> false
                NUTRITION_TITLE.containsMatchIn(n) -> false
                else -> true
            }
        }
        text = lines.joinToString("\n")
        val pieces = text.split(SEG).map { it.trim() }.filter { it.length >= 2 }
        val signals = pieces.count { SIGNAL.containsMatchIn(TrText.normalize(it)) }
        val confidence = when {
            found && pieces.size >= 2 -> "yüksek"
            signals >= 2 -> "orta"
            else -> "düşük"
        }
        return SectionResult(text, found, confidence, pieces)
    }

    fun countIngredientLikeTokens(rawText: String?): Int {
        val sec = extractIngredientSection(rawText).text
        val t = TrText.normalize(if (sec.isNotEmpty()) sec else (rawText ?: ""))
        return if (t.isEmpty()) 0 else t.split(Regex("[,\\n;]+")).map { it.trim() }.count { it.length >= 2 }
    }

    // ---------------------------------------------------------------- besin tablosu
    private val BEVERAGE = Regex("(?:icecek|drink|beverage|gazli icecek|meyve suyu|sütlü icecek|sutlu icecek)", RegexOption.IGNORE_CASE)
    private val P100 = Regex("100\\s*(?:g|gr|ml)\\b")
    private val P100B = Regex("100g|100ml")
    private val SERVING = Regex("porsiyon|per serving|serving size")
    private val TAB = Regex("[\\t]+")

    private class Def(val key: String, val label: Regex, val unit: String)

    private val DEFS = listOf(
        Def("energyKcal", Regex("(?:enerji|energy)", RegexOption.IGNORE_CASE), "(?:kcal|kkal)"),
        Def("energyKj", Regex("(?:enerji|energy)", RegexOption.IGNORE_CASE), "kj"),
        Def("sugars", Regex("(?:şekerler|sekerler|şeker|seker|sugars|sugar)", RegexOption.IGNORE_CASE), "g"),
        Def("saturatedFat", Regex("(?:doymuş yağ|doymus yag|doymuş yağ asitleri|doymus yag asitleri|saturates|saturated fat)", RegexOption.IGNORE_CASE), "g"),
        Def("fat", Regex("(?:yağ|yag|fat)", RegexOption.IGNORE_CASE), "g"),
        Def("salt", Regex("(?:tuz|salt)", RegexOption.IGNORE_CASE), "g"),
        Def("sodium", Regex("(?:sodyum|sodium)", RegexOption.IGNORE_CASE), "(?:mg|g)"),
        Def("proteins", Regex("(?:protein|proteinler)", RegexOption.IGNORE_CASE), "g"),
        Def("fiber", Regex("(?:lif|fiber|fibre)", RegexOption.IGNORE_CASE), "g"),
    )

    private fun valuesAfterLabel(line: String, label: Regex, unit: String): List<Double> {
        val n = TrText.normalize(line)
        val m = label.find(n) ?: return emptyList()
        val tail = n.substring(m.range.first + m.value.length)
        val re = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*$unit", RegexOption.IGNORE_CASE)
        return re.findAll(tail).mapNotNull { it.groupValues[1].replaceFirst(',', '.').toDoubleOrNull() }
            .filter { it.isFinite() }.toList()
    }

    fun parseNutritionFromOCR(rawText: String?): Nutrition {
        val raw = (rawText ?: "").replace("\r", "\n")
        val t = TrText.normalize(raw)
        if (t.isEmpty()) return Nutrition()
        val isBeverage = BEVERAGE.containsMatchIn(t)

        val lines = raw.split(NL).map { it.replace(TAB, " ").trim() }.filter { it.isNotEmpty() }
        val normLines = lines.map { TrText.normalize(it) }
        var has100 = false
        var hasServing = false
        var first100 = false
        var second100 = false
        for (l in normLines) {
            if (P100.containsMatchIn(l) || P100B.containsMatchIn(l)) has100 = true
            if (SERVING.containsMatchIn(l)) hasServing = true
            if (has100 && hasServing) {
                val p100 = l.indexOf("100")
                val ps = listOf("porsiyon", "per serving", "serving").minOf { x -> l.indexOf(x).let { z -> if (z < 0) 9999 else z } }
                first100 = p100 >= 0 && p100 < ps
                second100 = p100 >= 0 && p100 > ps
                break
            }
        }
        val columnAmbiguous = has100 && hasServing && !(first100 || second100)
        val columnMode = when {
            has100 && hasServing -> if (first100) "100g-first" else if (second100) "100g-second" else "ambiguous"
            has100 -> "100g-only"
            hasServing -> "serving-only"
            else -> "unknown"
        }

        val out = HashMap<String, Double?>()
        for (d in DEFS) {
            var vals: List<Double> = emptyList()
            for (line in lines) {
                vals = valuesAfterLabel(line, d.label, d.unit)
                if (vals.isNotEmpty()) break
            }
            if (vals.isEmpty()) continue
            var value: Double? = null
            if (vals.size == 1) {
                if (columnMode == "100g-only" || columnMode == "unknown") value = vals[0]
            } else {
                value = when (columnMode) {
                    "100g-first" -> vals[0]
                    "100g-second" -> vals[1]
                    else -> null
                }
            }
            if (value != null) out[d.key] = value
        }
        var salt = out["salt"]
        val sodium = out["sodium"]
        if (sodium != null && salt == null) salt = sodium * 2.5 / 1000
        val vals = linkedMapOf(
            "energyKcal" to out["energyKcal"], "energyKj" to out["energyKj"], "sugars" to out["sugars"],
            "fat" to out["fat"], "saturatedFat" to out["saturatedFat"], "salt" to salt,
            "proteins" to out["proteins"], "fiber" to out["fiber"],
        )
        val found = vals.filterValues { it != null }.keys.toList()
        val confidence = when {
            found.size >= 6 && !columnAmbiguous -> "yüksek"
            found.size >= 4 && !columnAmbiguous -> "orta"
            found.size >= 4 && columnAmbiguous -> "düşük"
            else -> "düşük"
        }
        return Nutrition(
            energyKcal = vals["energyKcal"], energyKj = vals["energyKj"], sugars = vals["sugars"], fat = vals["fat"],
            saturatedFat = vals["saturatedFat"], salt = vals["salt"], sodium = sodium, proteins = vals["proteins"],
            fiber = vals["fiber"], isBeverage = isBeverage, found = found, source = "ocr",
            columnMode = columnMode, columnAmbiguous = columnAmbiguous, confidence = confidence,
        )
    }
}

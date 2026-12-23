package com.temizetiket.app.engine

/**
 * Bağımlılıksız küçük JSON ayrıştırıcı (org.json / kotlinx.serialization gerektirmez).
 * Çıktı: Map<String, Any?>, List<Any?>, String, Double, Boolean, null.
 * Motor katmanının hem Android'de hem düz JVM birim testlerinde aynı şekilde çalışması için.
 */
object MiniJson {
    fun parse(text: String): Any? {
        val p = Parser(text)
        p.skipWs()
        val v = p.readValue()
        p.skipWs()
        require(p.eof()) { "JSON sonunda beklenmeyen içerik: ${p.pos}" }
        return v
    }

    private class Parser(val s: String) {
        var pos = 0
        fun eof() = pos >= s.length
        fun skipWs() { while (pos < s.length && s[pos].isWhitespace()) pos++ }

        fun readValue(): Any? {
            skipWs()
            require(!eof()) { "JSON beklenmedik şekilde bitti" }
            return when (val c = s[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) readNumber() else error("Beklenmeyen karakter '$c' @$pos")
            }
        }

        fun literal(word: String, value: Any?): Any? {
            require(s.startsWith(word, pos)) { "Geçersiz sabit @$pos" }
            pos += word.length
            return value
        }

        fun readNumber(): Double {
            val start = pos
            if (s[pos] == '-') pos++
            while (pos < s.length && (s[pos].isDigit() || s[pos] in ".eE+-")) pos++
            return s.substring(start, pos).toDouble()
        }

        fun readString(): String {
            pos++ // açılış tırnağı
            val sb = StringBuilder()
            while (true) {
                require(!eof()) { "Kapanmamış string" }
                val c = s[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val e = s[pos++]
                        when (e) {
                            '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000C'); 'n' -> sb.append('\n')
                            'r' -> sb.append('\r'); 't' -> sb.append('\t')
                            'u' -> { sb.append(s.substring(pos, pos + 4).toInt(16).toChar()); pos += 4 }
                            else -> error("Geçersiz kaçış \\$e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        fun readArray(): List<Any?> {
            pos++
            val out = ArrayList<Any?>()
            skipWs()
            if (s[pos] == ']') { pos++; return out }
            while (true) {
                out.add(readValue())
                skipWs()
                when (s[pos++]) { ',' -> continue; ']' -> return out; else -> error("Dizide ',' veya ']' bekleniyordu @$pos") }
            }
        }

        fun readObject(): Map<String, Any?> {
            pos++
            val out = LinkedHashMap<String, Any?>()
            skipWs()
            if (s[pos] == '}') { pos++; return out }
            while (true) {
                skipWs()
                val k = readString()
                skipWs()
                require(s[pos++] == ':') { "':' bekleniyordu @$pos" }
                out[k] = readValue()
                skipWs()
                when (s[pos++]) { ',' -> continue; '}' -> return out; else -> error("Nesnede ',' veya '}' bekleniyordu @$pos") }
            }
        }
    }
}

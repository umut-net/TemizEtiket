package com.temizetiket.app.engine

/** Barkod doğrulama (EAN-13, EAN-8, UPC-A, UPC-E) — v9 JS mantığının portu. */
object Barcode {
    private fun digitsOnly(s: String?) = (s ?: "").filter { it.isDigit() }

    fun validEan13(d: String): Boolean {
        if (d.length != 13 || !d.all { it.isDigit() }) return false
        var sum = 0
        for (i in 0 until 12) sum += (d[i] - '0') * (if (i % 2 == 1) 3 else 1)
        return (10 - sum % 10) % 10 == d[12] - '0'
    }

    fun validEan8(d: String): Boolean {
        if (d.length != 8 || !d.all { it.isDigit() }) return false
        var sum = 0
        for (i in 0 until 7) sum += (d[i] - '0') * (if (i % 2 == 1) 3 else 1)
        return (10 - sum % 10) % 10 == d[7] - '0'
    }

    fun validUpcA(d: String): Boolean {
        if (d.length != 12 || !d.all { it.isDigit() }) return false
        var sum = 0
        for (i in 0 until 11) sum += (d[i] - '0') * (if (i % 2 == 1) 1 else 3)
        return (10 - sum % 10) % 10 == d[11] - '0'
    }

    fun expandUpcE(d: String): String? {
        if (d.length != 8 || !d.all { it.isDigit() }) return null
        val ns = d[0]
        if (ns != '0' && ns != '1') return null
        val x = d.substring(1, 7)
        val z = x[5]
        val u = when {
            z <= '2' -> "" + ns + x[0] + x[1] + z + "0000" + x[2] + x[3] + x[4]
            z == '3' -> "" + ns + x[0] + x[1] + x[2] + "00000" + x[3] + x[4]
            z == '4' -> "" + ns + x[0] + x[1] + x[2] + x[3] + "00000" + x[4]
            else -> "" + ns + x[0] + x[1] + x[2] + x[3] + x[4] + "0000" + z
        }
        var sum = 0
        for (i in 0 until 11) sum += (u[i] - '0') * (if (i % 2 == 1) 1 else 3)
        return u + ((10 - sum % 10) % 10)
    }

    fun validUpcE(d: String): Boolean = expandUpcE(d)?.let { validUpcA(it) } ?: false

    /** Geçerli ise yalnızca rakamlardan oluşan barkodu, değilse null döndürür. */
    fun normalize(s: String?): String? {
        val d = digitsOnly(s)
        return if (validEan13(d) || validEan8(d) || validUpcA(d) || validUpcE(d)) d else null
    }

    /** Open Food Facts'te denenecek barkod adayları (UPC-E için genişletilmiş biçim dahil). */
    fun lookupCandidates(code: String?, allowRaw: Boolean = false): List<String> {
        val d = digitsOnly(code)
        if (allowRaw && d.length in 6..14) return listOf(d)
        val out = ArrayList<String>()
        if (validEan13(d) || validEan8(d) || validUpcA(d)) out.add(d)
        if (validUpcE(d)) {
            expandUpcE(d)?.let { if (it !in out) out.add(it) }
            if (d !in out) out.add(d)
        }
        return out
    }
}

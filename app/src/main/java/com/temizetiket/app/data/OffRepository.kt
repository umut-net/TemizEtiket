package com.temizetiket.app.data

import com.temizetiket.app.engine.Barcode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Open Food Facts v2 ürün sorgusu. Ağ yoksa/ürün yoksa null döner. */
class OffRepository {
    suspend fun fetch(rawBarcode: String): OffProduct? = withContext(Dispatchers.IO) {
        for (code in Barcode.lookupCandidates(rawBarcode)) {
            val url = "https://world.openfoodfacts.org/api/v2/product/" +
                URLEncoder.encode(code, "UTF-8") + ".json?fields=" + OffMapper.FIELDS
            val body = get(url) ?: continue
            OffMapper.parse(body, code)?.let { return@withContext it }
        }
        null
    }

    private fun get(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        // Open Food Facts, uygulamaların kendini tanıtmasını ister.
        c.setRequestProperty("User-Agent", "TemizEtiket-Android/0.1 (iletisim: ornek@eposta.com)")
        if (c.responseCode == 200) c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else null
    } catch (_: Exception) {
        null
    }
}

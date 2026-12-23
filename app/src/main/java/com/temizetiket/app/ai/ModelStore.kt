package com.temizetiket.app.ai

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Gemma (.litertlm) model dosyasının yerel deposu.
 * Model APK'ya gömülmez. Kullanıcı lisansı kabul edip dosyayı kendisi seçer (Gemma lisansı onay ister);
 * ileride kendi sunucundan indirme eklenebilir.
 */
class ModelStore(private val context: Context) {
    private val dir = File(context.filesDir, "models").apply { mkdirs() }
    val modelFile: File get() = File(dir, "gemma.litertlm")

    fun isInstalled(): Boolean = modelFile.exists() && modelFile.length() > 100L * 1024 * 1024

    fun sizeMb(): Long = if (modelFile.exists()) modelFile.length() / (1024 * 1024) else 0

    /** Toplam RAM. E2B için ~4-5 GB, E4B için ~6+ GB önerilir; düşük RAM'de uygulama kapanabilir. */
    fun totalRamBytes(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.totalMem
    }

    fun ramLooksSufficient(): Boolean = totalRamBytes() >= 5_000_000_000L

    suspend fun importFrom(uri: Uri, onProgress: (Long) -> Unit = {}): Boolean = withContext(Dispatchers.IO) {
        val tmp = File(dir, "gemma.litertlm.part")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(1 shl 20)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        total += n
                        onProgress(total)
                    }
                }
            } ?: return@withContext false
            modelFile.delete()
            tmp.renameTo(modelFile)
        } catch (_: Exception) {
            tmp.delete()
            false
        }
    }

    fun delete() { modelFile.delete() }
}

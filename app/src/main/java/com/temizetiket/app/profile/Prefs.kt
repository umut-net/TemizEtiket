package com.temizetiket.app.profile

import android.content.Context
import com.temizetiket.app.ai.AiPreference
import com.temizetiket.app.engine.UserProfile

/** Tüm kullanıcı verisi yalnızca cihazda (SharedPreferences) tutulur; hiçbir yere gönderilmez. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("temiz_etiket", Context.MODE_PRIVATE)

    var profile: UserProfile
        get() = UserProfile(
            diet = sp.getStringSet("diet", mutableSetOf())?.toSet() ?: emptySet(),
            allergens = sp.getStringSet("allergens", mutableSetOf())?.toSet() ?: emptySet(),
        )
        set(v) {
            // SharedPreferences expects MutableSet; copy to avoid exposing persisted sets to mutation.
            sp.edit()
                .putStringSet("diet", v.diet.toMutableSet())
                .putStringSet("allergens", v.allergens.toMutableSet())
                .apply()
        }

    var aiPreference: AiPreference
        get() = runCatching { AiPreference.valueOf(sp.getString("ai_pref", "AUTO")!!) }.getOrDefault(AiPreference.AUTO)
        set(v) { sp.edit().putString("ai_pref", v.name).apply() }

    /** OCR metnini yerel yapay zekayla düzelt (varsayılan kapalı: puan, ham OCR'dan hesaplanır). */
    var aiOcrCleanup: Boolean
        get() = sp.getBoolean("ai_ocr_cleanup", false)
        set(v) { sp.edit().putBoolean("ai_ocr_cleanup", v).apply() }
}

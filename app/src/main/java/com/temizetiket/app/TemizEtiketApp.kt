package com.temizetiket.app

import android.app.Application
import com.temizetiket.app.ai.AiPipeline
import com.temizetiket.app.ai.AiRouter
import com.temizetiket.app.ai.GeminiNanoAssistant
import com.temizetiket.app.ai.GemmaAssistant
import com.temizetiket.app.ai.ModelStore
import com.temizetiket.app.data.OffRepository
import com.temizetiket.app.engine.IngredientDb
import com.temizetiket.app.engine.LabelAnalyzer
import com.temizetiket.app.profile.Prefs

/** Basit bağımlılık kabı (DI kütüphanesi gerektirmez). */
class AppContainer(app: Application) {
    val prefs = Prefs(app)
    val analyzer: LabelAnalyzer by lazy {
        val json = app.assets.open("ingredients.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        LabelAnalyzer(IngredientDb.fromJson(json))
    }
    val off = OffRepository()
    val modelStore = ModelStore(app)
    val nano = GeminiNanoAssistant()
    val gemma = GemmaAssistant(app, modelStore)
    val router = AiRouter(nano, gemma, prefs)
    val ai = AiPipeline { router.pick() }
}

class TemizEtiketApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

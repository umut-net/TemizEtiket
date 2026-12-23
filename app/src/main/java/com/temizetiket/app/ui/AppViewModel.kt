package com.temizetiket.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.temizetiket.app.AppContainer
import com.temizetiket.app.TemizEtiketApp
import com.temizetiket.app.ai.AiBackend
import com.temizetiket.app.ai.AiPreference
import com.temizetiket.app.ai.AiStatus
import com.temizetiket.app.ai.FactSheet
import com.temizetiket.app.data.OffMapper
import com.temizetiket.app.engine.Analysis
import com.temizetiket.app.engine.AnalysisMeta
import com.temizetiket.app.engine.ProfileWarnings
import com.temizetiket.app.engine.UserProfile
import com.temizetiket.app.ocr.LabelOcr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ResultUi(
    val analysis: Analysis,
    val title: String?,
    val subtitle: String?,
    val barcode: String?,
    val officialNutriGrade: String?,
    val warnings: List<String>,
    val source: String,
    val usedAiCleanup: Boolean,
)

sealed interface Screen {
    data object Home : Screen
    data class Busy(val message: String) : Screen
    data class Result(val data: ResultUi) : Screen
    data class Error(val message: String) : Screen
    data object Settings : Screen
}

sealed interface AiSummary {
    data object None : AiSummary
    data object Loading : AiSummary
    data class Ready(val text: String, val backend: AiBackend) : AiSummary
    data class Failed(val message: String) : AiSummary
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val c: AppContainer = (app as TemizEtiketApp).container

    var screen by mutableStateOf<Screen>(Screen.Home)
private var _aiPreference by mutableStateOf(c.prefs.aiPreference)
val aiPreference: AiPreference get() = _aiPreference

private var _ocrCleanup by mutableStateOf(c.prefs.aiOcrCleanup)
val ocrCleanup: Boolean get() = _ocrCleanup
        private set
    var aiPreference by mutableStateOf(c.prefs.aiPreference)
        private set
    var ocrCleanup by mutableStateOf(c.prefs.aiOcrCleanup)
        private set
    var nanoStatus by mutableStateOf<AiStatus?>(null)
        private set
    var gemmaStatus by mutableStateOf<AiStatus?>(null)
        private set
    var aiTask by mutableStateOf<String?>(null)
        private set

    fun goHome() { screen = Screen.Home; aiSummary = AiSummary.None }
    fun showError(msg: String) { screen = Screen.Error(msg) }

    // ------------------------------------------------------------------ analiz akışları
    fun analyzeBarcode(code: String) = viewModelScope.launch {
        screen = Screen.Busy("Ürün aranıyor…")
        val p = c.off.fetch(code)
        if (p == null) {
            screen = Screen.Error("Bu barkod Open Food Facts'te bulunamadı (ya da internet yok). Etiketin içindekiler kısmını fotoğraflayarak devam edebilirsin.")
            return@launch
        }
        val analysis = withContext(Dispatchers.Default) {
            c.analyzer.analyze(
                OffMapper.analysisText(p),
                AnalysisMeta(p.name, p.categoryText, verifiedIngredients = p.ingredientsText.isNotEmpty()),
                nutritionOverride = p.nutrition,
                officialNova = p.novaGroup,
            )
        }
        showResult(ResultUi(analysis, p.name, p.brands, p.barcode, p.nutriScoreGrade?.uppercase(), warningsFor(analysis), "barkod", false))
    }

    fun analyzePhoto(context: Context, uri: Uri) = viewModelScope.launch {
        screen = Screen.Busy("Etiket okunuyor…")
        val raw = try { LabelOcr.read(context, uri) } catch (e: Exception) { "" }
        if (raw.isBlank()) { screen = Screen.Error("Fotoğraftan metin okunamadı. Daha net ve yakından çekmeyi dene."); return@launch }
        var text = raw
        var usedAi = false
        if (c.prefs.aiOcrCleanup) {
            screen = Screen.Busy("Yapay zeka metni düzeltiyor…")
            c.ai.cleanOcr(raw)?.let { text = it.text; usedAi = true }
        }
        val analysis = withContext(Dispatchers.Default) { c.analyzer.analyze(text) }
        showResult(ResultUi(analysis, null, null, null, null, warningsFor(analysis), "etiket", usedAi))
    }

    fun analyzeText(text: String) = viewModelScope.launch {
        screen = Screen.Busy("Analiz ediliyor…")
        val analysis = withContext(Dispatchers.Default) { c.analyzer.analyze(text) }
        showResult(ResultUi(analysis, null, null, null, null, warningsFor(analysis), "metin", false))
    }

    private fun warningsFor(a: Analysis) = ProfileWarnings.check(a.matched, profile)

    private fun showResult(r: ResultUi) { aiSummary = AiSummary.None; screen = Screen.Result(r) }

    // ------------------------------------------------------------------ yapay zeka özeti (isteğe bağlı)
    fun requestSummary(r: ResultUi) = viewModelScope.launch {
        aiSummary = AiSummary.Loading
        val facts = FactSheet.build(r.analysis, r.title, r.warnings)
        val out = c.ai.explain(facts)
fun setAiPreference(p: AiPreference) {
    c.prefs.aiPreference = p
    _aiPreference = p
}

fun setOcrCleanup(v: Boolean) {
    c.prefs.aiOcrCleanup = v
    _ocrCleanup = v
}
    }

    // ------------------------------------------------------------------ ayarlar
    fun openSettings() { screen = Screen.Settings; refreshAiStatus() }

    fun refreshAiStatus() = viewModelScope.launch {
        val (n, g) = c.router.statuses()
        nanoStatus = n; gemmaStatus = g
    }

    fun saveProfile(p: UserProfile) { c.prefs.profile = p; profile = p }
    fun setAiPreference(p: AiPreference) { c.prefs.aiPreference = p; aiPreference = p }
    fun setOcrCleanup(v: Boolean) { c.prefs.aiOcrCleanup = v; ocrCleanup = v }

    fun downloadNano() = viewModelScope.launch {
        aiTask = "Gemini Nano indiriliyor…"
        val ok = c.nano.download { aiTask = "Gemini Nano indiriliyor… ${it / (1024 * 1024)} MB" }
        aiTask = null
        refreshAiStatus()
        if (!ok) aiTask = "İndirme tamamlanamadı."
    }

    fun importGemma(uri: Uri) = viewModelScope.launch {
        aiTask = "Model kopyalanıyor…"
        val ok = c.modelStore.importFrom(uri) { aiTask = "Model kopyalanıyor… ${it / (1024 * 1024)} MB" }
        aiTask = if (ok) null else "Model içe aktarılamadı."
        refreshAiStatus()
    }

    fun deleteGemma() { c.gemma.close(); c.modelStore.delete(); refreshAiStatus() }

    override fun onCleared() { c.gemma.close() }
}

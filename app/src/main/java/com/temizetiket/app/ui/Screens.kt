@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.temizetiket.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.temizetiket.app.ai.AiBackend
import com.temizetiket.app.ai.AiPreference
import com.temizetiket.app.ai.AiStatus
import com.temizetiket.app.engine.DisplayNote
import com.temizetiket.app.engine.ProfileWarnings
import com.temizetiket.app.engine.Tier
import com.temizetiket.app.engine.UserProfile
import com.temizetiket.app.engine.Verdict
import com.temizetiket.app.ocr.BarcodeScanner
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun App(vm: AppViewModel = viewModel()) {
    val s = vm.screen
    BackHandler(enabled = s !is Screen.Home) { vm.goHome() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("TEMİZ ETİKET", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Brand, titleContentColor = Palette.Paper, actionIconContentColor = Palette.Paper),
                actions = { TextButton(onClick = { vm.openSettings() }) { Text("⚙ Ayarlar", color = Palette.Paper) } },
            )
        },
        containerColor = Palette.Paper,
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (s) {
                Screen.Home -> HomeScreen(vm)
                is Screen.Busy -> Centered { CircularProgressIndicator(color = Palette.Brand); Spacer(Modifier.height(16.dp)); Text(s.message) }
                is Screen.Result -> ResultScreen(vm, s.data)
                is Screen.Error -> Centered {
                    Text("⚠️", fontSize = 40.sp); Spacer(Modifier.height(8.dp))
                    Text(s.message, color = Palette.InkSoft, modifier = Modifier.padding(horizontal = 24.dp))
                    Spacer(Modifier.height(16.dp)); Button(onClick = { vm.goHome() }) { Text("Ana sayfa") }
                }
                Screen.Settings -> SettingsScreen(vm)
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, content = content)

// ===================================================================== ANA SAYFA
@Composable
private fun HomeScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var showText by remember { mutableStateOf(false) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingUri
        if (ok && u != null) vm.analyzePhoto(ctx, u)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.analyzePhoto(ctx, uri)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ürünü tara,\niçeriğini öğren", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
        Text("Puanı sabit kurallar hesaplar; yapay zeka yalnızca açıklar ve her zaman cihazında çalışır.", color = Palette.InkSoft)
        Spacer(Modifier.height(8.dp))
        BigButton("📷  Etiketi Fotoğrafla", primary = true) {
            val f = File(ctx.cacheDir, "label_${System.currentTimeMillis()}.jpg")
            val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            pendingUri = u
            takePicture.launch(u)
        }
        BigButton("🔍  Barkod Tara") {
            scope.launch { BarcodeScanner.scan(ctx)?.let { vm.analyzeBarcode(it) } }
        }
        BigButton("🖼️  Galeriden Seç") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        BigButton("✍️  Metin Yapıştır") { showText = true }
        Spacer(Modifier.height(8.dp))
        Text("Bu uygulama tıbbi tavsiye vermez. Alerjin varsa etiketi her zaman kendin de kontrol et.", fontSize = 12.sp, color = Palette.InkSoft)
    }
    if (showText) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showText = false },
            title = { Text("İçindekiler listesi") },
            text = { OutlinedTextField(text, { text = it }, minLines = 5, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Un, şeker, palm yağı, E322…") }) },
            confirmButton = { TextButton(onClick = { showText = false; if (text.isNotBlank()) vm.analyzeText(text) }) { Text("Analiz et") } },
            dismissButton = { TextButton(onClick = { showText = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun BigButton(label: String, primary: Boolean = false, onClick: () -> Unit) {
    if (primary) Button(onClick, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(12.dp)) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    else OutlinedButton(onClick, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(12.dp), border = BorderStroke(2.dp, Palette.Brand)) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.Brand)
    }
}

// ===================================================================== SONUÇ
private fun verdictLabel(v: Verdict) = when (v) { Verdict.SAFE -> "TEMİZ"; Verdict.CAUTION -> "DİKKAT"; Verdict.RISKY -> "RİSKLİ"; Verdict.UNKNOWN -> "BELİRSİZ" }
private fun verdictDesc(v: Verdict) = when (v) {
    Verdict.SAFE -> "Ürün genel olarak sade bir içerik listesine sahip görünüyor."
    Verdict.CAUTION -> "Ürün, ölçülü tüketilmesi önerilen unsurlar içeriyor."
    Verdict.RISKY -> "Ürün, kaçınılması sıkça önerilen unsurlar içeriyor."
    Verdict.UNKNOWN -> "Bu ürünü güvenilir şekilde değerlendirmek için yeterli veri bulamadık. Fotoğrafı daha net çekmeyi ya da içeriği elle yazmayı dene."
}
private fun tierColor(t: Tier) = when (t) { Tier.SAFE -> Palette.Safe; Tier.CAUTION -> Palette.Caution; Tier.RISKY -> Palette.Risky }

@Composable
private fun ResultScreen(vm: AppViewModel, r: ResultUi) {
    val a = r.analysis
    val color = Palette.of(a.verdict)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (r.warnings.isNotEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF1DBD7)), border = BorderStroke(1.5.dp, Palette.Risky)) {
                Column(Modifier.padding(12.dp)) {
                    Text("⚠️ PROFİLİNLE UYUŞMAYABİLİR", fontWeight = FontWeight.ExtraBold, color = Palette.Risky, fontSize = 13.sp)
                    r.warnings.forEach { Text("• $it", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                r.title?.let { Text(it, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                listOfNotNull(r.subtitle, r.barcode?.let { "Barkod: $it" }).takeIf { it.isNotEmpty() }?.let { Text(it.joinToString(" · "), fontSize = 12.sp, color = Palette.InkSoft) }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.size(104.dp).clip(CircleShape).background(color.copy(alpha = 0.10f)).border(3.dp, color, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(verdictLabel(a.verdict), color = color, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                }
                Text(if (a.verdict == Verdict.UNKNOWN) "—" else "${a.score}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, color = color)
                Text("/ 100 TEMİZLİK SKORU", fontSize = 11.sp, color = Palette.InkSoft, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text(verdictDesc(a.verdict), color = Palette.InkSoft, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 8.dp))
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.officialNutriGrade?.let { Pill("Nutri-Score $it", gradeColor(it)) }
                        ?: a.nutriEstimate?.grade?.let { Pill("Tahmini Nutri-Score $it", gradeColor(it)) }
                    a.novaEstimate?.let {
                        val official = it.source != null
                        Pill((if (official) "NOVA ${it.group}" else "Tahmini NOVA ${it.group}"), if (it.group <= 2) Palette.Safe else if (it.group == 3) Palette.Caution else Palette.Risky)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("PUAN DAĞILIMI", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Palette.InkSoft, letterSpacing = 1.sp)
                    Text("Temiz etiket ${a.breakdown.cleanLabel} · ${a.breakdown.nutrition?.let { "Besin $it" } ?: "Besin verisi yok"} · İşlenmişlik ${a.breakdown.processing}", fontSize = 13.sp)
                    a.breakdown.caps.forEach { Text("▪ $it", fontSize = 13.sp, color = Palette.Risky) }
                    a.breakdown.issues.forEach { Text("▪ $it", fontSize = 13.sp, color = Palette.Caution) }
                    a.breakdown.positives.forEach { Text("▪ $it", fontSize = 13.sp, color = Palette.Safe) }
                }
            }
        }
        item { AiCard(vm, r) }
        if (a.nutrition.found.isNotEmpty()) item {
            val n = a.nutrition
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp)) {
                    Text("BESİN DEĞERLERİ (100 g/ml)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Palette.InkSoft, letterSpacing = 1.sp)
                    listOf(
                        "Enerji" to n.energyKcal?.let { "${it.toInt()} kcal" }, "Şeker" to n.sugars?.let { "%.1f g".format(java.util.Locale.US, it) },
                        "Yağ" to n.fat?.let { "%.1f g".format(java.util.Locale.US, it) }, "Doymuş yağ" to n.saturatedFat?.let { "%.1f g".format(java.util.Locale.US, it) },
                        "Tuz" to n.salt?.let { "%.2f g".format(java.util.Locale.US, it) }, "Protein" to n.proteins?.let { "%.1f g".format(java.util.Locale.US, it) },
                        "Lif" to n.fiber?.let { "%.1f g".format(java.util.Locale.US, it) },
                    ).forEach { (k, v) -> if (v != null) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(k, fontSize = 14.sp); Text(v, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp) } }
                }
            }
        }
        item { Text("TESPİT EDİLEN İÇERİKLER", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Palette.InkSoft, letterSpacing = 1.sp) }
        if (a.matched.isEmpty()) item { Text("Bilinen bir bileşen eşleşmesi bulunamadı.", color = Palette.InkSoft) }
        items(a.matched.size) { i ->
            val m = a.matched[i]
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(tierColor(m.tier)))
                    Spacer(Modifier.size(8.dp))
                    Text(m.item.display + if (m.confidence == "düşük") "  (olası eşleşme)" else "", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(m.item.cat, fontSize = 11.sp, color = Palette.InkSoft)
                }
                Text(DisplayNote.of(m.item), fontSize = 13.sp, color = Palette.InkSoft, modifier = Modifier.padding(top = 2.dp, start = 18.dp))
            }
        }
        item {
            var open by remember { mutableStateOf(false) }
            Column {
                TextButton(onClick = { open = !open }) { Text(if (open) "Okunan metni gizle" else "Okunan metni göster") }
                if (open) Text((if (r.usedAiCleanup) "[Yapay zeka düzeltmeli metin]\n" else "") + a.raw.ifBlank { a.ingredientText }, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Palette.InkSoft)
            }
        }
        item { Text("Skor ve açıklamalar genel düzenleyici kaynaklara ve bilimsel görüş birliğine dayanır; OCR hata yapabilir. Bu bir tıbbi değerlendirme değildir.", fontSize = 11.sp, color = Palette.InkSoft) }
        item { Button(onClick = { vm.goHome() }, Modifier.fillMaxWidth()) { Text("Yeni tarama") } }
    }
}

private fun gradeColor(g: String) = when (g.uppercase()) { "A", "B" -> Palette.Safe; "C" -> Palette.Caution; else -> Palette.Risky }

@Composable
private fun Pill(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 11.dp, vertical = 5.dp)) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun AiCard(vm: AppViewModel, r: ResultUi) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Palette.Line)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("YAPAY ZEKA YORUMU (CİHAZDA)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Palette.InkSoft, letterSpacing = 1.sp)
            when (val s = vm.aiSummary) {
                AiSummary.None -> {
                    Text("Puan sabit kurallardan gelir; bu özet yalnızca sonucu sade bir dille anlatır.", fontSize = 13.sp, color = Palette.InkSoft)
                    OutlinedButton(onClick = { vm.requestSummary(r) }) { Text("Özet oluştur") }
                }
                AiSummary.Loading -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Spacer(Modifier.size(10.dp)); Text("Telefonda hazırlanıyor…", fontSize = 13.sp) }
                is AiSummary.Ready -> {
                    Text(s.text, fontSize = 14.sp)
                    Text("Yapay zeka yorumudur (${if (s.backend == AiBackend.GEMINI_NANO) "Gemini Nano" else "Gemma"}); puanı etkilemez, hata içerebilir.", fontSize = 11.sp, color = Palette.InkSoft)
                }
                is AiSummary.Failed -> Text(s.message, fontSize = 13.sp, color = Palette.InkSoft)
            }
        }
    }
}

// ===================================================================== AYARLAR
@Composable
private fun SettingsScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val importModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importGemma(uri) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("PROFİLİM (yalnızca cihazda)")
        Text("Beslenme tercihi", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileWarnings.DIET_LABEL.forEach { (k, label) ->
                FilterChip(selected = k in vm.profile.diet, onClick = { vm.saveProfile(vm.profile.copy(diet = vm.profile.diet.toggle(k))) }, label = { Text(label) })
            }
        }
        Text("Alerjenler", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileWarnings.ALLERGEN_LABEL.forEach { (k, label) ->
                FilterChip(selected = k in vm.profile.allergens, onClick = { vm.saveProfile(vm.profile.copy(allergens = vm.profile.allergens.toggle(k))) }, label = { Text(label) })
            }
        }
        Text("Ciddi alerjin varsa bu uygulamayı tek bilgi kaynağı yapma; etiketi kendin de oku.", fontSize = 12.sp, color = Palette.InkSoft)

        Spacer(Modifier.height(8.dp))
        SectionTitle("YEREL YAPAY ZEKA")
        StatusRow("Gemini Nano (sistem)", vm.nanoStatus)
        if (vm.nanoStatus is AiStatus.NeedsModel) OutlinedButton(onClick = { vm.downloadNano() }) { Text("Gemini Nano'yu indir") }
        StatusRow("Gemma (LiteRT-LM)", vm.gemmaStatus)
        OutlinedButton(onClick = { importModel.launch(arrayOf("*/*")) }) { Text("Gemma model dosyası seç (.litertlm)") }
        if (vm.gemmaStatus is AiStatus.Ready) TextButton(onClick = { vm.deleteGemma() }) { Text("Modeli sil", color = Palette.Risky) }
        vm.aiTask?.let { Text(it, fontSize = 13.sp, color = Palette.Brand) }
        Text("Tercih", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(AiPreference.AUTO to "Otomatik", AiPreference.NANO to "Gemini Nano", AiPreference.GEMMA to "Gemma", AiPreference.OFF to "Kapalı").forEach { (p, l) ->
                FilterChip(selected = vm.aiPreference == p, onClick = { vm.setAiPreference(p) }, label = { Text(l) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = vm.ocrCleanup, onCheckedChange = { vm.setOcrCleanup(it) })
            Spacer(Modifier.size(10.dp))
            Column { Text("OCR metnini yapay zekayla düzelt", fontWeight = FontWeight.Bold); Text("Yalnızca harf hatalarını düzeltir; uydurma içerik reddedilir. Kapalıyken puan doğrudan ham OCR'dan hesaplanır.", fontSize = 12.sp, color = Palette.InkSoft) }
        }
        Text("Yapay zeka hiçbir zaman puanı belirlemez; çıktıları doğrulanamazsa gösterilmez. Cihaz desteklemiyorsa uygulama yapay zekasız tam çalışır.", fontSize = 12.sp, color = Palette.InkSoft)
        Button(onClick = { vm.goHome() }, Modifier.fillMaxWidth()) { Text("Tamam") }
    }
}

private fun Set<String>.toggle(k: String): Set<String> = if (k in this) this - k else this + k

@Composable private fun SectionTitle(t: String) = Text(t, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Palette.Mustard, letterSpacing = 1.sp)

@Composable
private fun StatusRow(name: String, s: AiStatus?) {
    val (text, color) = when (s) {
        null -> "kontrol ediliyor…" to Palette.InkSoft
        is AiStatus.Ready -> "hazır" to Palette.Safe
        is AiStatus.NeedsModel -> s.detail to Palette.Caution
        is AiStatus.Unavailable -> s.reason to Palette.Unknown
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(text, color = color, fontSize = 13.sp)
    }
}

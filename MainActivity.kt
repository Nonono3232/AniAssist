package ph.aniassist.ui
import android.content.Intent
import android.net.Uri
import android.os.*
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import ph.aniassist.ai.pretty
import ph.aniassist.data.*
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        setContent { MaterialTheme(lightColorScheme(primary = Color(0xFF0B5D1E), background = Color.White, onBackground = Color.Black)) { App() } }
    }
}
@Composable fun Big(text: String, on: () -> Unit) = Button(on, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(text) }
@Composable fun Field(v: String, label: String, on: (String) -> Unit) = OutlinedTextField(v, on, Modifier.fillMaxWidth(), label = { Text(label) })
@Composable fun Item(text: String) = Card(Modifier.fillMaxWidth()) { Text(text, Modifier.padding(12.dp)) }
fun LazyListScope.one(c: @Composable () -> Unit) = item { c() }

@Composable fun App(vm: MainViewModel = viewModel()) {
    var tab by remember { mutableIntStateOf(0) }
    fun t(tl: String, en: String) = if (vm.tagalog) tl else en
    val tabs = listOf("📷" to "Suri", "📅" to "Abono", "🏪" to "Tindahan", "🌾" to "Tanim", "⚙" to "Farm")
    Scaffold(bottomBar = { NavigationBar { tabs.forEachIndexed { i, p ->
        NavigationBarItem(tab == i, { tab = i }, { Text(p.first) }, label = { Text(p.second) }) } } }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            one { TextButton({ vm.tagalog = !vm.tagalog }) { Text(if (vm.tagalog) "English" else "Tagalog") } }
            one { when (tab) { 0 -> Camera(vm, ::t); 1 -> Timeline(vm, ::t); 2 -> Catalog(vm, ::t); 3 -> Advisor(vm, ::t); else -> FarmForm(vm, ::t) } }
        }
    }
}
@Composable fun Stack(c: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = c)

@Composable fun Camera(vm: MainViewModel, t: (String, String) -> String) = Stack {
    val c = LocalContext.current
    var note by remember { mutableStateOf("") }
    var path by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val list by vm.dao.diagnoses().collectAsState(emptyList())
    val take = rememberLauncherForActivityResult(TakePicture()) { if (it) vm.diagnose(path, note) }
    val pick = rememberLauncherForActivityResult(GetContent()) { u: Uri? -> if (u != null) {
        val f = File(c.filesDir, "${System.currentTimeMillis()}.jpg")
        c.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { i.copyTo(it) } }
        vm.diagnose(f.path, note) } }
    val voice = rememberLauncherForActivityResult(StartActivityForResult()) {
        note = it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: note }
    Field(note, t("Ano ang napansin mo?", "What did you notice?")) { note = it }
    Big("🎤 " + t("Magsalita", "Speak")) { runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form").putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fil-PH")) } }
    Big(t("Kumuha ng litrato", "Take photo")) {
        val f = File(c.filesDir, "${System.currentTimeMillis()}.jpg"); path = f.path
        take.launch(FileProvider.getUriForFile(c, "ph.aniassist.files", f)) }
    Big(t("Pumili sa gallery", "Upload photo")) { pick.launch("image/*") }
    Text(t("Paalala: AI na tantiya ito. Gamitin lang ang produktong rehistrado sa FPA; sundin ang label, PHI, REI at magsuot ng PPE.",
        "AI estimate only. Use FPA-registered products; follow the label, PHI, REI and wear PPE."))
    list.forEach { Item(if (it.status == "DONE") pretty(it.result) else "${it.status} ${it.note} ${it.result}") }
}

@Composable fun Timeline(vm: MainViewModel, t: (String, String) -> String) = Stack {
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var ha by remember { mutableStateOf("1.0") }
    val list by vm.dao.schedule().collectAsState(emptyList())
    Text(t("Palay (lipat-tanim). HALIMBAWA lang ang dami; ipa-check sa technician.", "Transplanted rice. SAMPLE rates; confirm with a technician."))
    Field(date, t("Petsa ng paglipat (YYYY-MM-DD)", "Transplant date (YYYY-MM-DD)")) { date = it }
    Field(ha, t("Laki (ektarya; 10,000 sqm = 1)", "Area (ha; 10,000 sqm = 1)")) { ha = it }
    Big(t("Gumawa ng iskedyul", "Create schedule")) { vm.plan(date, ha) }
    Text(t("Maglagay 6–9 AM o hapon; iwasan kung may malakas na ulan.", "Apply 6–9 AM or late afternoon; avoid heavy rain."))
    list.forEach { s ->
        var actual by remember(s.id) { mutableStateOf(s.actual) }
        Item("${LocalDate.ofEpochDay(s.epochDay)} · ${s.dat} DAT\n${s.product}: ${"%.1f".format(s.kg)} kg · ${s.method}")
        Field(actual, t("Aktwal na nailagay / pagbabago", "Actual applied / deviation")) { actual = it; vm.io { vm.dao.save(s.copy(actual = it)) } }
    }
}

@Composable fun Catalog(vm: MainViewModel, t: (String, String) -> String) = Stack {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var store by remember { mutableStateOf("") }
    val list by vm.dao.inputs().collectAsState(emptyList())
    Field(name, t("Produkto / aktibong sangkap", "Product / active ingredient")) { name = it }
    Field(price, t("Presyo", "Price")) { price = it }
    Field(store, t("Tindahan", "Store")) { store = it }
    Big(t("Idagdag", "Add")) { if (name.isNotBlank()) { val i = InputItem(name = name, price = price, store = store); vm.io { vm.dao.save(i) }; name = ""; price = "" } }
    list.forEach { i ->
        Item("${i.name} · ₱${i.price} · ${i.store} · ${if (i.inStock) "Verified Local" else "Ask Agri-Supply"}")
        Row { TextButton({ vm.io { vm.dao.save(i.copy(inStock = !i.inStock)) } }) { Text("Stock ✓/✗") }
            TextButton({ vm.io { vm.dao.delete(i) } }) { Text(t("Burahin", "Delete")) } }
    }
}

@Composable fun Advisor(vm: MainViewModel, t: (String, String) -> String) = Stack {
    val farm by vm.dao.farm().collectAsState(null)
    val notes by vm.dao.notes().collectAsState(emptyList())
    var note by remember { mutableStateOf("") }
    Field(note, t("Balita sa presyo / suplay", "Market price / supply note")) { note = it }
    Big(t("I-save ang tala", "Save note")) { val n = MarketNote(text = note, epochDay = LocalDate.now().toEpochDay()); vm.io { vm.dao.save(n) }; note = "" }
    Big("Ano ang magandang itanim ngayon sa lugar ko?") {
        vm.advise("Date ${LocalDate.now()}. Farm: ${farm ?: Farm()}. Notes: ${notes.take(10).joinToString { it.text }}. Reply in ${if (vm.tagalog) "Taglish" else "English"}.") }
    Text(vm.advice)
    var kg by remember { mutableStateOf("4000") }
    var price by remember { mutableStateOf("18") }
    var cost by remember { mutableStateOf("50000") }
    Text("What-If")
    Field(kg, t("Ani (kg)", "Yield (kg)")) { kg = it }
    Field(price, t("Presyo kada kg (₱)", "Price per kg (₱)")) { price = it }
    Field(cost, t("Kabuuang gastos (₱)", "Total cost (₱)")) { cost = it }
    val y = kg.toDoubleOrNull() ?: 0.0; val p = price.toDoubleOrNull() ?: 0.0; val k = cost.toDoubleOrNull() ?: 0.0
    Item(listOf(0.8, 1.0, 1.2).joinToString("\n") { "${t("Presyo", "Price")} ${(it * 100).toInt()}%: ₱${"%,.0f".format(y * p * it - k)}" })
}

@Composable fun FarmForm(vm: MainViewModel, t: (String, String) -> String) = Stack {
    val prefs = LocalContext.current.getSharedPreferences("cfg", 0)
    val saved by vm.dao.farm().collectAsState(null)
    var f by remember(saved) { mutableStateOf(saved ?: Farm()) }
    var coords by remember { mutableStateOf(prefs.getString("coords", "") ?: "") }
    var key by remember { mutableStateOf(prefs.getString("key", "") ?: "") }
    Field(f.municipality, "Municipality") { f = f.copy(municipality = it) }
    Field(f.elevationM, "Elevation (m)") { f = f.copy(elevationM = it) }
    Field(f.soil, "Soil type") { f = f.copy(soil = it) }
    Field(f.water, "Water / irrigation") { f = f.copy(water = it) }
    Field(coords, "Parcel coordinates") { coords = it }
    Field(key, "Claude API key") { key = it }
    Big(t("I-save", "Save")) {
        prefs.edit().putString("key", key.trim()).putString("coords", coords).apply()
        val farm = f; val c = coords; vm.io { vm.dao.save(farm); vm.dao.save(Parcel(id = 1, coords = c)) } }
}

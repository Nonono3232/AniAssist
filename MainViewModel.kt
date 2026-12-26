package ph.aniassist.ui
import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.*
import kotlinx.coroutines.*
import ph.aniassist.ai.*
import ph.aniassist.data.*
import ph.aniassist.domain.buildSchedule
import ph.aniassist.scheduler.*
import java.time.LocalDate

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val dao = AppDb.get(app).dao()
    var tagalog by mutableStateOf(true)
    var advice by mutableStateOf("")
    fun io(f: suspend () -> Unit) { viewModelScope.launch(Dispatchers.IO) { f() } }
    fun diagnose(path: String, note: String) = io { dao.save(Diagnosis(path = path, note = note)); sync(getApplication()) }
    fun plan(date: String, ha: String) = io {
        val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: return@io
        val a = ha.toDoubleOrNull()?.takeIf { it > 0 } ?: return@io
        dao.save(Parcel(id = 1, areaHa = a))
        buildSchedule(getApplication(), d, a).forEach { dao.save(it); remind(getApplication(), it) }
    }
    fun advise(context: String) = io {
        advice = "..."
        advice = runCatching { pretty(ask(getApplication(), Prompts.ADVISOR, context)) }.getOrElse { "Offline / error: ${it.message}" }
    }
}

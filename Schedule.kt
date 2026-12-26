package ph.aniassist.domain
import android.content.Context
import org.json.JSONObject
import ph.aniassist.data.FertSchedule
import java.time.LocalDate

fun buildSchedule(c: Context, transplant: LocalDate, ha: Double): List<FertSchedule> {
    val a = JSONObject(c.assets.open("rules.json").bufferedReader().readText()).getJSONArray("rice_transplanted")
    return (0 until a.length()).map {
        val r = a.getJSONObject(it); val d = r.getInt("day")
        FertSchedule(epochDay = transplant.plusDays(d.toLong()).toEpochDay(), dat = d, product = r.getString("product"),
            kg = r.getDouble("kgHa") * ha, method = r.getString("method"))
    }
}

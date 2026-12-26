package ph.aniassist.ai
import android.content.Context
import android.graphics.*
import android.util.Base64
import org.json.*
import java.io.*
import java.net.*

object Prompts {
    const val DIAGNOSE = """You are a cautious Philippine agronomist. Return ONLY JSON:
{"diagnosis":"","confidence":0.0,"differentials":[{"name":"","why":""}],"severity":"low|moderate|high|unknown",
"immediate_actions":[],"cultural_ipm_first":[],"inputs":[{"active_or_grade":"","market_tag":"Verified Local|Common Generic|Ask Agri-Supply"}],
"safety":{"fpa":"","phi":"","rei":"","ppe":""},"need_more_info":[]}
Say unknown if unsure. Use "Verified Local" only for items in the in-stock list. Never invent doses, PHI or REI: tell the user to follow the FPA-registered label."""
    const val ADVISOR = """You are a Philippine crop advisor. Return ONLY JSON:
{"crops":[{"rank":1,"name":"","cycle_days":"","season_fit":"","risks":[],"input_cost_note":"","revenue_sensitivity":""}],"disclaimer":""}
You have no live weather or prices. Use only the farmer's market notes for price signals and call them non-guaranteed."""
}

fun compress(path: String): String {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, o)
    o.inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / 1280)
    o.inJustDecodeBounds = false
    val bmp = BitmapFactory.decodeFile(path, o) ?: throw IllegalArgumentException("Bad image")
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 75, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

// Prototype only: for release, call your own server so no API key lives on the phone.
fun ask(c: Context, system: String, text: String, image: String? = null): String {
    val key = c.getSharedPreferences("cfg", 0).getString("key", "") ?: ""
    require(key.isNotBlank()) { "Add API key in Farm tab" }
    val content = JSONArray()
    if (image != null) content.put(JSONObject().put("type", "image").put("source",
        JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", image)))
    content.put(JSONObject().put("type", "text").put("text", text))
    val body = JSONObject().put("model", "claude-sonnet-5-6").put("max_tokens", 4000).put("system", system)
        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
    val h = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
    h.requestMethod = "POST"; h.doOutput = true; h.connectTimeout = 20000; h.readTimeout = 90000
    h.setRequestProperty("x-api-key", key)
    h.setRequestProperty("anthropic-version", "2023-06-01")
    h.setRequestProperty("content-type", "application/json")
    h.outputStream.use { it.write(body.toString().toByteArray()) }
    if (h.responseCode != 200) {
        if (h.responseCode == 429 || h.responseCode >= 500) throw IOException("Server busy")
        error("API error ${h.responseCode}")
    }
    val blocks = JSONObject(h.inputStream.bufferedReader().readText()).getJSONArray("content")
    return (0 until blocks.length()).joinToString("") { blocks.getJSONObject(it).optString("text") }
}

/** Turns the JSON reply into readable lines. */
fun pretty(raw: String): String = try {
    fun walk(v: Any, pad: String): String {
        fun child(x: Any) = if (x is JSONObject || x is JSONArray) "\n" + walk(x, "$pad  ") else x.toString()
        return when (v) {
        is JSONObject -> v.keys().asSequence().joinToString("\n") { "$pad${it.replace('_', ' ')}: " + child(v.get(it)) }
        is JSONArray -> (0 until v.length()).joinToString("\n") { "$pad• " + child(v.get(it)) }
        else -> v.toString()
    } }
    walk(JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)), "")
} catch (e: Exception) { raw }

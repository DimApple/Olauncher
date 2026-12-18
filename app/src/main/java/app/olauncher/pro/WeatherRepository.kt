package app.olauncher.pro

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * Fetches current weather and geocoding results from Open-Meteo (free, no API key required).
 */
object WeatherRepository {

    private const val CACHE_TTL_MS = 30L * 60L * 1000L
    private const val TIMEOUT_MS = 8_000

    data class GeoResult(
        val name: String,
        val region: String,
        val country: String,
        val lat: Double,
        val lon: Double,
    ) {
        val displayName: String
            get() = listOf(name, region, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
    }

    suspend fun searchCity(query: String): List<GeoResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val body = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=en&format=json")
            ?: return@withContext emptyList()
        val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
        (0 until results.length()).mapNotNull { i ->
            val o = results.optJSONObject(i) ?: return@mapNotNull null
            GeoResult(
                name = o.optString("name", ""),
                region = o.optString("admin1", ""),
                country = o.optString("country", ""),
                lat = o.optDouble("latitude", Double.NaN),
                lon = o.optDouble("longitude", Double.NaN),
            ).takeIf { it.name.isNotBlank() && !it.lat.isNaN() && !it.lon.isNaN() }
        }
    }

    suspend fun fetchCurrentWeather(context: Context, force: Boolean = false): String? = withContext(Dispatchers.IO) {
        val proPrefs = ProPrefs(context)
        if (!proPrefs.weatherEnabled) return@withContext null
        val lat = proPrefs.weatherLat
        val lon = proPrefs.weatherLon
        if (lat.isNaN() || lon.isNaN()) return@withContext null

        val cached = proPrefs.weatherCache
        val age = System.currentTimeMillis() - proPrefs.weatherCacheTime
        if (!force && cached.isNotBlank() && age in 0 until CACHE_TTL_MS) {
            return@withContext cached
        }

        val fahrenheit = proPrefs.weatherFahrenheit
        val unit = if (fahrenheit) "fahrenheit" else "celsius"
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&temperature_unit=$unit"
        val body = try {
            httpGet(url)
        } catch (_: Exception) {
            null
        } ?: return@withContext cached.ifBlank { null }

        return@withContext try {
            val current = JSONObject(body).getJSONObject("current")
            val temp = current.getDouble("temperature_2m")
            val code = current.optInt("weather_code", -1)
            val formatted = formatWeather(temp, code, fahrenheit)
            proPrefs.weatherCache = formatted
            proPrefs.weatherCacheTime = System.currentTimeMillis()
            formatted
        } catch (_: Exception) {
            cached.ifBlank { null }
        }
    }

    fun formatWeather(temp: Double, wmoCode: Int, fahrenheit: Boolean): String {
        val unit = if (fahrenheit) "°F" else "°C"
        val condition = describeWmoCode(wmoCode)
        val rounded = temp.roundToInt()
        return if (condition.isEmpty()) "$rounded$unit" else "$rounded$unit · $condition"
    }

    fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow showers"
        95, 96, 99 -> "Storm"
        else -> ""
    }

    private fun httpGet(urlString: String): String? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

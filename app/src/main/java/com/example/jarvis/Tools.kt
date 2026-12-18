package com.example.jarvis

import android.content.Context
import android.content.Intent
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Herramientas que Claude puede pedir ejecutar en el celular. */
object Tools {

    private val http = OkHttpClient()

    private fun tool(name: String, desc: String, props: JSONObject = JSONObject(), required: List<String> = emptyList()) =
        JSONObject()
            .put("name", name)
            .put("description", desc)
            .put(
                "input_schema",
                JSONObject().put("type", "object").put("properties", props).put("required", JSONArray(required))
            )

    private fun str(desc: String) = JSONObject().put("type", "string").put("description", desc)

    fun defs(): JSONArray = JSONArray()
        .put(tool("get_time", "Devuelve la fecha y hora actual del usuario."))
        .put(
            tool(
                "get_weather",
                "Clima actual y pronóstico de hoy para una ciudad.",
                JSONObject().put("city", str("Nombre de la ciudad")),
                listOf("city")
            )
        )
        .put(
            tool(
                "open_app",
                "Abre una aplicación instalada en el celular por su nombre (por ejemplo Spotify, WhatsApp, Cámara).",
                JSONObject().put("name", str("Nombre de la app")),
                listOf("name")
            )
        )
        .put(tool("read_notifications", "Lee las notificaciones y mensajes recientes que el usuario aún no ha visto."))

    fun run(ctx: Context, name: String, input: JSONObject): String = try {
        when (name) {
            "get_time" -> time()
            "get_weather" -> weather(input.getString("city"))
            "open_app" -> openApp(ctx, input.getString("name"))
            "read_notifications" -> notifications()
            else -> "Herramienta desconocida"
        }
    } catch (e: Exception) {
        "Error: ${e.message}"
    }

    private fun time(): String {
        val f = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy, HH:mm", Locale("es", "MX"))
        return ZonedDateTime.now().format(f)
    }

    private fun get(url: String): String =
        http.newCall(Request.Builder().url(url).build()).execute().use { it.body?.string().orEmpty() }

    private fun weather(city: String): String {
        val q = URLEncoder.encode(city, "UTF-8")
        val geo = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=es&name=$q"))
        val r = geo.optJSONArray("results") ?: return "No encontré la ciudad $city"
        val p = r.getJSONObject(0)
        val f = get(
            "https://api.open-meteo.com/v1/forecast?latitude=${p.getDouble("latitude")}" +
                "&longitude=${p.getDouble("longitude")}" +
                "&current=temperature_2m,apparent_temperature,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timezone=auto&forecast_days=1"
        )
        return "Ciudad: ${p.getString("name")}. Datos (weather_code es código WMO, temperaturas en °C): $f"
    }

    private fun openApp(ctx: Context, name: String): String {
        val pm = ctx.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
        val q = name.lowercase().trim()
        val match = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == q }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(q) }
            ?: return "No encontré una app llamada $name"
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "No pude abrir esa app"
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        return "Abierta: ${match.loadLabel(pm)}"
    }

    private fun notifications(): String {
        if (!JarvisNotificationListener.connected) {
            return "Falta el permiso de acceso a notificaciones. Pídele al usuario que lo active en la app."
        }
        val list = synchronized(JarvisNotificationListener.buffer) {
            JarvisNotificationListener.buffer.take(10).map { it.text }
        }
        return if (list.isEmpty()) "No hay notificaciones pendientes." else list.joinToString("\n")
    }
}

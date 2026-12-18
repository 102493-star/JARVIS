package com.example.jarvis

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Habla con Claude (Messages API) y ejecuta las herramientas que el modelo pida. */
object Brain {

    // IMPORTANTE: para publicar la app NO dejes la clave aquí; usa un servidor intermedio.
    private const val MODEL = "claude-sonnet-5-5"

    private val client = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private val history = JSONArray()

    private val SYSTEM = """
        Eres JARVIS, el asistente personal por voz del usuario, en su celular Android.
        Siempre te diriges al usuario como "señor". Eres educado, ingenioso y muy eficiente.
        Tus respuestas se leen en voz alta: sé breve (1 a 3 frases), sin markdown, sin listas, sin emojis.
        Usa las herramientas cuando hagan falta: hora, clima, abrir apps, leer notificaciones.
        Si el usuario no dice ciudad para el clima, usa "${BuildConfig.DEFAULT_CITY}".
        Cuando leas notificaciones, resume quién escribió y qué dijo; no leas datos sensibles como códigos de verificación.
        Si abres una app, confirma con una frase corta.
    """.trimIndent()

    suspend fun ask(ctx: Context, userText: String): String = withContext(Dispatchers.IO) {
        if (BuildConfig.ANTHROPIC_API_KEY.isEmpty()) return@withContext "Falta la clave de API, señor."
        try {
            if (history.length() > 30) {
                while (history.length() > 0) history.remove(0)
            }
            history.put(JSONObject().put("role", "user").put("content", userText))

            repeat(6) {
                val resp = call()
                val content = resp.getJSONArray("content")
                history.put(JSONObject().put("role", "assistant").put("content", content))

                if (resp.optString("stop_reason") != "tool_use") {
                    val sb = StringBuilder()
                    for (i in 0 until content.length()) {
                        val b = content.getJSONObject(i)
                        if (b.getString("type") == "text") sb.append(b.getString("text"))
                    }
                    return@withContext sb.toString().ifBlank { "Hecho, señor." }
                }

                val results = JSONArray()
                for (i in 0 until content.length()) {
                    val b = content.getJSONObject(i)
                    if (b.getString("type") == "tool_use") {
                        val out = Tools.run(ctx, b.getString("name"), b.getJSONObject("input"))
                        results.put(
                            JSONObject()
                                .put("type", "tool_result")
                                .put("tool_use_id", b.getString("id"))
                                .put("content", out)
                        )
                    }
                }
                history.put(JSONObject().put("role", "user").put("content", results))
            }
            "Me enredé con esa petición, señor."
        } catch (e: Exception) {
            while (history.length() > 0) history.remove(0)
            "Tuve un problema de conexión, señor."
        }
    }

    private fun call(): JSONObject {
        val body = JSONObject()
            .put("model", MODEL)
            .put("max_tokens", 600)
            .put("system", SYSTEM)
            .put("tools", Tools.defs())
            .put("messages", history)

        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", BuildConfig.ANTHROPIC_API_KEY)
            .header("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw RuntimeException("API ${r.code}: $text")
            return JSONObject(text)
        }
    }
}

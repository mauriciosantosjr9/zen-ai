package br.com.zentrix.zen

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Message(val fromUser: Boolean, val text: String)

/** Historico e configuracoes, guardados somente na area privada do app. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("zen", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString("url", "").orEmpty()
        set(value) = prefs.edit().putString("url", value.trim().trimEnd('/')).apply()

    var accessToken: String
        get() = prefs.getString("token", "").orEmpty()
        set(value) = prefs.edit().putString("token", value.trim()).apply()

    var speak: Boolean
        get() = prefs.getBoolean("speak", true)
        set(value) = prefs.edit().putBoolean("speak", value).apply()

    var handsFree: Boolean
        get() = prefs.getBoolean("handsFree", false)
        set(value) = prefs.edit().putBoolean("handsFree", value).apply()

    fun load(): List<Message> = runCatching {
        val array = JSONArray(prefs.getString("history", "[]"))
        List(array.length()) {
            val item = array.getJSONObject(it)
            Message(item.getBoolean("u"), item.getString("t"))
        }
    }.getOrDefault(emptyList())

    fun save(messages: List<Message>) {
        val array = JSONArray()
        messages.takeLast(100).forEach {
            array.put(JSONObject().put("u", it.fromUser).put("t", it.text))
        }
        prefs.edit().putString("history", array.toString()).apply()
    }
}

/** Fala apenas com o backend da ZENTRIX. A chave da IA nunca fica no aparelho. */
object Api {
    suspend fun chat(url: String, token: String, history: List<Message>): String =
        withContext(Dispatchers.IO) {
            if (!url.startsWith("https://")) throw IOException("O endereço precisa começar com https://")
            val messages = JSONArray()
            history.takeLast(20).forEach {
                messages.put(
                    JSONObject()
                        .put("role", if (it.fromUser) "user" else "assistant")
                        .put("content", it.text.take(4000))
                )
            }
            val connection = URL("$url/api/chat").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.outputStream.use {
                    it.write(JSONObject().put("messages", messages).toString().toByteArray())
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (code !in 200..299) {
                    throw IOException(json?.optString("error")?.ifBlank { null } ?: "Erro do servidor ($code)")
                }
                json?.optString("reply")?.ifBlank { null } ?: throw IOException("Resposta vazia do servidor")
            } finally {
                connection.disconnect()
            }
        }
}

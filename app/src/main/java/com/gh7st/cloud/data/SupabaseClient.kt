package com.gh7st.cloud.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SupabaseConfig(
    val projectUrl: String,
    val publicKey: String,
    val bucket: String
)

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val expiresAt: Long
)

data class CloudObject(
    val name: String,
    val sizeBytes: Long,
    val updatedAt: String
)

/**
 * Small Supabase Auth + Storage REST client.
 * Only publishable/anon public keys are supported. Never embed a service_role key in a mobile app.
 */
class SupabaseClient(private val config: SupabaseConfig) {
    private val base = config.projectUrl.trim().trimEnd('/')

    init {
        require(base.startsWith("https://")) { "Укажи корректный HTTPS Project URL Supabase." }
        require(config.publicKey.isNotBlank()) { "Не указан public/anon key Supabase." }
        val lowered = config.publicKey.lowercase()
        require(!lowered.startsWith("sb_secret_") && !lowered.contains("service_role")) {
            "Секретный service_role key нельзя использовать в Android-приложении. Нужен publishable/anon key."
        }
        val jwtParts = config.publicKey.split(".")
        if (jwtParts.size == 3) {
            try {
                val payload = String(
                    Base64.decode(jwtParts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
                    Charsets.UTF_8
                )
                require(JSONObject(payload).optString("role") != "service_role") {
                    "service_role key запрещён в Android-приложении. Используй anon/publishable key."
                }
            } catch (e: IllegalArgumentException) {
                throw e
            } catch (_: Exception) {
                // Non-JWT publishable keys are validated by the Supabase endpoint itself.
            }
        }
        require(config.bucket.isNotBlank() && !config.bucket.contains("/")) { "Проверь название Storage bucket." }
    }

    private fun encoded(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun request(
        method: String,
        path: String,
        body: ByteArray? = null,
        contentType: String? = null,
        accessToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): ByteArray {
        val connection = (URL(base + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 60000
            setRequestProperty("apikey", config.publicKey)
            setRequestProperty("Accept", "application/json")
            setRequestProperty(
                "Authorization",
                "Bearer " + (if (accessToken.isNullOrBlank()) config.publicKey else accessToken)
            )
            if (contentType != null) setRequestProperty("Content-Type", contentType)
            extraHeaders.forEach { entry -> setRequestProperty(entry.key, entry.value) }
            if (body != null) {
                doOutput = true
                setFixedLengthStreamingMode(body.size)
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            if (status !in 200..299) {
                val details = String(bytes, Charsets.UTF_8).take(500)
                throw IOException("Supabase HTTP " + status + if (details.isBlank()) "" else ": " + details)
            }
            return bytes
        } finally {
            connection.disconnect()
        }
    }

    private fun jsonRequest(method: String, path: String, json: JSONObject, token: String? = null): JSONObject {
        val bytes = request(method, path, json.toString().toByteArray(Charsets.UTF_8), "application/json", token)
        return if (bytes.isEmpty()) JSONObject() else JSONObject(String(bytes, Charsets.UTF_8))
    }

    fun testConnection(): String {
        val result = request("GET", "/auth/v1/settings")
        val json = JSONObject(String(result, Charsets.UTF_8))
        return if (json.has("external")) "Соединение с Supabase установлено" else "Supabase доступен"
    }

    private fun parseSession(json: JSONObject): SupabaseSession {
        val user = json.optJSONObject("user") ?: JSONObject()
        val userId = user.optString("id")
        if (userId.isBlank() || userId == "null") {
            throw IOException("Supabase не вернул ID пользователя. Возможно, нужно подтвердить email.")
        }
        val expiresAt = if (json.has("expires_at")) {
            json.optLong("expires_at") * 1000L
        } else {
            System.currentTimeMillis() + json.optLong("expires_in", 3600L) * 1000L
        }
        return SupabaseSession(
            accessToken = json.optString("access_token"),
            refreshToken = json.optString("refresh_token"),
            userId = userId,
            email = user.optString("email"),
            expiresAt = expiresAt
        )
    }

    fun signIn(email: String, password: String): SupabaseSession {
        val body = JSONObject().put("email", email.trim()).put("password", password)
        return parseSession(jsonRequest("POST", "/auth/v1/token?grant_type=password", body))
    }

    fun signUp(email: String, password: String): SupabaseSession? {
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val json = jsonRequest("POST", "/auth/v1/signup", body)
        return if (json.has("access_token")) parseSession(json) else null
    }

    fun refresh(session: SupabaseSession): SupabaseSession {
        val body = JSONObject().put("refresh_token", session.refreshToken)
        return parseSession(jsonRequest("POST", "/auth/v1/token?grant_type=refresh_token", body))
    }

    fun signOut(session: SupabaseSession) {
        request("POST", "/auth/v1/logout", ByteArray(0), "application/json", session.accessToken)
    }

    private fun validSession(session: SupabaseSession): SupabaseSession {
        return if (session.expiresAt > System.currentTimeMillis() + 45000L) session else refresh(session)
    }

    fun listFiles(sessionInput: SupabaseSession): Pair<SupabaseSession, List<CloudObject>> {
        val session = validSession(sessionInput)
        val body = JSONObject()
            .put("prefix", session.userId + "/")
            .put("limit", 100)
            .put("offset", 0)
            .put("sortBy", JSONObject().put("column", "name").put("order", "asc"))
        val bytes = request(
            "POST",
            "/storage/v1/object/list/" + encoded(config.bucket),
            body.toString().toByteArray(Charsets.UTF_8),
            "application/json",
            session.accessToken
        )
        val array = JSONArray(String(bytes, Charsets.UTF_8))
        val result = ArrayList<CloudObject>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val metadata = item.optJSONObject("metadata") ?: JSONObject()
            result += CloudObject(
                name = item.optString("name"),
                sizeBytes = metadata.optLong("size", 0L),
                updatedAt = item.optString("updated_at")
            )
        }
        return session to result
    }

    fun upload(file: File, sessionInput: SupabaseSession): SupabaseSession {
        if (!file.isFile || !file.canRead()) throw IOException("Файл недоступен для чтения")
        val session = validSession(sessionInput)
        val safeName = file.name.replace("/", "_").replace("\\", "_")
        val objectPath = session.userId + "/" + safeName
        val contentType = java.net.URLConnection.guessContentTypeFromName(file.name) ?: "application/octet-stream"
        val path = "/storage/v1/object/" + encoded(config.bucket) + "/" +
            objectPath.split("/").joinToString("/") { part -> encoded(part) }
        val connection = (URL(base + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 120000
            doOutput = true
            setFixedLengthStreamingMode(file.length())
            setRequestProperty("apikey", config.publicKey)
            setRequestProperty("Authorization", "Bearer " + session.accessToken)
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("x-upsert", "true")
        }
        try {
            FileInputStream(file).use { input ->
                connection.outputStream.use { output -> input.copyTo(output, 64 * 1024) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty()
            if (status !in 200..299) throw IOException("Загрузка не прошла (HTTP " + status + "): " + response.take(400))
        } finally {
            connection.disconnect()
        }
        return session
    }

    fun download(objectName: String, destination: File, sessionInput: SupabaseSession): SupabaseSession {
        val session = validSession(sessionInput)
        val objectPath = (session.userId + "/" + objectName).split("/").joinToString("/") { part -> encoded(part) }
        val url = URL(base + "/storage/v1/object/" + encoded(config.bucket) + "/" + objectPath)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 120000
            setRequestProperty("apikey", config.publicKey)
            setRequestProperty("Authorization", "Bearer " + session.accessToken)
        }
        destination.parentFile?.mkdirs()
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val details = connection.errorStream?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty()
                throw IOException("Скачивание не прошло (HTTP " + status + "): " + details.take(400))
            }
            connection.inputStream.use { input ->
                destination.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            }
        } finally {
            connection.disconnect()
        }
        return session
    }
}

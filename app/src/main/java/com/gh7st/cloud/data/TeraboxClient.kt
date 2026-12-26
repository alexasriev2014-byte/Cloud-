package com.gh7st.cloud.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class TeraboxSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val apiDomain: String,
    val uploadDomain: String,
    val expiresAt: Long
)

data class TeraboxFile(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val fsId: String,
    val modifiedAt: Long,
    val category: Int
)

/**
 * Exchanges a one-time TeraBox OAuth code through a Supabase Edge Function.
 * TeraBox client_secret/private_secret never leave the server.
 */
object TeraboxAuthProxy {
    private fun request(
        payload: JSONObject,
        config: SupabaseConfig,
        supabaseSession: SupabaseSession
    ): TeraboxSession {
        require(config.projectUrl.startsWith("https://")) { "Сначала настрой HTTPS Project URL Supabase." }
        require(config.publicKey.isNotBlank()) { "Сначала укажи публичный ключ Supabase." }
        val endpoint = URL(config.projectUrl.trimEnd('/') + "/functions/v1/terabox-auth")
        val connection = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 45000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("apikey", config.publicKey)
            setRequestProperty("Authorization", "Bearer " + supabaseSession.accessToken)
        }
        try {
            val body = payload.toString().toByteArray(Charsets.UTF_8)
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty()
            val root = try { JSONObject(raw) } catch (_: Exception) {
                throw IOException("Некорректный ответ TeraBox OAuth-сервера (HTTP " + status + ").")
            }
            if (status !in 200..299) {
                val message = root.optString("error").ifBlank { raw }
                throw IOException("TeraBox OAuth-сервер (HTTP " + status + "): " + message.take(240))
            }
            val data = root.optJSONObject("data") ?: root
            val access = data.optString("access_token")
            val refresh = data.optString("refresh_token")
            val apiDomain = data.optString("api_domain")
            val uploadDomain = data.optString("upload_domain", apiDomain)
            if (access.isBlank() || apiDomain.isBlank()) {
                throw IOException(root.optString("error", "TeraBox не вернул токен или API-домен."))
            }
            val expiresIn = data.optLong("expires_in", 172800L).coerceAtLeast(60L)
            return TeraboxSession(
                accessToken = access,
                refreshToken = refresh,
                userId = data.optString("user_id"),
                apiDomain = apiDomain,
                uploadDomain = uploadDomain.ifBlank { apiDomain },
                expiresAt = System.currentTimeMillis() + expiresIn * 1000L
            )
        } finally {
            connection.disconnect()
        }
    }

    fun exchangeCode(
        code: String,
        clientId: String,
        config: SupabaseConfig,
        supabaseSession: SupabaseSession
    ): TeraboxSession {
        require(code.isNotBlank()) { "TeraBox не вернул код авторизации." }
        require(clientId.isNotBlank()) { "Укажи TeraBox Client ID в настройках." }
        return request(
            JSONObject()
                .put("action", "exchange_code")
                .put("code", code)
                .put("client_id", clientId),
            config,
            supabaseSession
        )
    }

    fun refreshSession(
        clientId: String,
        current: TeraboxSession,
        config: SupabaseConfig,
        supabaseSession: SupabaseSession
    ): TeraboxSession {
        require(clientId.isNotBlank()) { "Укажи TeraBox Client ID в настройках." }
        require(current.refreshToken.isNotBlank()) { "В этой сессии нет refresh token. Подключи TeraBox заново." }
        return request(
            JSONObject()
                .put("action", "refresh")
                .put("client_id", clientId)
                .put("refresh_token", current.refreshToken),
            config,
            supabaseSession
        )
    }
}

/** Official TeraBox Open Platform client. Uses the account-specific API domains from tokeninfo. */
class TeraboxClient {
    private data class Chunk(val offset: Long, val length: Long, val md5: String)

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun safeAppDirectory(directory: String): String {
        val path = directory.trim().replace("\\", "/").trimEnd('/')
        if (!path.startsWith("/From: Other Device/") ||
            path.split('/').any { it == "." || it == ".." }
        ) {
            throw IOException("Путь должен находиться внутри папки приложения TeraBox: /From: Other Device/App Name - Assigned App ID/")
        }
        return path
    }

    private fun base(domain: String): String {
        val value = domain.trim().trimEnd('/')
        require(value.isNotBlank()) { "TeraBox API-домен не получен. Переподключи аккаунт." }
        return when {
            value.startsWith("https://") -> value
            value.startsWith("http://") -> "https://" + value.removePrefix("http://")
            else -> "https://" + value
        }
    }

    private fun readJson(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val raw = stream?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty()
        if (status !in 200..299) {
            throw IOException("TeraBox HTTP " + status + ": " + raw.take(300))
        }
        val json = JSONObject(raw)
        val errno = json.optInt("errno", 0)
        if (errno != 0) {
            val message = json.optString("show_msg").ifBlank { json.optString("errmsg") }
            throw IOException("TeraBox error " + errno + if (message.isBlank()) "" else ": " + message)
        }
        return json
    }

    private fun formBody(values: Map<String, String>): ByteArray =
        values.entries.joinToString("&") { encode(it.key) + "=" + encode(it.value) }
            .toByteArray(Charsets.UTF_8)

    private fun postForm(url: String, values: Map<String, String>): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = formBody(values)
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
            return readJson(connection)
        } finally {
            connection.disconnect()
        }
    }

    fun listFiles(session: TeraboxSession, directory: String, page: Int = 1): List<TeraboxFile> {
        if (session.expiresAt <= System.currentTimeMillis()) {
            throw IOException("Срок сессии TeraBox истёк. Подключи аккаунт заново.")
        }
        val dir = safeAppDirectory(directory)
        val url = base(session.apiDomain) + "/openapi/api/list?access_tokens=" + encode(session.accessToken) +
            "&dir=" + encode(dir) + "&num=100&page=" + page.coerceAtLeast(1) + "&order=name&desc=0"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 45000
            setRequestProperty("Accept", "application/json")
        }
        val json = try { readJson(connection) } finally { connection.disconnect() }
        val rows = json.optJSONArray("info") ?: json.optJSONArray("list") ?: JSONArray()
        val result = ArrayList<TeraboxFile>(rows.length())
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: continue
            val name = item.optString("server_filename").ifBlank { item.optString("filename") }
            val path = item.optString("path")
            if (name.isBlank() || path.isBlank()) continue
            result += TeraboxFile(
                name = name,
                path = path,
                sizeBytes = item.optLong("size", 0L),
                isDirectory = item.optInt("isdir", 0) == 1,
                fsId = item.optString("fs_id"),
                modifiedAt = item.optLong("server_mtime", item.optLong("mtime", 0L)) * 1000L,
                category = item.optInt("category", 0)
            )
        }
        return result
    }

    fun download(file: TeraboxFile, destination: File, session: TeraboxSession) {
        if (session.expiresAt <= System.currentTimeMillis()) {
            throw IOException("Срок сессии TeraBox истёк. Подключи аккаунт заново.")
        }
        val safeFilePath = file.path.trim().replace("\\", "/")
        if (!safeFilePath.startsWith("/From: Other Device/") || safeFilePath.split('/').any { it == "." || it == ".." }) {
            throw IOException("Файл находится вне папки приложения TeraBox.")
        }
        val targets = JSONArray().put(safeFilePath).toString()
        val metaUrl = base(session.apiDomain) + "/openapi/api/filemetas?access_tokens=" +
            encode(session.accessToken) + "&target=" + encode(targets) + "&dlink=1"
        val metaConnection = (URL(metaUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 45000
            setRequestProperty("Accept", "application/json")
        }
        val meta = try { readJson(metaConnection) } finally { metaConnection.disconnect() }
        val entry = meta.optJSONArray("info")?.optJSONObject(0)
            ?: throw IOException("TeraBox не вернул сведения о файле.")
        val link = entry.optString("dlink")
        if (!link.startsWith("https://")) throw IOException("TeraBox вернул некорректную ссылку скачивания.")
        val connection = (URL(link).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 120000
            instanceFollowRedirects = true
        }
        val parent = destination.parentFile ?: File(".")
        parent.mkdirs()
        val temporary = File.createTempFile("gh7st_terabox_", ".part", parent)
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val details = connection.errorStream?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty()
                throw IOException("Скачивание TeraBox не удалось (HTTP " + status + "): " + details.take(240))
            }
            connection.inputStream.use { input ->
                temporary.outputStream().use { output -> input.copyTo(output, 128 * 1024) }
            }
            if (destination.exists() && !destination.delete()) {
                throw IOException("Не удалось заменить существующий файл: " + destination.name)
            }
            if (!temporary.renameTo(destination)) {
                throw IOException("Скачивание завершилось, но не удалось сохранить файл в выбранную папку.")
            }
        } catch (e: Exception) {
            temporary.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    fun upload(file: File, directory: String, session: TeraboxSession): TeraboxFile {
        if (!file.isFile || !file.canRead()) throw IOException("Выбранный файл недоступен.")
        if (file.length() <= 0L) throw IOException("Пустой файл нельзя загрузить.")
        if (session.expiresAt <= System.currentTimeMillis()) {
            throw IOException("Срок сессии TeraBox истёк. Подключи аккаунт заново.")
        }
        val safeName = file.name.replace("/", "_").replace("\\", "_").trim()
        if (safeName.isBlank() || safeName == "." || safeName == "..") throw IOException("Некорректное имя файла.")
        val parent = safeAppDirectory(directory)
        val remotePath = (if (parent == "/") "" else parent) + "/" + safeName
        val chunks = makeChunks(file)
        val blockList = JSONArray()
        chunks.forEach { blockList.put(it.md5) }

        var finalPath = remotePath
        var uploadId = ""
        for (attempt in 0..30) {
            val precreate = postForm(
                base(session.apiDomain) + "/openapi/api/precreate?access_tokens=" + encode(session.accessToken),
                mapOf("autoinit" to "1", "block_list" to blockList.toString(), "path" to finalPath)
            )
            uploadId = precreate.optString("uploadid")
            if (uploadId.isNotBlank()) break
            if (precreate.optInt("return_type", 0) != 2 || attempt == 30) {
                throw IOException("TeraBox не подготовил загрузку файла: " + precreate.optString("show_msg"))
            }
            val dot = safeName.lastIndexOf('.')
            val stem = if (dot > 0) safeName.substring(0, dot) else safeName
            val suffix = " (" + (attempt + 2) + ")"
            val renamed = if (dot > 0) stem + suffix + safeName.substring(dot) else safeName + suffix
            finalPath = (if (parent == "/") "" else parent) + "/" + renamed
        }
        if (uploadId.isBlank()) throw IOException("Не удалось выбрать свободное имя файла в TeraBox.")

        chunks.forEachIndexed { index, chunk ->
            uploadChunk(file, chunk, index, finalPath, uploadId, session)
        }

        val created = postForm(
            base(session.apiDomain) + "/openapi/api/create?access_tokens=" + encode(session.accessToken),
            mapOf(
                "path" to finalPath,
                "size" to file.length().toString(),
                "uploadid" to uploadId,
                "block_list" to blockList.toString(),
                "rtype" to "1"
            )
        )
        if (created.optString("path").isNotBlank() && created.optString("path") != finalPath) {
            throw IOException("TeraBox изменил путь файла при сохранении.")
        }
        return TeraboxFile(
            name = safeName,
            path = finalPath,
            sizeBytes = file.length(),
            isDirectory = false,
            fsId = created.optString("fs_id"),
            modifiedAt = System.currentTimeMillis(),
            category = created.optInt("category", 0)
        )
    }

    /** Search only within the assigned GH7ST CLOUD folder namespace. */
    fun searchFiles(query: String, session: TeraboxSession, rootDirectory: String): List<TeraboxFile> {
        val term = query.trim()
        if (term.isBlank()) return emptyList()
        if (session.expiresAt <= System.currentTimeMillis()) {
            throw IOException("Срок сессии TeraBox истёк. Подключи аккаунт заново.")
        }
        val root = rootDirectory.trim().replace("\\", "/").trimEnd('/') + "/"
        if (!root.startsWith("/From: Other Device/") ||
            root.split('/').any { it == "." || it == ".." }
        ) throw IOException("Проверь назначенную папку GH7ST CLOUD в настройках.")
        val url = base(session.apiDomain) + "/openapi/api/search?access_tokens=" +
            encode(session.accessToken) + "&key=" + encode(term) +
            "&page=1&num=100&desc=1&recursion=1"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 45000
            setRequestProperty("Accept", "application/json")
        }
        val json = try { readJson(connection) } finally { connection.disconnect() }
        val rows = json.optJSONArray("list") ?: json.optJSONArray("info") ?: JSONArray()
        val results = ArrayList<TeraboxFile>(rows.length())
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: continue
            val name = item.optString("server_filename").ifBlank { item.optString("filename") }
            val path = item.optString("path").replace("\\", "/")
            if (name.isBlank() || !path.startsWith(root) ||
                path.split('/').any { it == "." || it == ".." }
            ) continue
            results += TeraboxFile(
                name = name,
                path = path,
                sizeBytes = item.optLong("size", 0L),
                isDirectory = item.optInt("isdir", 0) == 1,
                fsId = item.optString("fs_id"),
                modifiedAt = item.optLong("server_mtime", item.optLong("mtime", 0L)) * 1000L,
                category = item.optInt("category", 0)
            )
        }
        return results
    }

    /** Rename or delete a file inside this app's TeraBox namespace. */
    private fun manageFile(file: TeraboxFile, operation: String, newName: String?, session: TeraboxSession) {
        if (session.expiresAt <= System.currentTimeMillis()) {
            throw IOException("Срок сессии TeraBox истёк. Подключи аккаунт заново.")
        }
        val safePath = file.path.trim().replace("\\", "/")
        if (!safePath.startsWith("/From: Other Device/") ||
            safePath.split('/').any { it == "." || it == ".." }
        ) {
            throw IOException("Файл находится вне пространства GH7ST CLOUD.")
        }
        val item = if (operation == "delete") {
            safePath
        } else {
            val name = newName?.trim().orEmpty()
            if (name.isBlank() || name == "." || name == ".." ||
                name.contains("/") || name.contains("\\")
            ) throw IOException("Укажи корректное имя файла без символов / и \\.")
            JSONObject().put("path", safePath).put("newname", name)
        }
        val fileList = JSONArray().put(item).toString()
        val endpoint = base(session.apiDomain) + "/openapi/api/filemanager?access_tokens=" +
            encode(session.accessToken) + "&opera=" + operation + "&async=0"
        val result = postForm(endpoint, mapOf("filelist" to fileList))
        val info = result.optJSONArray("info")
        if (info != null && info.length() > 0) {
            val first = info.optJSONObject(0)
            if (first != null && first.optInt("errno", 0) != 0) {
                throw IOException("TeraBox не выполнил операцию (код " + first.optInt("errno") + ").")
            }
        }
    }

    fun rename(file: TeraboxFile, newName: String, session: TeraboxSession) {
        manageFile(file, "rename", newName, session)
    }

    fun delete(file: TeraboxFile, session: TeraboxSession) {
        manageFile(file, "delete", null, session)
    }

    private fun makeChunks(file: File): List<Chunk> {
        val chunkSize = 16L * 1024L * 1024L
        val minMultiChunk = 4L * 1024L * 1024L
        val lengths = ArrayList<Long>()
        var remaining = file.length()
        while (remaining > 0L) {
            val length = minOf(chunkSize, remaining)
            lengths += length
            remaining -= length
        }
        if (lengths.size > 1 && lengths.last() <= minMultiChunk) {
            val tail = lengths.removeAt(lengths.lastIndex)
            lengths[lengths.lastIndex] = lengths.last() + tail
        }
        val chunks = ArrayList<Chunk>(lengths.size)
        RandomAccessFile(file, "r").use { input ->
            var offset = 0L
            lengths.forEach { length ->
                val md = MessageDigest.getInstance("MD5")
                input.seek(offset)
                var left = length
                val buffer = ByteArray(128 * 1024)
                while (left > 0L) {
                    val read = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                    if (read < 0) throw IOException("Файл изменился во время подготовки загрузки.")
                    md.update(buffer, 0, read)
                    left -= read
                }
                val hash = md.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
                chunks += Chunk(offset, length, hash)
                offset += length
            }
        }
        return chunks
    }

    private fun uploadChunk(
        file: File,
        chunk: Chunk,
        partIndex: Int,
        remotePath: String,
        uploadId: String,
        session: TeraboxSession
    ) {
        val boundary = "GH7ST" + System.nanoTime().toString(16)
        val url = base(session.uploadDomain) + "/rest/2.0/pcs/superfile2?method=upload&app_id=250528" +
            "&path=" + encode(remotePath) + "&uploadid=" + encode(uploadId) +
            "&partseq=" + partIndex + "&access_tokens=" + encode(session.accessToken)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 120000
            doOutput = true
            setChunkedStreamingMode(128 * 1024)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary)
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use { output ->
                output.write(("--" + boundary + "\r\n").toByteArray(Charsets.UTF_8))
                output.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" +
                    file.name.replace("\"", "_") + "\"\r\n").toByteArray(Charsets.UTF_8))
                output.write("Content-Type: application/octet-stream\r\n\r\n".toByteArray(Charsets.UTF_8))
                RandomAccessFile(file, "r").use { input ->
                    input.seek(chunk.offset)
                    var left = chunk.length
                    val buffer = ByteArray(128 * 1024)
                    while (left > 0L) {
                        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                        if (read < 0) throw IOException("Не удалось прочитать часть файла.")
                        output.write(buffer, 0, read)
                        left -= read
                    }
                }
                output.write(("\r\n--" + boundary + "--\r\n").toByteArray(Charsets.UTF_8))
            }
            readJson(connection)
        } finally {
            connection.disconnect()
        }
    }
}

/** Small helper for durable token serialization. */
fun encodeTeraboxSession(session: TeraboxSession): String =
    JSONObject()
        .put("access", session.accessToken)
        .put("refresh", session.refreshToken)
        .put("user", session.userId)
        .put("api", session.apiDomain)
        .put("upload", session.uploadDomain)
        .put("expires", session.expiresAt)
        .toString()

fun decodeTeraboxSession(raw: String): TeraboxSession? = try {
    val json = JSONObject(raw)
    TeraboxSession(
        accessToken = json.getString("access"),
        refreshToken = json.optString("refresh"),
        userId = json.optString("user"),
        apiDomain = json.getString("api"),
        uploadDomain = json.optString("upload", json.getString("api")),
        expiresAt = json.optLong("expires")
    )
} catch (_: Exception) {
    null
}

package com.gh7st.cloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.gh7st.cloud.data.CloudObject
import com.gh7st.cloud.data.SecureStore
import com.gh7st.cloud.data.SupabaseClient
import com.gh7st.cloud.data.SupabaseConfig
import com.gh7st.cloud.data.SupabaseSession
import com.gh7st.cloud.data.TeraboxClient
import com.gh7st.cloud.data.TeraboxFile
import com.gh7st.cloud.data.TeraboxSession
import com.gh7st.cloud.data.TeraboxAuthProxy
import com.gh7st.cloud.data.encodeTeraboxSession
import com.gh7st.cloud.data.decodeTeraboxSession
import com.gh7st.cloud.ui.Gh7stTheme
import com.gh7st.cloud.ui.GhColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DEFAULT_TERABOX_ROOT = "/From: Other Device/GH7ST CLOUD - APP_ID/"

private enum class AppTab(val label: String) {
    HOME("Обзор"), FILES("Файлы"), CLOUD("Облако"), ACTIVITY("История"), SETTINGS("Настройки")
}

private data class TransferEntry(
    val title: String,
    val detail: String,
    val timestamp: String,
    val success: Boolean
)

private enum class FileSort(val title: String) {
    NAME("По имени"), DATE("По дате"), SIZE("По размеру")
}

class MainActivity : ComponentActivity() {
    private var allFilesAccess by mutableStateOf(false)
    private var teraboxCallbackUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        allFilesAccess = hasStorageAccess()
        teraboxCallbackUri = intent?.data?.takeIf { it.scheme == "gh7stcloud" && it.host == "teraboxOauth" }
        val secureStore = SecureStore(this)
        setContent {
            val prefs = remember { getSharedPreferences("gh7st_cloud", Context.MODE_PRIVATE) }
            var darkTheme by remember { mutableStateOf(prefs.getBoolean("dark_theme", true)) }
            Gh7stTheme(dark = darkTheme) {
                Gh7stCloudApp(
                    prefs = prefs,
                    secureStore = secureStore,
                    allFilesAccess = allFilesAccess,
                    onRequestStorageAccess = { requestStorageAccess() },
                    onThemeChanged = {
                        darkTheme = it
                        prefs.edit().putBoolean("dark_theme", it).apply()
                    },
                    teraboxCallbackUri = teraboxCallbackUri,
                    onTeraboxCallbackHandled = { teraboxCallbackUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        teraboxCallbackUri = intent.data?.takeIf { it.scheme == "gh7stcloud" && it.host == "teraboxOauth" }
    }

    override fun onResume() {
        super.onResume()
        allFilesAccess = hasStorageAccess()
    }

    private fun hasStorageAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:" + packageName)
                }
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            Toast.makeText(this, "На этой версии Android используйте выбор отдельной папки.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun Gh7stCloudApp(
    prefs: android.content.SharedPreferences,
    secureStore: SecureStore,
    allFilesAccess: Boolean,
    onRequestStorageAccess: () -> Unit,
    onThemeChanged: (Boolean) -> Unit,
    teraboxCallbackUri: Uri?,
    onTeraboxCallbackHandled: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = prefs.getBoolean("dark_theme", true)
    val background = if (dark) GhColors.Night else GhColors.LightBackground
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    val textColor = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted

    var tab by remember { mutableStateOf(AppTab.HOME) }
    var currentDirectory by remember { mutableStateOf(Environment.getExternalStorageDirectory()) }
    var fileRefresh by remember { mutableStateOf(0) }
    var cloudRefresh by remember { mutableStateOf(0) }
    var cloudBusy by remember { mutableStateOf(false) }
    var cloudNotice by remember { mutableStateOf<String?>(null) }
    var cloudError by remember { mutableStateOf(false) }
    var cloudObjects by remember { mutableStateOf<List<CloudObject>>(emptyList()) }
    var session by remember { mutableStateOf(readSession(secureStore)) }
    var config by remember {
        mutableStateOf(
            SupabaseConfig(
                prefs.getString("supabase_url", "") ?: "",
                prefs.getString("supabase_key", "") ?: "",
                prefs.getString("supabase_bucket", "gh7st-cloud") ?: "gh7st-cloud"
            )
        )
    }
    var showHidden by remember { mutableStateOf(prefs.getBoolean("show_hidden", false)) }
    var animations by remember { mutableStateOf(prefs.getBoolean("animations", true)) }
    var manualStorage by remember { mutableStateOf(prefs.getBoolean("manual_storage", true)) }
    var syncAll by remember { mutableStateOf(prefs.getBoolean("sync_all", true)) }
    var transferLog by remember { mutableStateOf(readTransferLog(prefs)) }
    var cloudProvider by remember { mutableStateOf("terabox") }
    var teraboxClientId by remember { mutableStateOf(prefs.getString("terabox_client_id", "") ?: "") }
    var teraboxRootDirectory by remember { mutableStateOf(prefs.getString("terabox_root_directory", DEFAULT_TERABOX_ROOT) ?: DEFAULT_TERABOX_ROOT) }
    var teraboxDirectory by remember(teraboxRootDirectory) {
        val normalizedRoot = teraboxRootDirectory.trimEnd('/') + "/"
        val savedDirectory = (prefs.getString("terabox_directory", normalizedRoot) ?: normalizedRoot)
            .trimEnd('/') + "/"
        mutableStateOf(if (savedDirectory.startsWith(normalizedRoot)) savedDirectory else normalizedRoot)
    }
    var teraboxSession by remember { mutableStateOf(secureStore.get("terabox_session")?.let { decodeTeraboxSession(it) }) }
    var teraboxFiles by remember { mutableStateOf<List<TeraboxFile>>(emptyList()) }
    var teraboxBusy by remember { mutableStateOf(false) }
    var teraboxRefresh by remember { mutableStateOf(0) }
    var teraboxNotice by remember { mutableStateOf<String?>(null) }
    var teraboxError by remember { mutableStateOf(false) }

    fun saveSession(value: SupabaseSession?) {
        session = value
        if (value == null) {
            secureStore.remove("supabase_session")
        } else {
            secureStore.put("supabase_session", encodeSession(value))
        }
    }

    fun saveTeraboxSession(value: TeraboxSession?) {
        teraboxSession = value
        if (value == null) secureStore.remove("terabox_session")
        else secureStore.put("terabox_session", encodeTeraboxSession(value))
    }

    fun logTransfer(title: String, detail: String, success: Boolean) {
        val stamp = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())
        val entry = TransferEntry(title, detail, stamp, success)
        transferLog = (listOf(entry) + transferLog).take(60)
        prefs.edit().putString("transfer_log", encodeLog(transferLog)).apply()
    }

    suspend fun ensureFreshTeraboxSession(): TeraboxSession {
        val active = teraboxSession ?: throw IOException("Сначала подключи TeraBox.")
        if (active.expiresAt > System.currentTimeMillis() + 10L * 60L * 1000L) return active
        if (active.refreshToken.isBlank()) throw IOException("Сессия TeraBox истекла. Подключи аккаунт заново.")
        val supabaseActive = session ?: throw IOException("Для продления TeraBox войди в Supabase.")
        val result = withContext(Dispatchers.IO) {
            val client = SupabaseClient(config)
            val validSupabase = if (
                supabaseActive.expiresAt <= System.currentTimeMillis() + 45000L
            ) client.refresh(supabaseActive) else supabaseActive
            validSupabase to TeraboxAuthProxy.refreshSession(
                teraboxClientId, active, config, validSupabase
            )
        }
        saveSession(result.first)
        saveTeraboxSession(result.second)
        logTransfer("Автопродление TeraBox", "Refresh token безопасно обновлён", true)
        return result.second
    }

    fun runCloudRefresh() {
        val active = session ?: return
        if (config.projectUrl.isBlank() || config.publicKey.isBlank() || config.bucket.isBlank()) {
            cloudNotice = "Сначала сохрани настройки Supabase."
            cloudError = true
            return
        }
        scope.launch {
            cloudBusy = true
            cloudNotice = null
            try {
                val result = withContext(Dispatchers.IO) {
                    SupabaseClient(config).listFiles(active)
                }
                saveSession(result.first)
                cloudObjects = result.second
                cloudNotice = "Облако обновлено"
                cloudError = false
            } catch (e: Exception) {
                cloudNotice = e.message ?: "Не удалось обновить список"
                cloudError = true
            } finally {
                cloudBusy = false
            }
        }
    }

    fun uploadLocalFile(file: File) {
        val active = session
        if (active == null) {
            tab = AppTab.CLOUD
            cloudNotice = "Войди в Supabase, чтобы загружать файлы."
            cloudError = true
            return
        }
        if (file.length() > 50L * 1024L * 1024L) {
            cloudNotice = "Файл больше 50 МБ. Пока ограничиваем загрузку, чтобы не перегружать память и соединение."
            cloudError = true
            return
        }
        scope.launch {
            cloudBusy = true
            cloudNotice = "Загружаем " + file.name + "…"
            try {
                val fresh = withContext(Dispatchers.IO) { SupabaseClient(config).upload(file, active) }
                saveSession(fresh)
                logTransfer("Отправка в Supabase", file.name + " • " + formatBytes(file.length()), true)
                cloudNotice = "Файл загружен: " + file.name
                cloudError = false
                cloudRefresh++
            } catch (e: Exception) {
                logTransfer("Ошибка загрузки", file.name, false)
                cloudNotice = e.message ?: "Не удалось загрузить файл"
                cloudError = true
            } finally {
                cloudBusy = false
            }
        }
    }

    fun downloadCloudFile(item: CloudObject) {
        val active = session ?: return
        if (!allFilesAccess) {
            cloudNotice = "Сначала разреши GH7ST CLOUD доступ к памяти телефона."
            cloudError = true
            return
        }
        scope.launch {
            cloudBusy = true
            cloudNotice = "Скачиваем " + item.name + "…"
            try {
                val outputFolder = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "GH7ST CLOUD"
                )
                val relativeName = item.name.replace("\\", "/")
                    .split("/")
                    .filter { it.isNotBlank() && it != "." && it != ".." }
                    .joinToString("/")
                if (relativeName.isBlank()) throw IOException("Некорректное имя облачного файла")
                val safeName = File(relativeName).name
                val output = File(outputFolder, relativeName).canonicalFile
                val refreshed = withContext(Dispatchers.IO) {
                    outputFolder.mkdirs()
                    val rootPath = outputFolder.canonicalPath + File.separator
                    if (!output.path.startsWith(rootPath)) throw IOException("Недопустимый путь загрузки")
                    SupabaseClient(config).download(relativeName, output, active)
                }
                saveSession(refreshed)
                fileRefresh++
                logTransfer("Скачивание из Supabase", safeName + " → Download/GH7ST CLOUD", true)
                cloudNotice = "Сохранено в Download/GH7ST CLOUD"
                cloudError = false
            } catch (e: Exception) {
                logTransfer("Ошибка скачивания", item.name, false)
                cloudNotice = e.message ?: "Не удалось скачать файл"
                cloudError = true
            } finally {
                cloudBusy = false
            }
        }
    }

    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val active = session
        if (uri != null && active != null) {
            scope.launch {
                var cachedFile: File? = null
                cloudBusy = true
                cloudNotice = "Подготавливаем файл…"
                try {
                    cachedFile = withContext(Dispatchers.IO) {
                        val name = queryDisplayName(context, uri) ?: "cloud_upload_" + System.currentTimeMillis()
                        val safeName = File(name).name
                        val target = File(context.cacheDir, "supabase_" + System.currentTimeMillis() + "_" + safeName)
                        try {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                target.outputStream().use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    var total = 0L
                                    while (true) {
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        total += count
                                        if (total > 50L * 1024L * 1024L) {
                                            throw IOException("Файл больше 50 МБ. Выбери файл меньшего размера.")
                                        }
                                        output.write(buffer, 0, count)
                                    }
                                }
                            } ?: throw IOException("Не удалось прочитать выбранный файл")
                            if (target.length() == 0L) throw IOException("Пустой файл нельзя загрузить.")
                            target
                        } catch (e: Exception) {
                            target.delete()
                            throw e
                        }
                    }
                    val fresh = withContext(Dispatchers.IO) { SupabaseClient(config).upload(cachedFile!!, active) }
                    saveSession(fresh)
                    logTransfer("Отправка в Supabase", cachedFile!!.name + " • " + formatBytes(cachedFile!!.length()), true)
                    cloudNotice = "Файл загружен: " + cachedFile!!.name
                    cloudError = false
                    cloudRefresh++
                } catch (e: Exception) {
                    logTransfer("Ошибка загрузки", e.message ?: "Выбранный файл", false)
                    cloudNotice = e.message ?: "Не удалось загрузить файл"
                    cloudError = true
                } finally {
                    cachedFile?.delete()
                    cloudBusy = false
                }
            }
        } else if (uri != null) {
            tab = AppTab.CLOUD
            cloudNotice = "Сначала войди в Supabase."
            cloudError = true
        }
    }

    LaunchedEffect(tab, cloudProvider, session, cloudRefresh, config) {
        if (tab == AppTab.CLOUD && cloudProvider == "supabase" && session != null &&
            config.projectUrl.isNotBlank() && config.publicKey.isNotBlank() && config.bucket.isNotBlank()
        ) {
            val active = session
            if (active != null) {
                cloudBusy = true
                try {
                    val result = withContext(Dispatchers.IO) { SupabaseClient(config).listFiles(active) }
                    saveSession(result.first)
                    cloudObjects = result.second
                    cloudNotice = null
                } catch (e: Exception) {
                    cloudNotice = e.message ?: "Не удалось связаться с облаком"
                    cloudError = true
                } finally {
                    cloudBusy = false
                }
            }
        }
    }

    LaunchedEffect(teraboxCallbackUri) {
        val callback = teraboxCallbackUri
        if (callback != null) {
            try {
                val code = callback.getQueryParameter("code").orEmpty()
                val denied = callback.getQueryParameter("error").orEmpty()
                if (code.isBlank()) {
                    throw IOException(if (denied.isNotBlank()) "Вход в TeraBox отменён." else "TeraBox не вернул код авторизации.")
                }
                val activeSupabase = session ?: throw IOException("Сначала войди в Supabase — он защищает обмен OAuth-кода.")
                if (teraboxClientId.isBlank()) throw IOException("Укажи TeraBox Client ID в настройках.")
                teraboxBusy = true
                teraboxNotice = "Завершаем безопасное подключение TeraBox…"
                val refreshedAndConnected = withContext(Dispatchers.IO) {
                    val supabaseClient = SupabaseClient(config)
                    val validSupabaseSession = if (
                        activeSupabase.expiresAt <= System.currentTimeMillis() + 45000L
                    ) supabaseClient.refresh(activeSupabase) else activeSupabase
                    validSupabaseSession to TeraboxAuthProxy.exchangeCode(
                        code, teraboxClientId, config, validSupabaseSession
                    )
                }
                saveSession(refreshedAndConnected.first)
                val connected = refreshedAndConnected.second
                saveTeraboxSession(connected)
                teraboxNotice = "TeraBox подключён. Загружаем список файлов…"
                teraboxError = false
                teraboxRefresh++
                logTransfer("Подключение TeraBox", "Аккаунт " + connected.userId, true)
            } catch (e: Exception) {
                teraboxNotice = e.message ?: "Не удалось подключить TeraBox."
                teraboxError = true
                logTransfer("Ошибка TeraBox OAuth", teraboxNotice ?: "Ошибка авторизации", false)
            } finally {
                teraboxBusy = false
                onTeraboxCallbackHandled()
            }
        }
    }

    LaunchedEffect(tab, cloudProvider, teraboxRefresh, teraboxDirectory, teraboxSession != null) {
        val active = teraboxSession
        if (tab == AppTab.CLOUD && cloudProvider == "terabox" && active != null) {
            teraboxBusy = true
            teraboxNotice = null
            try {
                val freshSession = ensureFreshTeraboxSession()
                val result = withContext(Dispatchers.IO) {
                    TeraboxClient().listFiles(freshSession, teraboxDirectory)
                }
                teraboxFiles = result
                teraboxError = false
            } catch (e: Exception) {
                teraboxNotice = e.message ?: "Не удалось загрузить список TeraBox."
                teraboxError = true
            } finally {
                teraboxBusy = false
            }
        }
    }

    fun deleteTeraboxFile(item: TeraboxFile) {
        if (teraboxSession == null) return
        scope.launch {
            teraboxBusy = true
            teraboxNotice = "Удаляем " + item.name + "…"
            try {
                val freshSession = ensureFreshTeraboxSession()
                withContext(Dispatchers.IO) {
                    TeraboxClient().delete(item, freshSession)
                }
                logTransfer("Удаление из TeraBox", item.name, true)
                teraboxNotice = "Удалено из TeraBox: " + item.name
                teraboxError = false
                teraboxRefresh++
            } catch (e: Exception) {
                logTransfer("Ошибка удаления TeraBox", item.name, false)
                teraboxNotice = e.message ?: "Не удалось удалить файл."
                teraboxError = true
            } finally {
                teraboxBusy = false
            }
        }
    }

    fun renameTeraboxFile(item: TeraboxFile, newName: String) {
        if (teraboxSession == null) return
        scope.launch {
            teraboxBusy = true
            teraboxNotice = "Переименовываем " + item.name + "…"
            try {
                val freshSession = ensureFreshTeraboxSession()
                withContext(Dispatchers.IO) {
                    TeraboxClient().rename(item, newName, freshSession)
                }
                logTransfer("Переименование в TeraBox", item.name + " → " + newName, true)
                teraboxNotice = "Новое имя: " + newName
                teraboxError = false
                teraboxRefresh++
            } catch (e: Exception) {
                logTransfer("Ошибка переименования TeraBox", item.name, false)
                teraboxNotice = e.message ?: "Не удалось переименовать файл."
                teraboxError = true
            } finally {
                teraboxBusy = false
            }
        }
    }

    fun searchTeraboxFiles(query: String) {
        val term = query.trim()
        if (term.isBlank()) {
            teraboxRefresh++
            return
        }
        if (teraboxSession == null) return
        scope.launch {
            teraboxBusy = true
            teraboxNotice = "Ищем «" + term + "» в GH7ST CLOUD…"
            try {
                val freshSession = ensureFreshTeraboxSession()
                val results = withContext(Dispatchers.IO) {
                    TeraboxClient().searchFiles(term, freshSession, teraboxRootDirectory)
                }
                teraboxFiles = results
                teraboxNotice = "Найдено файлов и папок: " + results.size
                teraboxError = false
            } catch (e: Exception) {
                teraboxNotice = e.message ?: "Поиск TeraBox не выполнен."
                teraboxError = true
            } finally {
                teraboxBusy = false
            }
        }
    }

    fun downloadTeraboxFile(item: TeraboxFile) {
        val active = teraboxSession ?: return
        if (!allFilesAccess) {
            teraboxNotice = "Разреши доступ к общей памяти в настройках Android, чтобы сохранить файл."
            teraboxError = true
            return
        }
        scope.launch {
            teraboxBusy = true
            teraboxNotice = "Скачиваем " + item.name + "…"
            try {
                val freshSession = ensureFreshTeraboxSession()
                withContext(Dispatchers.IO) {
                    val folder = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "GH7ST CLOUD/TeraBox"
                    )
                    folder.mkdirs()
                    val safeName = File(item.name).name
                    if (safeName.isBlank() || safeName == "." || safeName == "..") {
                        throw IOException("Некорректное имя файла.")
                    }
                    val output = File(folder, safeName).canonicalFile
                    val root = folder.canonicalPath + File.separator
                    if (!output.path.startsWith(root)) throw IOException("Некорректный путь сохранения.")
                    TeraboxClient().download(item, output, freshSession)
                }
                logTransfer("Скачивание из TeraBox", item.name + " → Download/GH7ST CLOUD/TeraBox", true)
                teraboxNotice = "Файл сохранён в Download/GH7ST CLOUD/TeraBox"
                teraboxError = false
                fileRefresh++
            } catch (e: Exception) {
                logTransfer("Ошибка скачивания TeraBox", item.name, false)
                teraboxNotice = e.message ?: "Не удалось скачать файл."
                teraboxError = true
            } finally {
                teraboxBusy = false
            }
        }
    }

    val teraboxUploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val active = teraboxSession
        if (uri != null && active != null) {
            scope.launch {
                var cached: File? = null
                teraboxBusy = true
                teraboxNotice = "Готовим файл для TeraBox…"
                try {
                    cached = withContext(Dispatchers.IO) {
                        val name = File(queryDisplayName(context, uri) ?: "gh7st_upload_" + System.currentTimeMillis()).name
                        val target = File(context.cacheDir, "terabox_" + System.currentTimeMillis() + "_" + name)
                        try {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                target.outputStream().use { output ->
                                    val buffer = ByteArray(128 * 1024)
                                    var total = 0L
                                    while (true) {
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        total += count
                                        if (total > 1024L * 1024L * 1024L) {
                                            throw IOException("Пока ограничим один файл 1 ГБ, чтобы не заполнить кэш телефона.")
                                        }
                                        output.write(buffer, 0, count)
                                    }
                                }
                            } ?: throw IOException("Не удалось прочитать выбранный файл.")
                            if (target.length() == 0L) throw IOException("Пустой файл нельзя загрузить.")
                            target
                        } catch (e: Exception) {
                            target.delete()
                            throw e
                        }
                    }
                    val freshSession = ensureFreshTeraboxSession()
                    val uploaded = withContext(Dispatchers.IO) {
                        TeraboxClient().upload(cached!!, teraboxDirectory, freshSession)
                    }
                    logTransfer("Загрузка в TeraBox", uploaded.name + " • " + formatBytes(uploaded.sizeBytes), true)
                    teraboxNotice = "Файл загружен: " + uploaded.name
                    teraboxError = false
                    teraboxRefresh++
                } catch (e: Exception) {
                    logTransfer("Ошибка загрузки TeraBox", e.message ?: "Выбранный файл", false)
                    teraboxNotice = e.message ?: "Не удалось загрузить файл."
                    teraboxError = true
                } finally {
                    cached?.delete()
                    teraboxBusy = false
                }
            }
        }
    }

    BackHandler(enabled = tab == AppTab.FILES && currentDirectory.absolutePath != Environment.getExternalStorageDirectory().absolutePath) {
        currentDirectory.parentFile?.let { currentDirectory = it }
    }

    Scaffold(
        containerColor = background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = panel,
                contentColor = textColor,
                windowInsets = WindowInsets.navigationBars
            ) {
                AppTab.values().forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = {
                            val icon = when (item) {
                                AppTab.HOME -> Icons.Default.Home
                                AppTab.FILES -> Icons.Default.Folder
                                AppTab.CLOUD -> Icons.Default.Cloud
                                AppTab.ACTIVITY -> Icons.Default.History
                                AppTab.SETTINGS -> Icons.Default.Settings
                            }
                            Icon(icon, contentDescription = item.label)
                        },
                        label = { Text(item.label, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            Modifier.fillMaxSize()
                .background(background)
                .padding(innerPadding)
        ) {
            AppHeader(tab = tab, dark = dark)
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val duration = if (animations) 210 else 0
                    (fadeIn(tween(duration)) + slideInHorizontally(
                        animationSpec = tween(duration),
                        initialOffsetX = { it / 22 }
                    )) togetherWith fadeOut(tween(duration))
                },
                label = "main_navigation"
            ) { destination ->
                when (destination) {
                    AppTab.HOME -> HomeScreen(
                        dark = dark,
                        allFilesAccess = allFilesAccess,
                        config = config,
                        session = session,
                        teraboxSession = teraboxSession,
                        onRequestAccess = onRequestStorageAccess,
                        onNavigate = { tab = it },
                        onRefresh = { fileRefresh++ }
                    )
                    AppTab.FILES -> FilesScreen(
                        dark = dark,
                        allFilesAccess = allFilesAccess,
                        currentDirectory = currentDirectory,
                        refresh = fileRefresh,
                        showHidden = showHidden,
                        onRequestAccess = onRequestStorageAccess,
                        onNavigate = { currentDirectory = it },
                        onRefresh = { fileRefresh++ },
                        onUpload = { uploadLocalFile(it) },
                        onLog = { title, detail, ok -> logTransfer(title, detail, ok) }
                    )
                    AppTab.CLOUD -> Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("terabox" to "TeraBox", "supabase" to "Supabase").forEach { (id, label) ->
                                val selected = cloudProvider == id
                                Box(
                                    Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                                        .background(if (selected) Color(0xFF123D5C) else panel)
                                        .clickable { cloudProvider = id }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
                                        color = if (selected) GhColors.Cyan else muted,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                        AnimatedContent(
                            targetState = cloudProvider,
                            modifier = Modifier.weight(1f),
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInHorizontally(tween(180)) { it / 28 }) togetherWith fadeOut(tween(140))
                            },
                            label = "cloud_provider"
                        ) { provider ->
                            if (provider == "terabox") {
                                TeraboxScreen(
                                    dark = dark,
                                    clientId = teraboxClientId,
                                    supabaseSignedIn = session != null,
                                    session = teraboxSession,
                                    rootDirectory = teraboxRootDirectory,
                                    directory = teraboxDirectory,
                                    files = teraboxFiles,
                                    busy = teraboxBusy,
                                    notice = teraboxNotice,
                                    noticeIsError = teraboxError,
                                    onConnect = {
                                        try {
                                            val authUri = Uri.parse("https://www.terabox.com/outside/authorize")
                                                .buildUpon()
                                                .appendQueryParameter("clientId", teraboxClientId)
                                                .appendQueryParameter("isFromApp", "1")
                                                .build()
                                            context.startActivity(Intent(Intent.ACTION_VIEW, authUri))
                                        } catch (e: Exception) {
                                            teraboxNotice = e.message ?: "Не удалось открыть страницу TeraBox."
                                            teraboxError = true
                                        }
                                    },
                                    onSignOut = {
                                        saveTeraboxSession(null)
                                        teraboxFiles = emptyList()
                                        teraboxNotice = "Аккаунт TeraBox отключён на этом устройстве."
                                        teraboxError = false
                                    },
                                    onRefresh = { teraboxRefresh++ },
                                    onUpload = { teraboxUploadPicker.launch(arrayOf("*/*")) },
                                    onDownload = { downloadTeraboxFile(it) },
                                    onSearch = { searchTeraboxFiles(it) },
                                    onDelete = { deleteTeraboxFile(it) },
                                    onRename = { item, name -> renameTeraboxFile(item, name) },
                                    onOpenFolder = { item ->
                                        val root = teraboxRootDirectory.trimEnd('/') + "/"
                                        if (item.path.startsWith(root)) {
                                            teraboxDirectory = item.path.trimEnd('/') + "/"
                                            prefs.edit().putString("terabox_directory", teraboxDirectory).apply()
                                        } else {
                                            teraboxNotice = "Папка находится вне пространства GH7ST CLOUD."
                                            teraboxError = true
                                        }
                                    },
                                    onGoUp = {
                                        val root = teraboxRootDirectory.trimEnd('/')
                                        val current = teraboxDirectory.trimEnd('/')
                                        if (current != root) {
                                            val parent = current.substringBeforeLast('/', root)
                                            teraboxDirectory = if (parent.length < root.length) root + "/" else parent + "/"
                                        }
                                    },
                                    onOpenSupabase = { cloudProvider = "supabase" },
                                    onOpenSettings = { tab = AppTab.SETTINGS }
                                )
                            } else {
                                CloudScreen(
                                    dark = dark,
                        config = config,
                        session = session,
                        items = cloudObjects,
                        busy = cloudBusy,
                        notice = cloudNotice,
                        noticeIsError = cloudError,
                        onSignIn = { email, password, create ->
                            scope.launch {
                                cloudBusy = true
                                cloudNotice = if (create) "Создаём аккаунт…" else "Входим…"
                                try {
                                    val client = SupabaseClient(config)
                                    if (create) {
                                        val newSession = withContext(Dispatchers.IO) { client.signUp(email, password) }
                                        if (newSession != null) {
                                            saveSession(newSession)
                                            cloudNotice = "Аккаунт создан. Добро пожаловать!"
                                        } else {
                                            cloudNotice = "Аккаунт создан. Подтверди email, затем войди."
                                        }
                                    } else {
                                        val newSession = withContext(Dispatchers.IO) { client.signIn(email, password) }
                                        saveSession(newSession)
                                        cloudNotice = "Вход выполнен"
                                    }
                                    cloudError = false
                                    cloudRefresh++
                                } catch (e: Exception) {
                                    cloudNotice = e.message ?: "Ошибка авторизации"
                                    cloudError = true
                                } finally {
                                    cloudBusy = false
                                }
                            }
                        },
                        onSignOut = {
                            val active = session
                            scope.launch {
                                if (active != null) {
                                    try { withContext(Dispatchers.IO) { SupabaseClient(config).signOut(active) } } catch (_: Exception) { }
                                }
                                saveSession(null)
                                cloudObjects = emptyList()
                                cloudNotice = "Ты вышел из аккаунта"
                                cloudError = false
                            }
                        },
                        onRefresh = { cloudRefresh++ },
                        onUpload = { uploadPicker.launch(arrayOf("*/*")) },
                        onDownload = { downloadCloudFile(it) }
                                )
                            }
                        }
                    }
                    AppTab.ACTIVITY -> ActivityScreen(dark = dark, entries = transferLog, onClear = {
                        transferLog = emptyList()
                        prefs.edit().remove("transfer_log").apply()
                    })
                    AppTab.SETTINGS -> SettingsScreen(
                        dark = dark,
                        config = config,
                        teraboxClientId = teraboxClientId,
                        teraboxRootDirectory = teraboxRootDirectory,
                        onTeraBoxSettingsSaved = { id, rootPath ->
                            val rawPath = rootPath.trim().ifBlank { DEFAULT_TERABOX_ROOT }
                            val normalized = (if (rawPath.startsWith("/")) rawPath else "/" + rawPath).trimEnd('/') + "/"
                            teraboxClientId = id.trim()
                            teraboxRootDirectory = normalized
                            teraboxDirectory = normalized
                            prefs.edit()
                                .putString("terabox_client_id", teraboxClientId)
                                .putString("terabox_root_directory", normalized)
                                .putString("terabox_directory", normalized)
                                .apply()
                            teraboxNotice = "Настройки TeraBox сохранены"
                            teraboxError = false
                        },
                        allFilesAccess = allFilesAccess,
                        showHidden = showHidden,
                        animations = animations,
                        manualStorage = manualStorage,
                        syncAll = syncAll,
                        onRequestAccess = onRequestStorageAccess,
                        onThemeChanged = onThemeChanged,
                        onConfigSaved = {
                            config = it
                            prefs.edit()
                                .putString("supabase_url", it.projectUrl)
                                .putString("supabase_key", it.publicKey)
                                .putString("supabase_bucket", it.bucket)
                                .apply()
                            cloudNotice = "Настройки Supabase сохранены"
                            cloudError = false
                        },
                        onTestConnection = { candidate ->
                            scope.launch {
                                cloudBusy = true
                                try {
                                    val status = withContext(Dispatchers.IO) { SupabaseClient(candidate).testConnection() }
                                    cloudNotice = status
                                    cloudError = false
                                } catch (e: Exception) {
                                    cloudNotice = e.message ?: "Не удалось подключиться к Supabase"
                                    cloudError = true
                                } finally {
                                    cloudBusy = false
                                }
                            }
                        },
                        onShowHiddenChanged = {
                            showHidden = it
                            prefs.edit().putBoolean("show_hidden", it).apply()
                            fileRefresh++
                        },
                        onAnimationsChanged = {
                            animations = it
                            prefs.edit().putBoolean("animations", it).apply()
                        },
                        onManualStorageChanged = {
                            manualStorage = it
                            prefs.edit().putBoolean("manual_storage", it).apply()
                        },
                        onSyncAllChanged = {
                            syncAll = it
                            prefs.edit().putBoolean("sync_all", it).apply()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppHeader(tab: AppTab, dark: Boolean) {
    val textColor = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 13.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(GhColors.Lime),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Cloud, contentDescription = null, tint = Color(0xFF061627), modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text("GH7ST CLOUD", color = textColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
            Text(tab.label.uppercase(Locale.getDefault()), color = muted, fontSize = 10.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.size(8.dp).clip(CircleShape).background(GhColors.Lime))
        Spacer(Modifier.width(7.dp))
        Text("MULTI-CLOUD", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun HomeScreen(
    dark: Boolean,
    allFilesAccess: Boolean,
    config: SupabaseConfig,
    session: SupabaseSession?,
    teraboxSession: TeraboxSession?,
    onRequestAccess: () -> Unit,
    onNavigate: (AppTab) -> Unit,
    onRefresh: () -> Unit
) {
    val textColor = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    val root = Environment.getExternalStorageDirectory()
    val usage = remember(allFilesAccess) {
        try {
            val stat = StatFs(root.absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            Triple(total, free, if (total > 0L) (total - free).toFloat() / total.toFloat() else 0f)
        } catch (_: Exception) { Triple(0L, 0L, 0f) }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("ТВОЁ ЛИЧНОЕ ОБЛАКО.", color = textColor, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
                Text("Файлы. Два облака. Один центр управления.", color = muted, fontSize = 13.sp)
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFF102A45) else Color(0xFFDFF0FF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(19.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ПАМЯТЬ УСТРОЙСТВА", color = if (dark) Color(0xFFBCEAFF) else Color(0xFF075C91), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.Storage, null, tint = if (dark) GhColors.Lime else Color(0xFF087FBD))
                    }
                    Text(if (allFilesAccess) "Память телефона подключена" else "Подключи память телефона", color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (allFilesAccess) {
                        val used = usage.first - usage.second
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(formatBytes(used), color = textColor, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(7.dp))
                            Text("использовано из " + formatBytes(usage.first), color = muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(if (dark) Color(0xFF244664) else Color(0xFFC4E2F6))) {
                            Box(Modifier.fillMaxWidth(usage.third.coerceIn(0f, 1f)).height(8.dp).clip(CircleShape).background(if (dark) GhColors.Lime else Color(0xFF087FBD)))
                        }
                        Text(formatBytes(usage.second) + " свободно", color = muted, fontSize = 11.sp)
                    } else {
                        Text("Разрешение позволит работать с Download, DCIM, Documents, Pictures и другими общими папками.", color = muted, fontSize = 12.sp)
                        Button(onClick = onRequestAccess, colors = ButtonDefaults.buttonColors(containerColor = GhColors.Lime, contentColor = Color(0xFF061627))) {
                            Icon(Icons.Default.Lock, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Открыть доступ")
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Свободно", if (usage.second > 0L) formatBytes(usage.second) else "—", Icons.Default.Storage, dark, Modifier.weight(1f))
                MetricCard("Подключено облаков", ((if (session != null) 1 else 0) + (if (teraboxSession != null) 1 else 0)).toString() + " / 2", Icons.Default.Cloud, dark, Modifier.weight(1f))
            }
        }
        item {
            Text("БЫСТРЫЙ ДОСТУП", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction("Файлы", "Управление памятью", Icons.Default.FolderOpen, dark, Modifier.weight(1f)) { onNavigate(AppTab.FILES) }
                QuickAction("Облако", "Supabase + TeraBox", Icons.Default.Cloud, dark, Modifier.weight(1f)) { onNavigate(AppTab.CLOUD) }
                QuickAction("История", "Передачи файлов", Icons.Default.History, dark, Modifier.weight(1f)) { onNavigate(AppTab.ACTIVITY) }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("СОСТОЯНИЕ ОБЛАКА", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.CloudDone, null, tint = if (session != null || teraboxSession != null) GhColors.Lime else muted)
                    }
                    Text(
                        when {
                            session != null || teraboxSession != null -> "Есть подключённые облака"
                            config.projectUrl.isBlank() -> "Настрой Supabase или TeraBox"
                            else -> "Подключи Supabase и TeraBox"
                        },
                        color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                    )
                    Text("Файлы передаются вручную. Синхронизация в фоне пока отключена.", color = muted, fontSize = 12.sp)
                    TextButton(onClick = { onNavigate(AppTab.SETTINGS) }) { Text("Настроить подключение") }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("GH7ST CLOUD", color = muted, fontSize = 10.sp, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                Text("v0.6.0 • MULTI-CLOUD", color = muted, fontSize = 9.sp, letterSpacing = .5.sp)
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, dark: Boolean, modifier: Modifier = Modifier) {
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = GhColors.Lime, modifier = Modifier.size(19.dp))
            Text(value, color = text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
            Text(title, color = muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun QuickAction(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    Card(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
        Column(Modifier.padding(13.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = GhColors.Lime, modifier = Modifier.size(21.dp))
            Text(title, color = text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(subtitle, color = muted, fontSize = 9.sp, maxLines = 2)
        }
    }
}

@Composable
private fun FilesScreen(
    dark: Boolean,
    allFilesAccess: Boolean,
    currentDirectory: File,
    refresh: Int,
    showHidden: Boolean,
    onRequestAccess: () -> Unit,
    onNavigate: (File) -> Unit,
    onRefresh: () -> Unit,
    onUpload: (File) -> Unit,
    onLog: (String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val textColor = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(FileSort.NAME) }
    var showSort by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    var actionTarget by remember { mutableStateOf<File?>(null) }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val displayName = queryDisplayName(context, uri) ?: "imported_" + System.currentTimeMillis()
                val safeName = File(displayName).name
                var destination = File(currentDirectory, safeName)
                if (destination.exists()) {
                    val dot = safeName.lastIndexOf('.')
                    val baseName = if (dot > 0) safeName.substring(0, dot) else safeName
                    val extension = if (dot > 0) safeName.substring(dot) else ""
                    destination = File(currentDirectory, baseName + "_" + System.currentTimeMillis() + extension)
                }
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IOException("Не удалось прочитать выбранный файл")
                onLog("Импорт файла", destination.name, true)
                Toast.makeText(context, "Файл добавлен", Toast.LENGTH_SHORT).show()
                onRefresh()
            } catch (e: Exception) {
                onLog("Ошибка импорта", e.message ?: "Файл", false)
                Toast.makeText(context, e.message ?: "Не удалось импортировать файл", Toast.LENGTH_LONG).show()
            }
        }
    }

    val root = Environment.getExternalStorageDirectory().canonicalFile
    val current = remember(currentDirectory) {
        try {
            currentDirectory.canonicalFile
        } catch (_: Exception) { root }
    }
    val files = remember(current, refresh, query, sort, showHidden) {
        val raw = current.listFiles()?.toList().orEmpty()
            .filter { showHidden || !it.name.startsWith(".") }
            .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        when (sort) {
            FileSort.NAME -> raw.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.getDefault()) })
            FileSort.DATE -> raw.sortedByDescending { it.lastModified() }
            FileSort.SIZE -> raw.sortedByDescending { if (it.isFile) it.length() else Long.MAX_VALUE }
        }
    }

    fun shareFile(file: File, view: Boolean) {
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
            val mime = java.net.URLConnection.guessContentTypeFromName(file.name) ?: "*/*"
            val intent = if (view) Intent(Intent.ACTION_VIEW) else Intent(Intent.ACTION_SEND)
            if (view) {
                intent.setDataAndType(uri, mime)
            } else {
                intent.type = mime
                intent.putExtra(Intent.EXTRA_STREAM, uri)
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(if (view) intent else Intent.createChooser(intent, "Поделиться файлом"))
        } catch (e: Exception) {
            Toast.makeText(context, "Не удалось открыть файл: " + (e.message ?: ""), Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(current.name.ifBlank { "Внутренняя память" }, color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (current.absolutePath == root.absolutePath) "Внутренняя память" else current.absolutePath.removePrefix(root.absolutePath),
                    color = muted, fontSize = 10.sp, maxLines = 1
                )
            }
            if (current.absolutePath != root.absolutePath) {
                IconButton(onClick = { current.parentFile?.let(onNavigate) }) {
                    Icon(Icons.Default.ArrowBack, "Назад", tint = GhColors.Lime)
                }
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Обновить", tint = muted) }
        }

        if (!allFilesAccess) {
            Card(colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFF352B1D) else Color(0xFFFFF0D6)), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, tint = GhColors.Amber)
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Нужен доступ к файлам", color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Разреши доступ, чтобы просматривать обычные папки телефона.", color = muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = onRequestAccess) { Text("Открыть") }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Поиск в этой папке…") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    shape = RoundedCornerShape(15.dp)
                )
                Box {
                    IconButton(onClick = { showSort = true }) { Icon(Icons.Default.Sort, "Сортировка", tint = GhColors.Lime) }
                    DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                        FileSort.values().forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.title) },
                                onClick = { sort = option; showSort = false }
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showCreate = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.CreateNewFolder, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Новая папка")
                }
                OutlinedButton(onClick = { importPicker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Добавить")
                }
            }
            Text(files.size.toString() + " элементов", color = muted, fontSize = 11.sp)
            if (files.isEmpty()) {
                EmptyPanel(
                    title = if (query.isBlank()) "Здесь пока пусто" else "Ничего не найдено",
                    subtitle = if (query.isBlank()) "Создай папку или положи сюда файлы." else "Попробуй другое название.",
                    dark = dark
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    items(files, key = { it.absolutePath }) { file ->
                        FileRow(
                            file = file,
                            dark = dark,
                            onOpen = {
                                if (file.isDirectory) onNavigate(file) else shareFile(file, true)
                            },
                            onMore = { actionTarget = file }
                        )
                    }
                }
            }
        }
    }

    actionTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(file.name, maxLines = 2) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (file.isDirectory) "Папка" else formatBytes(file.length()), color = muted, fontSize = 12.sp)
                    Text(file.absolutePath, color = muted, fontSize = 10.sp)
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        actionTarget = null
                        if (file.isDirectory) onNavigate(file) else shareFile(file, true)
                    }) { Text("Открыть") }
                    if (file.isFile) {
                        TextButton(onClick = {
                            actionTarget = null
                            shareFile(file, false)
                        }) { Text("Поделиться") }
                        TextButton(onClick = {
                            actionTarget = null
                            onUpload(file)
                        }) { Text("Загрузить в Supabase") }
                    }
                    TextButton(onClick = {
                        renameValue = file.name
                        renameTarget = file
                        actionTarget = null
                    }) { Text("Переименовать") }
                    TextButton(onClick = {
                        deleteTarget = file
                        actionTarget = null
                    }) { Text("Удалить", color = GhColors.Red) }
                }
            },
            dismissButton = { TextButton(onClick = { actionTarget = null }) { Text("Закрыть") } }
        )
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Новая папка") },
            text = {
                OutlinedTextField(value = newFolderName, onValueChange = { newFolderName = it }, label = { Text("Название") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newFolderName.trim()
                    if (name.isNotEmpty() && !name.contains("/") && !name.contains("\\")) {
                        val made = File(current, name).mkdir()
                        Toast.makeText(context, if (made) "Папка создана" else "Не удалось создать папку", Toast.LENGTH_SHORT).show()
                        if (made) onRefresh()
                    }
                    newFolderName = ""
                    showCreate = false
                }) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Отмена") } }
        )
    }

    renameTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Переименовать") },
            text = { OutlinedTextField(value = renameValue, onValueChange = { renameValue = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameValue.trim()
                    val target = File(file.parentFile, name)
                    val ok = name.isNotBlank() && !name.contains("/") && !target.exists() && file.renameTo(target)
                    Toast.makeText(context, if (ok) "Имя изменено" else "Не удалось переименовать", Toast.LENGTH_SHORT).show()
                    if (ok) onRefresh()
                    renameTarget = null
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Отмена") } }
        )
    }

    deleteTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить " + file.name + "?") },
            text = { Text("Удаление нельзя отменить. Для папки будут удалены и её содержимое.") },
            confirmButton = {
                TextButton(onClick = {
                    val ok = file.deleteRecursively()
                    onLog("Удаление файла", file.name, ok)
                    Toast.makeText(context, if (ok) "Удалено" else "Не удалось удалить", Toast.LENGTH_SHORT).show()
                    if (ok) onRefresh()
                    deleteTarget = null
                }) { Text("Удалить", color = GhColors.Red) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(file: File, dark: Boolean, onOpen: () -> Unit, onMore: () -> Unit) {
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(panel)
            .combinedClickable(onClick = onOpen, onLongClick = onMore)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(39.dp).clip(RoundedCornerShape(11.dp))
                .background(if (file.isDirectory) GhColors.Lime.copy(alpha = .15f) else GhColors.Cyan.copy(alpha = .13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null, tint = if (file.isDirectory) GhColors.Lime else GhColors.Cyan)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(file.name, color = text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
            Text(
                if (file.isDirectory) "Папка" else formatBytes(file.length()) + " • " + formatDate(file.lastModified()),
                color = muted, fontSize = 10.sp, maxLines = 1
            )
        }
        IconButton(onClick = onMore) { Icon(Icons.Default.MoreVert, "Действия", tint = muted) }
    }
}

@Composable
private fun CloudScreen(
    dark: Boolean,
    config: SupabaseConfig,
    session: SupabaseSession?,
    items: List<CloudObject>,
    busy: Boolean,
    notice: String?,
    noticeIsError: Boolean,
    onSignIn: (String, String, Boolean) -> Unit,
    onSignOut: () -> Unit,
    onRefresh: () -> Unit,
    onUpload: () -> Unit,
    onDownload: (CloudObject) -> Unit
) {
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var createAccount by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Supabase Storage", color = text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Твоё личное облако", color = muted, fontSize = 12.sp)
                }
                Box(Modifier.size(9.dp).clip(CircleShape).background(if (session != null) GhColors.Lime else muted))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Cloud, null, tint = GhColors.Lime)
                        Spacer(Modifier.width(8.dp))
                        Text("ПОДКЛЮЧЕНИЕ", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    }
                    Text(
                        when {
                            config.projectUrl.isBlank() || config.publicKey.isBlank() -> "Не настроено"
                            session != null -> "Аккаунт подключён"
                            else -> "Проект настроен — требуется вход"
                        },
                        color = text, fontSize = 16.sp, fontWeight = FontWeight.Bold
                    )
                    Text("Проект: " + (config.projectUrl.removePrefix("https://").substringBefore("/") .ifBlank { "не задан" }), color = muted, fontSize = 11.sp)
                    Text("Bucket: " + config.bucket, color = muted, fontSize = 11.sp)
                }
            }
        }
        if (session == null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Text(if (createAccount) "Создать аккаунт" else "Войти в аккаунт", color = text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = email, onValueChange = { email = it },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        OutlinedTextField(
                            value = password, onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text("Пароль") }, visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )
                        Button(
                            onClick = { onSignIn(email.trim(), password, createAccount) },
                            enabled = !busy && config.projectUrl.isNotBlank() && config.publicKey.isNotBlank() &&
                                email.contains("@") && password.length >= 6,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = GhColors.Lime, contentColor = Color(0xFF061627))
                        ) {
                            Text(if (createAccount) "Зарегистрироваться" else "Войти")
                        }
                        TextButton(onClick = { createAccount = !createAccount }) {
                            Text(if (createAccount) "Уже есть аккаунт? Войти" else "Нет аккаунта? Создать")
                        }
                        Text("Для регистрации в Supabase может потребоваться подтверждение email.", color = muted, fontSize = 10.sp)
                    }
                }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, null, tint = GhColors.Lime)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(session.email.ifBlank { "Supabase user" }, color = text, fontWeight = FontWeight.SemiBold)
                                Text("Личные файлы • доступ по аккаунту", color = muted, fontSize = 10.sp)
                            }
                            IconButton(onClick = onSignOut) { Icon(Icons.Default.Logout, "Выйти", tint = muted) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onUpload, enabled = !busy, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = GhColors.Lime, contentColor = Color(0xFF061627))) {
                                Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Загрузить")
                            }
                            OutlinedButton(onClick = onRefresh, enabled = !busy, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Обновить")
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ФАЙЛЫ В ОБЛАКЕ", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.weight(1f))
                    Text(items.size.toString() + " / 100", color = muted, fontSize = 10.sp)
                }
            }
            if (items.isEmpty() && !busy) {
                item { EmptyPanel("Облако пока пустое", "Загрузи первый файл — он появится в личной папке аккаунта.", dark) }
            }
            items(items, key = { it.name }) { item ->
                Row(
                    Modifier.fillMaxWidth().background(panel, RoundedCornerShape(15.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.InsertDriveFile, null, tint = GhColors.Cyan)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.name, color = text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(formatBytes(item.sizeBytes), color = muted, fontSize = 10.sp)
                    }
                    IconButton(onClick = { onDownload(item) }, enabled = !busy) {
                        Icon(Icons.Default.Download, "Скачать", tint = GhColors.Lime)
                    }
                }
            }
        }
        if (busy) {
            item { Text("Выполняется операция…", color = muted, fontSize = 11.sp) }
        }
        if (!notice.isNullOrBlank()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = if (noticeIsError) Color(0xFF3A2424) else Color(0xFF203426)), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (noticeIsError) Icons.Default.Warning else Icons.Default.CheckCircle, null, tint = if (noticeIsError) GhColors.Red else GhColors.Lime)
                        Spacer(Modifier.width(8.dp))
                        Text(notice, color = text, fontSize = 11.sp)
                    }
                }
            }
        }
        item {
            Text("Хранилище приватное. Доступ к объектам ограничивается политиками Supabase Storage для папки текущего пользователя.", color = muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ActivityScreen(dark: Boolean, entries: List<TransferEntry>, onClear: () -> Unit) {
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("История операций", color = text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Последние действия с файлами", color = muted, fontSize = 11.sp)
            }
            TextButton(onClick = onClear, enabled = entries.isNotEmpty()) { Text("Очистить") }
        }
        Spacer(Modifier.height(12.dp))
        if (entries.isEmpty()) {
            EmptyPanel("Пока нет операций", "Загрузка, скачивание и удаление будут появляться здесь.", dark)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(entries) { entry ->
                    Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(14.dp)).padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (entry.success) Icons.Default.CheckCircle else Icons.Default.Warning, null, tint = if (entry.success) GhColors.Lime else GhColors.Red)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, color = text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(entry.detail, color = muted, fontSize = 10.sp, maxLines = 2)
                        }
                        Text(entry.timestamp, color = muted, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    dark: Boolean,
    config: SupabaseConfig,
    teraboxClientId: String,
    teraboxRootDirectory: String,
    onTeraBoxSettingsSaved: (String, String) -> Unit,
    allFilesAccess: Boolean,
    showHidden: Boolean,
    animations: Boolean,
    manualStorage: Boolean,
    syncAll: Boolean,
    onRequestAccess: () -> Unit,
    onThemeChanged: (Boolean) -> Unit,
    onConfigSaved: (SupabaseConfig) -> Unit,
    onTestConnection: (SupabaseConfig) -> Unit,
    onShowHiddenChanged: (Boolean) -> Unit,
    onAnimationsChanged: (Boolean) -> Unit,
    onManualStorageChanged: (Boolean) -> Unit,
    onSyncAllChanged: (Boolean) -> Unit
) {
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    var url by remember(config.projectUrl) { mutableStateOf(config.projectUrl) }
    var key by remember(config.publicKey) { mutableStateOf(config.publicKey) }
    var bucket by remember(config.bucket) { mutableStateOf(config.bucket) }
    var teraboxId by remember(teraboxClientId) { mutableStateOf(teraboxClientId) }
    var teraboxPath by remember(teraboxRootDirectory) { mutableStateOf(teraboxRootDirectory) }
    var showKey by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Настройки", color = text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Подстрой GH7ST CLOUD под себя.", color = muted, fontSize = 12.sp)
            }
        }
        item {
            SettingsGroup("ВНЕШНИЙ ВИД", panel, muted) {
                SettingsSwitch("Тёмная тема", "Графитовый интерфейс GH7ST", dark, onThemeChanged, text, muted)
                Divider(color = muted.copy(alpha = .18f))
                SettingsSwitch("Плавные анимации", "Переходы между экранами и мягкие появления", animations, onAnimationsChanged, text, muted)
            }
        }
        item {
            SettingsGroup("ФАЙЛЫ И ПАМЯТЬ", panel, muted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Доступ ко всей памяти", color = text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(if (allFilesAccess) "Разрешение активно" else "Нужно разрешение Android", color = muted, fontSize = 10.sp)
                    }
                    TextButton(onClick = onRequestAccess) { Text(if (allFilesAccess) "Открыть" else "Разрешить") }
                }
                Divider(color = muted.copy(alpha = .18f))
                SettingsSwitch("Показывать скрытые файлы", "Файлы и папки, начинающиеся с точки", showHidden, onShowHiddenChanged, text, muted)
                Divider(color = muted.copy(alpha = .18f))
                SettingsSwitch("Ручной выбор хранилища", "Подтверждать место передачи файла", manualStorage, onManualStorageChanged, text, muted)
                Divider(color = muted.copy(alpha = .18f))
                SettingsSwitch("Все подключённые источники", "Режим выбора всех источников для будущих правил синхронизации", syncAll, onSyncAllChanged, text, muted)
            }
        }
        item {
            SettingsGroup("SUPABASE • CLOUD BACKEND", panel, muted) {
                Text("Project URL", color = muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = url, onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("https://your-project.supabase.co") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                Text("Publishable / anon key", color = muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = key, onValueChange = { key = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("sb_publishable_… или anon JWT") },
                    visualTransformation = if (showKey) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation()
                )
                TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Скрыть ключ" else "Показать ключ") }
                Text("Storage bucket", color = muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = bucket, onValueChange = { bucket = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("gh7st-cloud") }
                )
                Button(
                    onClick = {
                        onConfigSaved(SupabaseConfig(url.trim().trimEnd('/'), key.trim(), bucket.trim()))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = GhColors.Lime, contentColor = Color(0xFF061627))
                ) { Text("Сохранить настройки") }
                OutlinedButton(
                    onClick = { onTestConnection(SupabaseConfig(url.trim().trimEnd('/'), key.trim(), bucket.trim())) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = url.startsWith("https://") && key.isNotBlank()
                ) { Text("Проверить соединение") }
                Text("Используй только publishable/anon key. Никогда не вставляй service_role key в мобильное приложение.", color = muted, fontSize = 10.sp)
            }
        }
        item {
            SettingsGroup("TERABOX • OFFICIAL OPEN PLATFORM", panel, muted) {
                Text("Client ID одобренного приложения", color = muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = teraboxId,
                    onValueChange = { teraboxId = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("TeraBox Client ID") }
                )
                Text("Путь приложения (замени APP_ID на выданный ID)", color = muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = teraboxPath,
                    onValueChange = { teraboxPath = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    placeholder = { Text(DEFAULT_TERABOX_ROOT) }
                )
                Button(
                    onClick = { onTeraBoxSettingsSaved(teraboxId, teraboxPath) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = GhColors.Lime, contentColor = Color(0xFF061627))
                ) { Text("Сохранить TeraBox") }
                Text(
                    "Client Secret и Private Secret добавляются только в Supabase Edge Function secrets. В APK эти секреты не хранятся. Нужны одобрение TeraBox Open Platform и развёрнутая функция terabox-auth.",
                    color = muted,
                    fontSize = 10.sp
                )
            }
        }
        item {
            SettingsGroup("БЕЗОПАСНОСТЬ", panel, muted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = GhColors.Lime)
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("Токены зашифрованы", color = text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("Хранятся через Android Keystore на устройстве.", color = muted, fontSize = 10.sp)
                    }
                }
                Divider(color = muted.copy(alpha = .18f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, null, tint = GhColors.Cyan)
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("Локальное управление", color = text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("Файлы не отправляются без твоего действия.", color = muted, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            Text("GH7ST CLOUD 0.6.0 • Android 8.0+", color = muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    panel: Color,
    muted: Color,
    content: @Composable () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(19.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Text(title, color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            content()
        }
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    text: Color,
    muted: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(subtitle, color = muted, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun EmptyPanel(title: String, subtitle: String, dark: Boolean) {
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(panel).padding(23.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(Icons.Default.FolderOpen, null, tint = GhColors.Lime, modifier = Modifier.size(30.dp))
        Text(title, color = text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(subtitle, color = muted, fontSize = 11.sp)
    }
}

private fun readSession(store: SecureStore): SupabaseSession? {
    val raw = store.get("supabase_session") ?: return null
    return try {
        val json = JSONObject(raw)
        SupabaseSession(
            accessToken = json.getString("access"),
            refreshToken = json.getString("refresh"),
            userId = json.getString("user"),
            email = json.optString("email"),
            expiresAt = json.optLong("expires")
        )
    } catch (_: Exception) { null }
}

private fun encodeSession(session: SupabaseSession): String =
    JSONObject()
        .put("access", session.accessToken)
        .put("refresh", session.refreshToken)
        .put("user", session.userId)
        .put("email", session.email)
        .put("expires", session.expiresAt)
        .toString()

private fun readTransferLog(prefs: android.content.SharedPreferences): List<TransferEntry> {
    return try {
        val raw = prefs.getString("transfer_log", null) ?: return emptyList()
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            TransferEntry(
                item.optString("title"),
                item.optString("detail"),
                item.optString("timestamp"),
                item.optBoolean("success")
            )
        }
    } catch (_: Exception) { emptyList() }
}

private fun encodeLog(entries: List<TransferEntry>): String {
    val array = JSONArray()
    entries.forEach { entry ->
        array.put(
            JSONObject()
                .put("title", entry.title)
                .put("detail", entry.detail)
                .put("timestamp", entry.timestamp)
                .put("success", entry.success)
        )
    }
    return array.toString()
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return bytes.toString() + " B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
    return String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
}

private fun formatDate(time: Long): String =
    SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(time))


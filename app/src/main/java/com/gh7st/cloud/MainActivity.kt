package com.gh7st.cloud

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile

private val Bg = Color(0xFF080910)
private val Panel = Color(0xFF141725)
private val Accent = Color(0xFF9B7BFF)
private val Cyan = Color(0xFF5EDCFF)
private val Muted = Color(0xFF9AA3B8)

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("gh7st_cloud", MODE_PRIVATE) }
    private var allFilesAccess by mutableStateOf(hasAllFilesAccess())

    override fun onResume() {
        super.onResume()
        allFilesAccess = hasAllFilesAccess()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Bg, surface = Panel, primary = Accent,
                secondary = Cyan, onBackground = Color.White, onSurface = Color.White
            )) {
                CloudApp(
                    savedFolder = prefs.getString("folder_uri", null),
                    savedProviders = prefs.getStringSet("connected_providers", emptySet())?.toList() ?: emptyList(),
                    allFilesAccess = allFilesAccess,
                    onRequestFullAccess = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                data = Uri.parse("package:$packageName")
                            }
                            startActivity(intent)
                        }
                    },
                    onFolderPicked = { uri -> prefs.edit().putString("folder_uri", uri.toString()).apply() },
                    onProvidersChanged = { uris -> prefs.edit().putStringSet("connected_providers", uris.toSet()).apply() }
                )
            }
        }
    }
}

private fun hasAllFilesAccess(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

private enum class Tab(val label: String) {
    HOME("Главная"), FILES("Файлы"), CLOUDS("Облака"), SETTINGS("Настройки")
}

@Composable
private fun CloudApp(savedFolder: String?, savedProviders: List<String>, allFilesAccess: Boolean, onRequestFullAccess: () -> Unit, onFolderPicked: (Uri) -> Unit, onProvidersChanged: (List<String>) -> Unit) {
    var selectedTab by remember { mutableStateOf(Tab.HOME) }
    var folderUri by remember { mutableStateOf(savedFolder?.let(Uri::parse)) }
    var refresh by remember { mutableIntStateOf(0) }
    var connectedProviders by remember { mutableStateOf(savedProviders) }
    val context = androidx.compose.ui.platform.LocalContext.current

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) { }
            folderUri = uri
            onFolderPicked(uri)
            refresh++
        }
    }

    val providerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) { }
            val updated = (connectedProviders + uri.toString()).distinct()
            connectedProviders = updated
            onProvidersChanged(updated)
        }
    }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF101321), contentColor = Color.White) {
                Tab.values().forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(when (tab) {
                                Tab.HOME -> Icons.Default.Dashboard
                                Tab.FILES -> Icons.Default.Folder
                                Tab.CLOUDS -> Icons.Default.Cloud
                                Tab.SETTINGS -> Icons.Default.Settings
                            }, contentDescription = tab.label)
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent, selectedTextColor = Accent,
                            indicatorColor = Accent.copy(alpha = .15f),
                            unselectedIconColor = Muted, unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            Tab.HOME -> HomeScreen(folderUri, allFilesAccess, onRequestFullAccess, { folderPicker.launch(null) }, padding)
            Tab.FILES -> FilesScreen(folderUri, allFilesAccess, onRequestFullAccess, refresh, { folderPicker.launch(null) }, padding, { refresh++ })
            Tab.CLOUDS -> ProvidersScreen(
                padding = padding,
                connectedProviders = connectedProviders,
                onConnect = { providerPicker.launch(null) },
                onDisconnect = { uri ->
                    try {
                        context.contentResolver.releasePersistableUriPermission(
                            Uri.parse(uri),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    } catch (_: SecurityException) { }
                    val updated = connectedProviders.filterNot { it == uri }
                    connectedProviders = updated
                    onProvidersChanged(updated)
                }
            )
            Tab.SETTINGS -> SettingsScreen(padding)
        }
    }
}

@Composable
private fun HomeScreen(folderUri: Uri?, allFilesAccess: Boolean, onRequestFullAccess: () -> Unit, onPick: () -> Unit, padding: PaddingValues) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val folder = remember(folderUri, allFilesAccess) {
        if (allFilesAccess) DocumentFile.fromFile(Environment.getExternalStorageDirectory())
        else folderUri?.let { DocumentFile.fromTreeUri(context, it) }
    }
    val fileCount = remember(folderUri, allFilesAccess) { folder?.listFiles()?.size ?: 0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("GH7ST CLOUD", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text("PERSONAL HYBRID STORAGE", color = Muted, style = MaterialTheme.typography.labelSmall)
                }
                Box(Modifier.size(42.dp).background(Accent.copy(alpha = .16f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CloudQueue, null, tint = Accent)
                }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Color(0xFF28204A), Color(0xFF142A3B))), RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ТВОЁ ЛИЧНОЕ ОБЛАКО", color = Color(0xFFC8C0FF), style = MaterialTheme.typography.labelMedium)
                    Text("Все хранилища.\nОдин центр управления.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Локальная память уже поддерживается. Облачные подключения добавляются отдельными адаптерами.", color = Color(0xFFD0D5E5))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Источники", if (allFilesAccess) "Полный доступ" else if (folderUri == null) "0 / 1" else "1 / 1", Icons.Default.Storage, Modifier.weight(1f))
                StatCard("Элементы памяти", fileCount.toString(), Icons.Default.InsertDriveFile, Modifier.weight(1f))
            }
        }
        item {
            SectionTitle("МОИ ХРАНИЛИЩА")
            StorageCard("Память телефона", if (allFilesAccess) "Доступ ко всему общему хранилищу включён" else if (folderUri == null) "Нужен доступ к памяти" else "Подключена одна папка",
                Icons.Default.Smartphone, if (allFilesAccess) "Активно" else "Разрешить", if (allFilesAccess) onPick else onRequestFullAccess)
            Spacer(Modifier.height(10.dp))
            StorageCard("Облачные провайдеры", "Google Drive, OneDrive, Dropbox, R2, TeraBox",
                Icons.Default.Cloud, "Добавить позже", {})
        }
        item {
            SectionTitle("БЫСТРЫЕ ДЕЙСТВИЯ")
            ActionRow("Доступ ко всей памяти", "Download, DCIM, Documents, Pictures и другие общие папки", Icons.Default.FolderOpen, onRequestFullAccess)
            ActionRow("Подключить отдельную папку", "Выбрать папку через системный проводник", Icons.Default.CreateNewFolder, onPick)
        }
        item { Text("GH7ST CLOUD • v0.3.0", color = Muted, style = MaterialTheme.typography.labelSmall) }
    }
}

@Composable
private fun FilesScreen(
    folderUri: Uri?,
    allFilesAccess: Boolean,
    onRequestFullAccess: () -> Unit,
    refresh: Int,
    onPick: () -> Unit,
    padding: PaddingValues,
    onChanged: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val root = remember(folderUri, allFilesAccess) {
        if (allFilesAccess) DocumentFile.fromFile(Environment.getExternalStorageDirectory())
        else folderUri?.let { DocumentFile.fromTreeUri(context, it) }
    }
    val navigation = remember(folderUri) { mutableStateListOf<DocumentFile>() }
    val current = navigation.lastOrNull() ?: root
    var showCreateFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = navigation.isNotEmpty()) {
        navigation.removeAt(navigation.lastIndex)
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && current != null) {
            try {
                val displayName = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                    ?: "imported_file"
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val target = current.createFile(mime, displayName)
                if (target == null) {
                    message = "Не удалось создать файл в выбранной папке"
                } else {
                    val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                        context.contentResolver.openOutputStream(target.uri, "w")?.use { output ->
                            input.copyTo(output)
                        } ?: throw IllegalStateException("Не удалось открыть файл для записи")
                    }
                    message = if (copied != null) "Файл добавлен: $displayName" else "Не удалось прочитать исходный файл"
                    onChanged()
                }
            } catch (e: Exception) {
                message = "Ошибка импорта: ${e.localizedMessage ?: "неизвестная ошибка"}"
            }
        }
    }

    val files = remember(current?.uri, refresh) {
        current?.listFiles()?.sortedWith(compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name?.lowercase() }) ?: emptyList()
    }

    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Мои файлы", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(current?.name ?: "Локальное хранилище", color = Muted)
            }
            if (navigation.isNotEmpty()) {
                IconButton(onClick = { navigation.removeAt(navigation.lastIndex) }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Назад", tint = Accent)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (root == null) {
            EmptyState("Память ещё не подключена", "Разреши доступ ко всему общему хранилищу или выбери отдельную папку.", "Доступ ко всей памяти", onRequestFullAccess)
        } else {
            if (!allFilesAccess) {
                OutlinedButton(onClick = onRequestFullAccess, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.LockOpen, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Открыть доступ ко всей памяти")
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importPicker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.FileUpload, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Импорт")
                }
                OutlinedButton(onClick = { showCreateFolder = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.CreateNewFolder, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Папка")
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Элементы: ${files.size}", color = Muted, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(8.dp))
            if (files.isEmpty()) {
                EmptyState("Папка пуста", "Импортируй файл или создай новую папку.", "Импортировать файл") {
                    importPicker.launch(arrayOf("*/*"))
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(files, key = { it.uri.toString() }) { file ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Panel, RoundedCornerShape(14.dp))
                                .clickable(enabled = file.isDirectory) {
                                    navigation.add(file)
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                null,
                                tint = if (file.isDirectory) Accent else Cyan
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(file.name ?: "Без названия", fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (file.isDirectory) "Папка • открыть" else formatBytes(file.length()),
                                    color = Muted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (file.isDirectory) Icon(Icons.Default.ChevronRight, null, tint = Muted)
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolder) {
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            title = { Text("Новая папка") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Название папки") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newFolderName.trim()
                    if (name.isNotEmpty()) {
                        val created = current?.createDirectory(name)
                        message = if (created != null) "Папка создана: $name" else "Не удалось создать папку"
                        if (created != null) onChanged()
                    }
                    newFolderName = ""
                    showCreateFolder = false
                }) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolder = false }) { Text("Отмена") }
            }
        )
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("GH7ST CLOUD") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("ОК") } }
        )
    }
}

@Composable
private fun ProvidersScreen(
    padding: PaddingValues,
    connectedProviders: List<String>,
    onConnect: () -> Unit,
    onDisconnect: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(padding).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Облачные провайдеры", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Подключай папки через системный Android-проводник. Доступные облачные приложения появятся в списке источников, если поддерживают Storage Access Framework.",
            color = Muted
        )
        Button(onClick = onConnect, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.AddLink, null)
            Spacer(Modifier.width(8.dp))
            Text("Подключить хранилище")
        }
        SectionTitle("ПОДКЛЮЧЁННЫЕ ИСТОЧНИКИ")
        if (connectedProviders.isEmpty()) {
            EmptyState("Пока ничего не подключено", "Нажми «Подключить хранилище» и выбери облачный диск или папку.", "Подключить", onConnect)
        } else {
            connectedProviders.forEach { rawUri ->
                val doc = remember(rawUri) { DocumentFile.fromTreeUri(context, Uri.parse(rawUri)) }
                Row(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CloudDone, null, tint = Accent)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(doc?.name ?: "Подключённая папка", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Доступ через Android • " + if (doc?.canWrite() == true) "чтение и запись" else "только чтение",
                            color = Muted, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(onClick = { onDisconnect(rawUri) }) {
                        Icon(Icons.Default.LinkOff, contentDescription = "Отключить", tint = Muted)
                    }
                }
            }
        }
        Text(
            "Это подключение папки через системный интерфейс Android, а не прямая OAuth-интеграция. Фоновая синхронизация и перенос между облаками будут отдельным этапом. Не все провайдеры поддерживают выбор папок.",
            color = Muted, style = MaterialTheme.typography.bodySmall
        )
        SectionTitle("ПЛАНИРУЕМЫЕ ИНТЕГРАЦИИ")
        ProviderRow("Google Drive", "Через приложение или официальный API", "Планируется", Icons.Default.Cloud)
        ProviderRow("Microsoft OneDrive", "Через системный поставщик или Graph API", "Планируется", Icons.Default.CloudQueue)
        ProviderRow("Dropbox", "Через системный поставщик или Dropbox API", "Планируется", Icons.Default.Folder)
        ProviderRow("Cloudflare R2", "S3-compatible API; нужны endpoint и ключи", "Планируется", Icons.Default.Storage)
        ProviderRow("TeraBox", "Требуется подтверждённый официальный API-доступ", "Исследуется", Icons.Default.Cloud)
    }
}

@Composable
private fun SettingsScreen(padding: PaddingValues) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("gh7st_cloud", android.content.Context.MODE_PRIVATE) }
    var manualStorage by remember { mutableStateOf(prefs.getBoolean("manual_storage", true)) }
    var syncAll by remember { mutableStateOf(prefs.getBoolean("sync_all", true)) }

    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Настройки", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Управление поведением будущей синхронизации.", color = Muted)
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ручной выбор хранилища", fontWeight = FontWeight.SemiBold)
                Text("Выбирать место назначения перед отправкой файлов.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = manualStorage, onCheckedChange = {
                manualStorage = it
                prefs.edit().putBoolean("manual_storage", it).apply()
            })
        }
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Синхронизация ALL", fontWeight = FontWeight.SemiBold)
                Text("В будущем включит все подключённые и отмеченные источники.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = syncAll, onCheckedChange = {
                syncAll = it
                prefs.edit().putBoolean("sync_all", it).apply()
            })
        }
        ProviderRow("Безопасность", "Не публикуй токены облачных аккаунтов в GitHub", "Важно", Icons.Default.Shield)
        ProviderRow("Версия", "GH7ST CLOUD Android", "0.4.0", Icons.Default.Info)
        Text("Эти настройки сохраняются на устройстве. Реальная передача файлов в облака ещё не включена: нужны официальные API и авторизация каждого сервиса.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun StatCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.background(Panel, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = Accent)
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(title, color = Muted, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun StorageCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, status: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Accent, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Text(status, color = Cyan, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ProviderRow(title: String, subtitle: String, status: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Text(status, color = Cyan, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Muted)
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String, button: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 50.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Default.FolderOpen, null, tint = Accent, modifier = Modifier.size(52.dp))
        Text(title, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted)
        Button(onClick = onClick) { Text(button) }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}

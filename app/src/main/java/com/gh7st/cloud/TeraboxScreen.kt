package com.gh7st.cloud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gh7st.cloud.data.TeraboxFile
import com.gh7st.cloud.data.TeraboxSession
import com.gh7st.cloud.ui.GhColors
import java.util.Locale

@Composable
fun TeraboxScreen(
    dark: Boolean,
    clientId: String,
    supabaseSignedIn: Boolean,
    session: TeraboxSession?,
    rootDirectory: String,
    directory: String,
    files: List<TeraboxFile>,
    busy: Boolean,
    notice: String?,
    noticeIsError: Boolean,
    onConnect: () -> Unit,
    onSignOut: () -> Unit,
    onRefresh: () -> Unit,
    onUpload: () -> Unit,
    onDownload: (TeraboxFile) -> Unit,
    onSearch: (String) -> Unit,
    onDelete: (TeraboxFile) -> Unit,
    onRename: (TeraboxFile, String) -> Unit,
    onOpenFolder: (TeraboxFile) -> Unit,
    onGoUp: () -> Unit,
    onOpenSupabase: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val text = if (dark) GhColors.Text else GhColors.LightText
    val muted = if (dark) GhColors.Muted else GhColors.LightMuted
    val panel = if (dark) GhColors.Surface else GhColors.LightSurface
    val expired = session != null && session.expiresAt <= System.currentTimeMillis()
    val hoursLeft = session?.let { ((it.expiresAt - System.currentTimeMillis()).coerceAtLeast(0L) / 3600000L) } ?: 0L
    val isAtRoot = directory.trimEnd('/') == rootDirectory.trimEnd('/')
    var searchQuery by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<TeraboxFile?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<TeraboxFile?>(null) }
    val visibleFiles = files.filter { it.name.contains(searchQuery, ignoreCase = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 17.dp, end = 17.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0B2544), Color(0xFF075C91), Color(0xFF0C223B))
                        )
                    )
                    .padding(19.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = .12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Cloud, null, tint = Color(0xFF83E8FF), modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("TERABOX", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
                            Text("ОФИЦИАЛЬНОЕ ОБЛАЧНОЕ ПОДКЛЮЧЕНИЕ", color = Color(0xFFBCEAFF), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
                        }
                        Box(Modifier.size(9.dp).clip(CircleShape).background(if (session != null && !expired) GhColors.Cyan else Color(0xFF71839A)))
                    }
                    Text(
                        when {
                            session != null && !expired -> "Твои файлы. Теперь и в TeraBox."
                            expired -> "Сессия закончилась"
                            else -> "Подключи своё облако"
                        },
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Просматривай, загружай и скачивай файлы в отдельном пространстве GH7ST CLOUD.",
                        color = Color(0xFFD4E8FA),
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (session == null || expired) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, null, tint = GhColors.Cyan)
                            Spacer(Modifier.width(8.dp))
                            Text("БЕЗОПАСНОЕ ПОДКЛЮЧЕНИЕ", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        Text(
                            if (expired) "Нужно войти заново" else "Подключение ещё не завершено",
                            color = text,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            when {
                                clientId.isBlank() -> "Сначала добавь Client ID одобренного приложения TeraBox в настройках."
                                !supabaseSignedIn -> "Для безопасного обмена OAuth-кода сначала войди в Supabase. Секреты TeraBox останутся на сервере."
                                else -> "Откроется официальный экран TeraBox. После подтверждения вернёшься сюда автоматически."
                            },
                            color = muted,
                            fontSize = 11.sp
                        )
                        Button(
                            onClick = when {
                                clientId.isBlank() -> onOpenSettings
                                !supabaseSignedIn -> onOpenSupabase
                                expired -> onRefresh
                                else -> onConnect
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GhColors.Lime,
                                contentColor = Color(0xFF061627)
                            )
                        ) {
                            Text(
                                when {
                                    clientId.isBlank() -> "Открыть настройки"
                                    !supabaseSignedIn -> "Подключить Supabase"
                                    expired -> "Обновить сессию"
                                    else -> "Connect TeraBox"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (expired && clientId.isNotBlank() && supabaseSignedIn) {
                            TextButton(onClick = onConnect, modifier = Modifier.fillMaxWidth()) {
                                Text("Не получилось обновить? Войти заново")
                            }
                        }
                        Text(
                            "Важно: TeraBox должен одобрить Open Platform-приложение и выдать Client ID / Client Secret / Private Secret. Папка должна содержать выданный TeraBox Assigned App ID.",
                            color = muted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("АККАУНТ ПОДКЛЮЧЁН", color = GhColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                                Text("TeraBox ID: " + session.userId.ifBlank { "подтверждён" }, color = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Сессия продлевается автоматически при необходимости • " + hoursLeft + " ч. до обновления", color = muted, fontSize = 10.sp)
                            }
                            IconButton(onClick = onSignOut) {
                                Icon(Icons.Default.Logout, "Отключить", tint = muted)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onUpload,
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = GhColors.Lime, contentColor = Color(0xFF061627))
                            ) {
                                Icon(Icons.Default.Upload, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Загрузить")
                            }
                            OutlinedButton(onClick = onRefresh, enabled = !busy, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Обновить")
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("МОЯ ПАПКА", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(directory, color = text, fontSize = 11.sp, maxLines = 2)
                    }
                    if (!isAtRoot) {
                        IconButton(onClick = onGoUp) {
                            Icon(Icons.Default.ArrowBack, "Назад", tint = GhColors.Cyan)
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, "Настройки", tint = muted)
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        IconButton(onClick = { onSearch(searchQuery.trim()) }, enabled = !busy) {
                            Icon(Icons.Default.Search, "Искать по всему GH7ST CLOUD", tint = GhColors.Cyan)
                        }
                    },
                    placeholder = { Text("Поиск по всему GH7ST CLOUD") },
                    shape = RoundedCornerShape(15.dp)
                )
            }
            if (busy) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                        color = GhColors.Cyan,
                        trackColor = GhColors.SurfaceRaised
                    )
                }
            }
            if (visibleFiles.isEmpty() && !busy) {
                item {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(panel).padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(Icons.Default.Folder, null, tint = GhColors.Cyan, modifier = Modifier.size(30.dp))
                        Text("В этой папке пока пусто", color = text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Загрузи файл или открой другую папку.", color = muted, fontSize = 11.sp)
                    }
                }
            }
            items(visibleFiles, key = { it.path }) { file ->
                var menuExpanded by remember(file.path) { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(panel)
                        .clickable(enabled = file.isDirectory) { onOpenFolder(file) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                            .background(if (file.isDirectory) Color(0xFF174B6A) else Color(0xFF17384F)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                            null,
                            tint = if (file.isDirectory) GhColors.Cyan else Color(0xFF9DCBFF)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(file.name, color = text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(
                            if (file.isDirectory) "Папка" else formatTeraboxBytes(file.sizeBytes),
                            color = muted,
                            fontSize = 10.sp
                        )
                    }
                    if (!file.isDirectory) {
                        IconButton(onClick = { onDownload(file) }, enabled = !busy) {
                            Icon(Icons.Default.Download, "Скачать", tint = GhColors.Cyan)
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, enabled = !busy) {
                            Icon(Icons.Default.MoreVert, "Действия", tint = muted)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Переименовать") },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = {
                                    menuExpanded = false
                                    renameTarget = file
                                    renameValue = file.name
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Удалить") },
                                leadingIcon = { Icon(Icons.Default.Delete, null) },
                                onClick = {
                                    menuExpanded = false
                                    deleteTarget = file
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = !notice.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (noticeIsError) Color(0xFF40232D) else Color(0xFF123A4B)
                    ),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (noticeIsError) Icons.Default.Warning else Icons.Default.CheckCircle,
                            null,
                            tint = if (noticeIsError) GhColors.Red else GhColors.Cyan
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(notice.orEmpty(), color = text, fontSize = 11.sp)
                    }
                }
            }
        }
        item {
            Text(
                "TeraBox OAuth и API работают только с одобренными Open Platform credentials. Токены зашифрованы на устройстве.",
                color = muted,
                fontSize = 10.sp
            )
        }
    }

    val renameFile = renameTarget
    if (renameFile != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Переименовать файл") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    label = { Text("Новое имя") }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameValue.isNotBlank() && renameValue.trim() != renameFile.name,
                    onClick = {
                        onRename(renameFile, renameValue.trim())
                        renameTarget = null
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Отмена") }
            }
        )
    }

    val deleteFile = deleteTarget
    if (deleteFile != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить из TeraBox?") },
            text = { Text("Файл «" + deleteFile.name + "» будет удалён из облака.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(deleteFile)
                    deleteTarget = null
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Отмена") }
            }
        )
    }
}

private fun formatTeraboxBytes(bytes: Long): String {
    if (bytes < 1024L) return bytes.toString() + " B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
    return String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
}

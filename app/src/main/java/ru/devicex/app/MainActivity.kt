package ru.devicex.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.app.ActivityManager
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale

private val Bg = Color(0xFF080B16)
private val Panel = Color(0xFF131A2B)
private val Purple = Color(0xFF9B7BFF)
private val Cyan = Color(0xFF55D6E8)
private val Muted = Color(0xFF9AA7C2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DeviceXApp() }
    }
}

private data class BatteryInfo(val level: Int, val temperature: String, val status: String)
private data class FileReport(
    val name: String, val mime: String, val size: Long, val sha256: String,
    val type: String, val notes: List<String>
)

@Composable
private fun DeviceXApp() {
    var page by remember { mutableIntStateOf(0) }
    val titles = listOf("Обзор", "Батарея", "Память", "Система", "Файлы")
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = Color.White) {
                val icons = listOf(Icons.Default.Dashboard, Icons.Default.BatteryFull, Icons.Default.Storage, Icons.Default.Memory, Icons.Default.FolderSearch)
                titles.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = page == index,
                        onClick = { page = index },
                        icon = { Icon(icons[index], contentDescription = title) },
                        label = { Text(title, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Cyan, selectedTextColor = Cyan,
                            indicatorColor = Color(0xFF26334B), unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).background(Bg)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).background(Brush.linearGradient(listOf(Purple, Cyan)), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PhoneAndroid, null, tint = Bg)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("DeviceX", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("МОНИТОРИНГ УСТРОЙСТВА", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
            }
            when (page) {
                0 -> OverviewScreen()
                1 -> BatteryScreen()
                2 -> MemoryScreen()
                3 -> SystemScreen()
                else -> FilesScreen()
            }
        }
    }
}

@Composable
private fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), content = content)
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 10.dp))
}

@Composable
private fun InfoCard(title: String, value: String, subtitle: String = "", accent: Color = Purple) {
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).background(Panel, RoundedCornerShape(18.dp)).padding(16.dp)) {
        Text(title, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        if (subtitle.isNotBlank()) Text(subtitle, color = accent, fontSize = 12.sp)
    }
}

private fun readBattery(context: Context): BatteryInfo {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.let {
        val raw = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (raw >= 0 && scale > 0) raw * 100 / scale else -1
    } ?: -1
    val tempRaw = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    val statusCode = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val status = when (statusCode) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Заряжается"
        BatteryManager.BATTERY_STATUS_FULL -> "Полностью заряжена"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Разряжается"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Не заряжается"
        else -> "Нет данных"
    }
    return BatteryInfo(level, if (tempRaw >= 0) String.format(Locale.US, "%.1f °C", tempRaw / 10f) else "Недоступно", status)
}

private fun memoryInfo(context: Context): ActivityManager.MemoryInfo {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    return ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
}

@Composable
private fun OverviewScreen() {
    val context = LocalContext.current
    val battery = remember { readBattery(context) }
    val ram = remember { memoryInfo(context) }
    val stat = remember { StatFs(Environment.getDataDirectory().path) }
    val free = stat.availableBytes / (1024.0 * 1024 * 1024)
    val total = stat.totalBytes / (1024.0 * 1024 * 1024)
    PageColumn {
        Text("Состояние устройства", color = Muted, fontSize = 13.sp)
        SectionTitle("Сводка")
        InfoCard("Заряд батареи", if (battery.level >= 0) "${battery.level}%" else "Нет данных", battery.status, Cyan)
        InfoCard("Свободная RAM", "${"%.1f".format(ram.availMem / 1073741824.0)} ГБ", "Из ${"%.1f".format(ram.totalMem / 1073741824.0)} ГБ")
        InfoCard("Свободное хранилище", "${"%.1f".format(free)} ГБ", "Из ${"%.1f".format(total)} ГБ", Cyan)
        Text("Данные читаются локально из Android API.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 12.dp))
    }
}

@Composable
private fun BatteryScreen() {
    val context = LocalContext.current
    val battery = remember { readBattery(context) }
    PageColumn {
        SectionTitle("Батарея")
        InfoCard("Уровень заряда", if (battery.level >= 0) "${battery.level}%" else "Недоступно", battery.status, Cyan)
        InfoCard("Температура аккумулятора", battery.temperature, "Значение сообщает Android")
        InfoCard("Состояние", battery.status, "Без оценки износа, если система её не предоставляет")
    }
}

@Composable
private fun MemoryScreen() {
    val context = LocalContext.current
    val ram = remember { memoryInfo(context) }
    val stat = remember { StatFs(Environment.getDataDirectory().path) }
    val usedRam = (ram.totalMem - ram.availMem).coerceAtLeast(0)
    val usedStorage = stat.totalBytes - stat.availableBytes
    PageColumn {
        SectionTitle("Память")
        InfoCard("Используется RAM", "${"%.2f".format(usedRam / 1073741824.0)} ГБ", "Всего ${"%.2f".format(ram.totalMem / 1073741824.0)} ГБ")
        InfoCard("Используется хранилище", "${"%.1f".format(usedStorage / 1073741824.0)} ГБ", "Всего ${"%.1f".format(stat.totalBytes / 1073741824.0)} ГБ")
        InfoCard("Доступно хранилище", "${"%.1f".format(stat.availableBytes / 1073741824.0)} ГБ")
        Text("Android ограничивает доступ приложений к данным других приложений. DeviceX не показывает закрытые данные.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SystemScreen() {
    PageColumn {
        SectionTitle("Информация об устройстве")
        InfoCard("Модель", Build.MODEL)
        InfoCard("Производитель", Build.MANUFACTURER)
        InfoCard("Android", Build.VERSION.RELEASE, "SDK ${Build.VERSION.SDK_INT}")
        InfoCard("Устройство", Build.DEVICE)
        InfoCard("Процессор / ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "Неизвестно", "Архитектура из системных ABI")
        InfoCard("Ядро", System.getProperty("os.version") ?: "Недоступно")
        Text("Универсальная температура CPU и точная загрузка CPU не заявляются: Android не предоставляет их надёжно на всех моделях.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
    }
}

@Composable
private fun FilesScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<FileReport?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            busy = true
            error = null
            scope.launch {
                try { report = withContext(Dispatchers.IO) { inspectFile(context, uri) } }
                catch (e: Exception) { error = e.localizedMessage ?: "Не удалось прочитать файл" }
                busy = false
            }
        }
    }
    PageColumn {
        SectionTitle("Проверка файлов")
        Text("Выбери файл через системное окно Android. DeviceX посчитает SHA-256 и проверит базовые признаки формата.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Purple), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Default.FolderOpen, null)
            Spacer(Modifier.width(8.dp))
            Text(if (busy) "Проверка..." else "Выбрать файл")
        }
        if (busy) { Spacer(Modifier.height(14.dp)); LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cyan) }
        error?.let { Text(it, color = Color(0xFFFF8A8A), modifier = Modifier.padding(top = 12.dp)) }
        report?.let { r ->
            SectionTitle("Результат")
            InfoCard("Файл", r.name, "${formatSize(r.size)} • ${r.mime}")
            InfoCard("Определённый тип", r.type)
            InfoCard("SHA-256", r.sha256, "Контрольная сумма файла", Cyan)
            r.notes.forEach { note ->
                Text("• $note", color = if (note.startsWith("Внимание")) Color(0xFFFFC078) else Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 5.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Важно: это базовая локальная проверка, а не антивирус. Отсутствие предупреждений не означает, что файл безопасен. Приложение не удаляет и не изменяет выбранные файлы.", color = Muted, fontSize = 12.sp)
    }
}

private fun inspectFile(context: Context, uri: Uri): FileReport {
    val name = queryName(context, uri)
    val mime = context.contentResolver.getType(uri) ?: "неизвестный MIME"
    val digest = MessageDigest.getInstance("SHA-256")
    val head = ByteArray(16)
    var headCount = 0
    var size = 0L
    context.contentResolver.openInputStream(uri).use { input ->
        requireNotNull(input) { "Android не смог открыть файл" }
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            digest.update(buffer, 0, count)
            if (headCount < head.size) {
                val take = minOf(count, head.size - headCount)
                System.arraycopy(buffer, 0, head, headCount, take)
                headCount += take
            }
            size += count
        }
    }
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val signature = detectSignature(head, headCount)
    val notes = mutableListOf<String>()
    if (ext in setOf("apk", "exe", "msi", "bat", "cmd", "sh", "jar", "dex", "js", "vbs", "ps1")) {
        notes += "Внимание: расширение относится к исполняемому или активному формату. Это не доказывает наличие вируса."
    }
    if (signature != "Не определён" && mime != "неизвестный MIME" && !mimeMatches(signature, mime)) {
        notes += "Внимание: MIME-тип от Android не совпадает с распознанной сигнатурой файла."
    }
    if (notes.isEmpty()) notes += "Явных несоответствий в базовой проверке не обнаружено."
    return FileReport(name, mime, size, digest.digest().joinToString("") { "%02x".format(it) }, signature, notes)
}

private fun queryName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) return cursor.getString(index) ?: "Без имени"
        }
    }
    return uri.lastPathSegment ?: "Без имени"
}

private fun detectSignature(bytes: ByteArray, count: Int): String {
    if (count >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) return "ZIP/контейнер (PK)"
    if (count >= 4 && bytes.copyOfRange(0, 4).contentEquals(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))) return "ELF executable"
    if (count >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) return "JPEG image"
    if (count >= 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))) return "PNG image"
    if (count >= 6 && String(bytes, 0, 6, Charsets.US_ASCII).startsWith("GIF8")) return "GIF image"
    if (count >= 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-") return "PDF document"
    return "Не определён"
}

private fun mimeMatches(signature: String, mime: String): Boolean = when (signature) {
    "JPEG image" -> mime.contains("jpeg") || mime.contains("jpg") || mime == "application/octet-stream"
    "PNG image" -> mime.contains("png") || mime == "application/octet-stream"
    "GIF image" -> mime.contains("gif") || mime == "application/octet-stream"
    "PDF document" -> mime.contains("pdf") || mime == "application/octet-stream"
    else -> true
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes Б"
    bytes < 1024 * 1024 -> "${"%.1f".format(bytes / 1024.0)} КБ"
    bytes < 1024L * 1024 * 1024 -> "${"%.1f".format(bytes / 1048576.0)} МБ"
    else -> "${"%.2f".format(bytes / 1073741824.0)} ГБ"
}

package com.phonecontrol.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private data class DnsEntry(
    val category: String, val name: String, val primary: String,
    val secondary: String, val hostname: String, val note: String
)

private val dnsEntries = listOf(
    DnsEntry("Россия", "Яндекс DNS — обычный", "77.88.8.8", "77.88.8.1", "dns.yandex.ru", "Без контентной фильтрации"),
    DnsEntry("Россия", "Яндекс DNS — безопасный", "77.88.8.88", "77.88.8.2", "safe.dns.yandex.ru", "Защита от вредоносных сайтов"),
    DnsEntry("Россия", "Яндекс DNS — семейный", "77.88.8.7", "77.88.8.3", "family.dns.yandex.ru", "Семейная фильтрация"),
    DnsEntry("Защита", "AdGuard DNS", "94.140.14.14", "94.140.15.15", "dns.adguard-dns.com", "Блокировка рекламы и трекеров"),
    DnsEntry("Семейные", "AdGuard Family", "94.140.14.15", "94.140.15.16", "family.adguard-dns.com", "Семейная фильтрация"),
    DnsEntry("Мировые", "Cloudflare", "1.1.1.1", "1.0.0.1", "one.one.one.one", "Публичный DNS"),
    DnsEntry("Мировые", "Google Public DNS", "8.8.8.8", "8.8.4.4", "dns.google", "Публичный DNS")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("phone_control", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
            PhoneControlApp(dark = dark, onTheme = {
                dark = it
                prefs.edit().putBoolean("dark", it).apply()
            })
        }
    }
}

@Composable
private fun PhoneControlApp(dark: Boolean, onTheme: (Boolean) -> Unit) {
    val context = LocalContext.current
    val bg = if (dark) Color(0xFF101513) else Color(0xFFF6F7F5)
    val card = if (dark) Color(0xFF202925) else Color.White
    val fg = if (dark) Color(0xFFF2F5F2) else Color(0xFF18211D)
    val muted = if (dark) Color(0xFFB4C0B9) else Color(0xFF68756E)
    var page by remember { mutableStateOf("Главная") }
    var selectedCategory by remember { mutableStateOf("Все") }
    var query by remember { mutableStateOf("") }

    MaterialTheme(colors = if (dark) darkColors(primary = Color(0xFFB5E5C5), surface = card, background = bg, onSurface = fg)
                       else lightColors(primary = Color(0xFF26734B), surface = card, background = bg, onSurface = fg)) {
        Scaffold(
            backgroundColor = bg,
            topBar = {
                TopAppBar(
                    title = { Column { Text("PHONE CONTROL", fontWeight = FontWeight.Bold, color = fg); Text(page, fontSize = 12.sp, color = muted) } },
                    backgroundColor = bg, elevation = 0.dp,
                    actions = { TextButton(onClick = { page = "Настройки" }) { Text("⚙", color = fg, fontSize = 20.sp) } }
                )
            },
            bottomBar = {
                BottomNavigation(backgroundColor = card, elevation = 8.dp) {
                    listOf("Главная", "DNS", "Устройство", "Настройки").forEach { item ->
                        BottomNavigationItem(selected = page == item, onClick = { page = item },
                            icon = { Text(when(item) { "Главная" -> "⌂"; "DNS" -> "◎"; "Устройство" -> "▣"; else -> "⚙" }, fontSize = 18.sp) },
                            label = { Text(item, fontSize = 10.sp) }, selectedContentColor = MaterialTheme.colors.primary,
                            unselectedContentColor = muted)
                    }
                }
            }
        ) { padding ->
            when (page) {
                "DNS" -> DnsScreen(context, card, fg, muted, selectedCategory, { selectedCategory = it }, query, { query = it }, padding)
                "Устройство" -> DeviceScreen(context, card, fg, muted, padding)
                "Настройки" -> SettingsScreen(dark, onTheme, card, fg, muted, padding)
                else -> HomeScreen(context, card, fg, muted, onOpen = { page = it }, padding)
            }
        }
    }
}

@Composable
private fun HomeScreen(context: Context, card: Color, fg: Color, muted: Color, onOpen: (String) -> Unit, padding: PaddingValues) {
    val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    val storage = StatFs(Environment.getDataDirectory().path)
    val freeGb = storage.availableBytes / (1024.0 * 1024 * 1024)
    val totalGb = storage.totalBytes / (1024.0 * 1024 * 1024)
    LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 14.dp)) {
        item { Text("Всё необходимое — в одном месте", color = muted, fontSize = 14.sp) }
        item {
            Card(backgroundColor = card, shape = RoundedCornerShape(20.dp), elevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Состояние телефона", color = muted)
                    Spacer(Modifier.height(8.dp))
                    Text("$level%", color = fg, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Text("Заряд аккумулятора", color = muted)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(level / 100f, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text("Свободно хранилища: ${String.format(Locale.US, "%.1f", freeGb)} ГБ из ${String.format(Locale.US, "%.1f", totalGb)} ГБ", color = fg)
                }
            }
        }
        item { Text("Разделы", color = fg, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        items(listOf("DNS" to "Каталог DNS, копирование и системная настройка", "Устройство" to "Модель, Android, память и сеть", "Настройки" to "Темы и параметры приложения")) { entry ->
            Card(backgroundColor = card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { onOpen(entry.first) }) {
                Column(Modifier.padding(16.dp)) {
                    Text(entry.first, color = fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(entry.second, color = muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun DnsScreen(context: Context, card: Color, fg: Color, muted: Color, category: String, onCategory: (String) -> Unit, query: String, onQuery: (String) -> Unit, padding: PaddingValues) {
    val categories = listOf("Все", "Россия", "Защита", "Семейные", "Мировые")
    val filtered = dnsEntries.filter { (category == "Все" || it.category == category) &&
            (it.name.contains(query, true) || it.primary.contains(query) || it.hostname.contains(query, true)) }
    LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            OutlinedTextField(value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(), label = { Text("Поиск DNS") }, singleLine = true)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.forEach { c ->
                    TextButton(onClick = { onCategory(c) }) {
                        Text(c, color = if (category == c) MaterialTheme.colors.primary else muted, fontSize = 11.sp, fontWeight = if (category == c) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        item { Text("${filtered.size} DNS-серверов", color = muted, fontSize = 12.sp) }
        items(filtered) { dns ->
            Card(backgroundColor = card, shape = RoundedCornerShape(16.dp), elevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(dns.name, color = fg, fontWeight = FontWeight.Bold)
                    Text(dns.note, color = muted, fontSize = 12.sp)
                    Text("IPv4: ${dns.primary}  ·  ${dns.secondary}", color = fg, fontSize = 12.sp)
                    Text("Private DNS hostname: ${dns.hostname}", color = MaterialTheme.colors.primary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copyText(context, dns.primary); Toast.makeText(context, "Адрес скопирован", Toast.LENGTH_SHORT).show() }) { Text("Копировать IP") }
                        Button(onClick = {
                            try { context.startActivity(Intent(Settings.ACTION_PRIVATE_DNS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            catch (_: Exception) { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }) { Text("Настроить DNS") }
                    }
                }
            }
        }
        item { Text("Примечание: Android Private DNS использует имя хоста DNS-over-TLS, а не IPv4. После открытия системного экрана настройте режим «Имя хоста провайдера» и введите hostname из карточки.", color = muted, fontSize = 11.sp) }
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("DNS", text))
}

@Composable
private fun DeviceScreen(context: Context, card: Color, fg: Color, muted: Color, padding: PaddingValues) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork
    val caps = cm.getNetworkCapabilities(network)
    val connection = when {
        caps == null -> "Нет подключения"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Мобильная сеть"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Другое подключение"
    }
    val stat = StatFs(Environment.getDataDirectory().path)
    val totalRam = (Runtime.getRuntime().maxMemory() / (1024 * 1024))
    val rows = listOf(
        "Производитель" to android.os.Build.MANUFACTURER,
        "Модель" to android.os.Build.MODEL,
        "Устройство" to android.os.Build.DEVICE,
        "Android" to android.os.Build.VERSION.RELEASE,
        "Уровень API" to android.os.Build.VERSION.SDK_INT.toString(),
        "Подключение" to connection,
        "Доступно хранилища" to "${stat.availableBytes / (1024 * 1024 * 1024)} ГБ",
        "Объём раздела данных" to "${stat.totalBytes / (1024 * 1024 * 1024)} ГБ",
        "Лимит памяти процесса" to "$totalRam МБ"
    )
    LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item { Text("Информация, полученная из Android API", color = muted, fontSize = 12.sp) }
        items(rows) { row ->
            Card(backgroundColor = card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.first, color = muted, modifier = Modifier.weight(1f))
                    Text(row.second, color = fg, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(dark: Boolean, onTheme: (Boolean) -> Unit, card: Color, fg: Color, muted: Color, padding: PaddingValues) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(backgroundColor = card, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Оформление", color = fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Тема применяется внутри Phone Control", color = muted, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (dark) "Тёмная тема" else "Светлая тема", color = fg, modifier = Modifier.weight(1f))
                    Switch(checked = dark, onCheckedChange = onTheme)
                }
            }
        }
        Text("Версия 1.0 · Phone Control", color = muted, fontSize = 12.sp)
        Text("Утилита показывает только данные, доступные обычному Android-приложению. Некоторые системные параметры требуют ручного подтверждения в настройках Android.", color = muted, fontSize = 12.sp)
    }
}

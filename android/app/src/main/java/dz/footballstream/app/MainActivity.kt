package dz.footballstream.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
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
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val API_BASE = "https://footballstream-api-m09e.onrender.com"

private val Night = Color(0xFF080F1B)
private val Panel = Color(0xFF121E2D)
private val Panel2 = Color(0xFF1A293A)
private val Mint = Color(0xFF21D6A0)
private val Coral = Color(0xFFFF5B65)
private val Muted = Color(0xFF91A2B6)

data class MatchItem(val home: String, val away: String, val competition: String, val kickoff: String, val status: String)
data class ChannelItem(val name: String, val country: String, val category: String, val sourceCount: Int, val streamUrl: String, val watchUrl: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FootballStreamApp() }
    }
}

@Composable
private fun FootballStreamApp() {
    var tab by remember { mutableIntStateOf(0) }
    var matches by remember { mutableStateOf<List<MatchItem>>(emptyList()) }
    var channels by remember { mutableStateOf<List<ChannelItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("الكل") }

    LaunchedEffect(tab, refreshKey) {
        loading = true
        error = null
        try {
            when (tab) {
                0 -> channels = withContext(Dispatchers.IO) { loadChannels() }
                1 -> matches = withContext(Dispatchers.IO) { loadMatches() }
                else -> Unit
            }
        } catch (_: Exception) {
            error = "تعذر الاتصال بالخادم. تحقق من الإنترنت ثم أعد المحاولة."
        } finally {
            loading = false
        }
    }

    val categories = remember(channels) {
        listOf("الكل") + channels.map { it.category.ifBlank { "متنوعة" } }.distinct()
    }
    val visibleChannels = channels.filter {
        (category == "الكل" || it.category.ifBlank { "متنوعة" } == category) &&
            (search.isBlank() || it.name.contains(search, true) || it.country.contains(search, true))
    }
    val visibleMatches = matches.filter {
        search.isBlank() || it.home.contains(search, true) || it.away.contains(search, true) || it.competition.contains(search, true)
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, secondary = Coral, background = Night, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Night,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF0D1724), contentColor = Color.White) {
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0; search = "" },
                        icon = { Icon(Icons.Default.Tv, null) },
                        label = { Text("القنوات") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, selectedTextColor = Mint, indicatorColor = Color(0xFF183C3B))
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1; search = "" },
                        icon = { Icon(Icons.Default.SportsSoccer, null) },
                        label = { Text("المباريات") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, selectedTextColor = Mint, indicatorColor = Color(0xFF183C3B))
                    )
                    NavigationBarItem(
                        selected = tab == 2, onClick = { tab = 2; search = "" },
                        icon = { Icon(Icons.Default.LiveTv, null) },
                        label = { Text("Yacine TV") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, selectedTextColor = Mint, indicatorColor = Color(0xFF183C3B))
                    )
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Header(onRefresh = { refreshKey++ })
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(when (tab) { 0 -> "اكتشف القنوات"; 1 -> "جدول المباريات"; else -> "Yacine TV" }, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                            Text(when (tab) { 0 -> "بثك الرياضي في مكان واحد"; 1 -> "تابع المباريات القادمة والمباشرة"; else -> "تصفّح القنوات حسب التصنيف" }, color = Muted, fontSize = 12.sp)
                        }
                        Surface(shape = CircleShape, color = Panel2, modifier = Modifier.size(42.dp).clickable { refreshKey++ }) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Refresh, "تحديث", tint = Mint) }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        placeholder = { Text("ابحث عن قناة أو مباراة...", color = Muted, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = Mint) },
                        singleLine = true, shape = RoundedCornerShape(15.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Mint, unfocusedBorderColor = Color(0xFF29394B),
                            focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                            cursorColor = Mint, focusedTextColor = Color.White, unfocusedTextColor = Color.White
                        )
                    )
                    Spacer(Modifier.height(14.dp))
                    when {
                        loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Mint) }
                        error != null -> EmptyState(error!!)
                        tab == 0 -> {
                            CategoryStrip(categories, category) { category = it }
                            Spacer(Modifier.height(8.dp))
                            if (visibleChannels.isEmpty()) {
                                EmptyState(if (channels.isEmpty()) "القنوات ستظهر هنا عند إضافة مصادر بث مرخّصة وفعّالة إلى الخادم." else "لا توجد نتائج مطابقة لبحثك.")
                            } else {
                                LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(visibleChannels) { ChannelCard(it) }
                                }
                            }
                        }
                        tab == 1 -> {
                            LiveSummary(matches.size)
                            Spacer(Modifier.height(10.dp))
                            if (visibleMatches.isEmpty()) EmptyState(if (matches.isEmpty()) "لا توجد مباريات متاحة حالياً. حدّث القائمة لاحقاً." else "لا توجد نتائج مطابقة لبحثك.")
                            else LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(visibleMatches) { MatchCard(it) }
                            }
                        }
                        else -> YacineTvPage()
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(onRefresh: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF17283A), Color(0xFF102D35)))).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = Mint, modifier = Modifier.size(46.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text("FS", color = Color(0xFF062019), fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("FOOTBALLSTREAM", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("LIVE • SPORTS • EVERYWHERE", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
        }
        IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "تحديث", tint = Color.White) }
    }
}

@Composable
private fun CategoryStrip(categories: List<String>, selected: String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories) { item ->
            FilterChip(
                selected = selected == item, onClick = { onSelect(item) },
                label = { Text(item, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Mint, selectedLabelColor = Color(0xFF062019),
                    containerColor = Panel, labelColor = Muted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = selected == item,
                    borderColor = Color(0xFF2A3A4C), selectedBorderColor = Mint
                )
            )
        }
    }
}

@Composable
private fun LiveSummary(count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp).background(
            Brush.horizontalGradient(listOf(Color(0xFF173D3A), Color(0xFF172A3C))),
            RoundedCornerShape(16.dp)
        ).padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = Coral, shape = CircleShape, modifier = Modifier.size(9.dp)) {}
        Spacer(Modifier.width(9.dp))
        Text("مركز المباريات", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text("$count مباراة", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChannelCard(channel: ChannelItem) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(17.dp)).clickable(enabled = channel.streamUrl.isNotBlank() || channel.watchUrl.isNotBlank()) {
            if (channel.streamUrl.isNotBlank()) {
                context.startActivity(Intent(context, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_STREAM_URL, channel.streamUrl))
            } else {
                context.startActivity(Intent(context, SourceWebViewActivity::class.java)
                    .putExtra(SourceWebViewActivity.EXTRA_MATCH_TITLE, channel.name)
                    .putExtra(SourceWebViewActivity.EXTRA_MATCH_META, "بث رسمي مجاني")
                    .putExtra(SourceWebViewActivity.EXTRA_SOURCE_URL, channel.watchUrl))
            }
        }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = RoundedCornerShape(13.dp), color = Color(0xFF20384A), modifier = Modifier.size(54.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.LiveTv, null, tint = Mint, modifier = Modifier.size(28.dp)) }
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(channel.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(listOf(channel.country, channel.category).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "قناة رياضية" }, color = Muted, fontSize = 11.sp)
            Text(if (channel.streamUrl.isNotBlank() || channel.watchUrl.isNotBlank()) "مشاهدة عبر المصدر الرسمي" else "المصدر غير متاح حالياً", color = if (channel.streamUrl.isNotBlank() || channel.watchUrl.isNotBlank()) Mint else Muted, fontSize = 10.sp)
        }
        Surface(shape = CircleShape, color = if (channel.streamUrl.isNotBlank() || channel.watchUrl.isNotBlank()) Mint else Panel2, modifier = Modifier.size(38.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.LiveTv, null, tint = if (channel.streamUrl.isNotBlank() || channel.watchUrl.isNotBlank()) Night else Muted, modifier = Modifier.size(19.dp)) }
        }
    }
}

@Composable
private fun MatchCard(match: MatchItem) {
    val context = LocalContext.current
    val live = match.status.contains("live", true) || match.status.contains("مباشر")
    Column(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(17.dp)).clickable {
            context.startActivity(Intent(context, SourceWebViewActivity::class.java)
                .putExtra(SourceWebViewActivity.EXTRA_MATCH_TITLE, match.home + " - " + match.away)
                .putExtra(SourceWebViewActivity.EXTRA_MATCH_META, listOf(match.competition, match.kickoff, match.status).filter { it.isNotBlank() }.joinToString(" • ")))
        }.padding(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(match.competition.ifBlank { "مباراة كرة قدم" }, color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            if (live) {
                Surface(color = Color(0xFF48232B), shape = RoundedCornerShape(20.dp)) {
                    Text("مباشر", color = Coral, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            } else Text(match.status.ifBlank { "قريباً" }, color = Mint, fontSize = 10.sp)
        }
        Spacer(Modifier.height(15.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamBadge(match.home)
            Spacer(Modifier.width(9.dp))
            Text(match.home, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("VS", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text(match.kickoff.ifBlank { "—" }, color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text(match.away, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            Spacer(Modifier.width(9.dp))
            TeamBadge(match.away)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CalendarMonth, null, tint = Muted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text("تفاصيل المباراة ومصادر المشاهدة", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun TeamBadge(name: String) {
    Surface(shape = CircleShape, color = Panel2, modifier = Modifier.size(42.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(name.trim().take(1).uppercase(), color = Mint, fontWeight = FontWeight.Black, fontSize = 17.sp)
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.SportsSoccer, null, tint = Mint, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(12.dp))
            Text(message, color = Muted, fontSize = 13.sp, lineHeight = 20.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

private fun requestJson(path: String): JSONObject {
    val connection = URL("$API_BASE$path").openConnection() as HttpURLConnection
    connection.connectTimeout = 15000
    connection.readTimeout = 15000
    connection.requestMethod = "GET"
    return try {
        if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
        JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }
}

private fun loadMatches(): List<MatchItem> {
    val array = requestJson("/api/matches").optJSONArray("matches") ?: return emptyList()
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        MatchItem(
            item.optString("home_team", item.optString("home", "الفريق الأول")),
            item.optString("away_team", item.optString("away", "الفريق الثاني")),
            item.optString("competition", item.optString("league", "")),
            item.optString("kickoff", item.optString("start_time", "")),
            item.optString("status", "")
        )
    }
}

private fun loadChannels(): List<ChannelItem> {
    val array = requestJson("/api/channels").optJSONArray("channels") ?: return emptyList()
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val sources = item.optJSONArray("sources")
        val playable = sources?.let { list ->
            (0 until list.length()).asSequence()
                .mapNotNull { list.optJSONObject(it) }
                .firstOrNull { it.optBoolean("alive", false) && it.optString("url").startsWith("https://") }
                ?.optString("url", "")
        } ?: ""
        ChannelItem(
            item.optString("name", "قناة"),
            item.optString("country", ""),
            item.optString("category", ""),
            sources?.length() ?: 0,
            playable,
            item.optString("watch_url", "")
        )
    }
}

package dz.footballstream.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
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

data class MatchItem(val home: String, val away: String, val competition: String, val kickoff: String, val status: String)
data class ChannelItem(val name: String, val country: String, val category: String, val sourceCount: Int, val streamUrl: String)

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

    LaunchedEffect(tab, refreshKey) {
        loading = true
        error = null
        try {
            if (tab == 0) matches = withContext(Dispatchers.IO) { loadMatches() }
            else channels = withContext(Dispatchers.IO) { loadChannels() }
        } catch (_: Exception) {
            error = "تعذر الاتصال بالخادم. حاول التحديث بعد لحظات."
        } finally {
            loading = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF24D18B), secondary = Color(0xFF65E6B2),
        background = Color(0xFF08111B), surface = Color(0xFF111D2A)
    )) {
        Scaffold(
            containerColor = Color(0xFF08111B),
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF101B27)) {
                    NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.CalendarMonth, null) }, label = { Text("المباريات") })
                    NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.LiveTv, null) }, label = { Text("القنوات") })
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.SportsSoccer, null, tint = Color(0xFF24D18B), modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("FOOTBALLSTREAM", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                        Text("كرة القدم بين يديك", color = Color(0xFF9AABBA), fontSize = 12.sp)
                    }
                    IconButton(onClick = { refreshKey++ }) { Icon(Icons.Default.Refresh, "تحديث", tint = Color.White) }
                }
                Spacer(Modifier.height(22.dp))
                Text(if (tab == 0) "مباريات اليوم" else "القنوات", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("توقيت الجزائر • بيانات من الخادم", color = Color(0xFF9AABBA), fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                when {
                    loading -> Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    error != null -> EmptyState(error!!)
                    tab == 0 && matches.isEmpty() -> EmptyState("لا توجد مباريات متاحة حالياً. ستظهر هنا بعد توفر بيانات المزود.")
                    tab == 0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) { items(matches) { MatchCard(it) } }
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { SourceWebsiteCard() }
                        if (channels.isEmpty()) {
                            item { EmptyState("لا توجد قنوات مستقلة مضافة حالياً. يمكنك مشاهدة البث المتاح من المصدر المرخّص أعلاه.") }
                        } else {
                            items(channels) { ChannelCard(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchCard(match: MatchItem) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth().clickable {
        context.startActivity(Intent(context, SourceWebViewActivity::class.java)
            .putExtra(SourceWebViewActivity.EXTRA_MATCH_TITLE, match.home + " - " + match.away)
            .putExtra(SourceWebViewActivity.EXTRA_MATCH_META, listOf(match.competition, match.kickoff, match.status).filter { it.isNotBlank() }.joinToString(" • ")))
    }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF142231))) {
        Column(Modifier.padding(16.dp)) {
            Text(match.competition.ifBlank { "مباراة" }, color = Color(0xFF24D18B), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(match.home, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("VS", color = Color(0xFF8DA0B2), fontWeight = FontWeight.Bold)
                Text(match.away, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(listOf(match.kickoff, match.status).filter { it.isNotBlank() }.joinToString("  •  "), color = Color(0xFF9AABBA), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LiveTv, null, tint = Color(0xFF24D18B), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("اضغط للمشاهدة داخل التطبيق", color = Color(0xFF24D18B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SourceWebsiteCard() {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF142B35))) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LiveTv, null, tint = Color(0xFF24D18B), modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("البث المباشر", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("المصدر: livesoccer911.com", color = Color(0xFF9AABBA), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("شاهد البث من المصدر داخل التطبيق، حتى عند عدم وجود مباراة في قائمة اليوم.", color = Color(0xFFB7C5D2), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { context.startActivity(Intent(context, SourceWebViewActivity::class.java)) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF24D18B))
            ) { Text("فتح البث داخل التطبيق", color = Color(0xFF06130E), fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ChannelCard(channel: ChannelItem) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF142231))) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.LiveTv, null, tint = Color(0xFF24D18B), modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(channel.name, color = Color.White, fontWeight = FontWeight.Bold)
                Text(listOf(channel.country, channel.category).filter { it.isNotBlank() }.joinToString(" • "), color = Color(0xFF9AABBA), fontSize = 12.sp)
                Text("${channel.sourceCount} مصدر", color = Color(0xFF24D18B), fontSize = 11.sp)
            }
            TextButton(
                onClick = {
                    context.startActivity(Intent(context, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_STREAM_URL, channel.streamUrl))
                },
                enabled = channel.streamUrl.isNotBlank()
            ) { Text("مشاهدة") }
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF142231))) {
        Text(message, Modifier.padding(20.dp), color = Color(0xFFB7C5D2), lineHeight = 21.sp)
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
            playable
        )
    }
}

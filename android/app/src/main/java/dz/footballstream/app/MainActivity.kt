package dz.footballstream.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val API_BASE = "https://footballstream-api-m09e.onrender.com"

data class MatchItem(
    val home: String,
    val away: String,
    val competition: String,
    val kickoff: String,
    val status: String
)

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
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val result = withContext(Dispatchers.IO) { loadMatches() }
            matches = result
            error = null
        } catch (e: Exception) {
            error = "تعذر تحميل المباريات حالياً"
        } finally {
            loading = false
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF24D18B),
            secondary = Color(0xFF65E6B2),
            background = Color(0xFF08111B),
            surface = Color(0xFF111D2A)
        )
    ) {
        Scaffold(
            containerColor = Color(0xFF08111B),
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF101B27)) {
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0 },
                        icon = { Icon(Icons.Default.CalendarMonth, null) },
                        label = { Text("المباريات") }
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1 },
                        icon = { Icon(Icons.Default.LiveTv, null) },
                        label = { Text("القنوات") }
                    )
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SportsSoccer, null, tint = Color(0xFF24D18B), modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("FOOTBALLSTREAM", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                        Text("كرة القدم بين يديك", color = Color(0xFF9AABBA), fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(22.dp))
                if (tab == 0) {
                    Text("مباريات اليوم", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("توقيت الجزائر • تحديث من الخادم", color = Color(0xFF9AABBA), fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    when {
                        loading -> Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        error != null -> EmptyState(error!!)
                        matches.isEmpty() -> EmptyState("لا توجد مباريات متاحة حالياً. ستظهر هنا عند توفر البيانات.")
                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(matches) { match -> MatchCard(match) }
                        }
                    }
                } else {
                    Text("القنوات", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    EmptyState("ستظهر هنا القنوات التي تم التحقق من حقوق بثها وإعادة توزيعها.")
                }
            }
        }
    }
}

@Composable
private fun MatchCard(match: MatchItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF142231))
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(match.competition.ifBlank { "مباراة" }, color = Color(0xFF24D18B), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(match.home, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("VS", color = Color(0xFF8DA0B2), fontWeight = FontWeight.Bold)
                Text(match.away, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(listOf(match.kickoff, match.status).filter { it.isNotBlank() }.joinToString("  •  "),
                color = Color(0xFF9AABBA), fontSize = 12.sp)
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF142231))
    ) {
        Text(message, modifier = Modifier.padding(20.dp), color = Color(0xFFB7C5D2), lineHeight = 21.sp)
    }
}

private fun loadMatches(): List<MatchItem> {
    val connection = URL("$API_BASE/api/matches").openConnection() as HttpURLConnection
    connection.connectTimeout = 12000
    connection.readTimeout = 12000
    connection.requestMethod = "GET"
    return try {
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val array = JSONObject(body).optJSONArray("matches") ?: return emptyList()
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            MatchItem(
                home = item.optString("home_team", item.optString("home", "الفريق الأول")),
                away = item.optString("away_team", item.optString("away", "الفريق الثاني")),
                competition = item.optString("competition", item.optString("league", "")),
                kickoff = item.optString("kickoff", item.optString("start_time", "")),
                status = item.optString("status", "")
            )
        }
    } finally {
        connection.disconnect()
    }
}

package dz.footballstream.app

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val YACINE_API = "https://footballstream-api-m09e.onrender.com"
private val YacinePanel = Color(0xFF121E2D)
private val YacineMint = Color(0xFF21D6A0)
private val YacineMuted = Color(0xFF91A2B6)

private data class YacineCategory(val id: String, val name: String)
private data class YacineChannel(val id: String, val name: String)

@Composable
fun YacineTvPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var categories by remember { mutableStateOf<List<YacineCategory>>(emptyList()) }
    var channels by remember { mutableStateOf<List<YacineChannel>>(emptyList()) }
    var selected by remember { mutableStateOf<YacineCategory?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadCategories() {
        scope.launch {
            loading = true
            error = null
            try {
                categories = withContext(Dispatchers.IO) { fetchYacineCategories() }
                selected = null
                channels = emptyList()
            } catch (_: Exception) {
                error = "تعذر تحميل تصنيفات Yacine TV. حاول مجدداً."
            } finally {
                loading = false
            }
        }
    }

    fun loadChannels(category: YacineCategory) {
        scope.launch {
            selected = category
            loading = true
            error = null
            try {
                channels = withContext(Dispatchers.IO) { fetchYacineChannels(category.id) }
            } catch (_: Exception) {
                error = "تعذر تحميل قنوات هذا التصنيف."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadCategories() }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected != null) {
                IconButton(onClick = {
                    selected = null
                    channels = emptyList()
                    error = null
                }) { Icon(Icons.Default.ArrowBack, "رجوع", tint = YacineMint) }
            }
            Column(Modifier.weight(1f)) {
                Text(selected?.name ?: "Yacine TV", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (selected == null) "تصفّح تصنيفات القنوات" else "اختر قناة لبدء المشاهدة", color = YacineMuted, fontSize = 11.sp)
            }
            TextButton(onClick = {
                if (selected == null) loadCategories() else selected?.let { loadChannels(it) }
            }) { Text("تحديث", color = YacineMint) }
        }

        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = YacineMint)
            }
            error != null -> Column(
                Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(error!!, color = YacineMuted)
                TextButton(onClick = {
                    if (selected == null) loadCategories() else selected?.let { loadChannels(it) }
                }) { Text("إعادة المحاولة", color = YacineMint) }
            }
            selected == null -> LazyColumn(
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(categories) { category ->
                    Row(
                        Modifier.fillMaxWidth().background(YacinePanel, RoundedCornerShape(15.dp))
                            .clickable { loadChannels(category) }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = Color(0xFF20384A), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(46.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.LiveTv, null, tint = YacineMint)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(category.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.ArrowBack, null, tint = YacineMuted)
                    }
                }
                if (categories.isEmpty()) item {
                    Text("لا توجد تصنيفات متاحة حالياً.", color = YacineMuted, modifier = Modifier.padding(16.dp))
                }
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(channels) { channel ->
                    Row(
                        Modifier.fillMaxWidth().background(YacinePanel, RoundedCornerShape(15.dp))
                            .clickable {
                                scope.launch {
                                    loading = true
                                    error = null
                                    try {
                                        val stream = withContext(Dispatchers.IO) { fetchYacineStream(channel.id) }
                                        val uri = Uri.parse(stream)
                                        if (uri.scheme != "https" || uri.host.isNullOrBlank()) {
                                            error = "رابط البث غير آمن أو غير مدعوم."
                                        } else {
                                            context.startActivity(
                                                Intent(context, PlayerActivity::class.java)
                                                    .putExtra(PlayerActivity.EXTRA_STREAM_URL, stream)
                                            )
                                        }
                                    } catch (_: Exception) {
                                        error = "تعذر الحصول على رابط بث صالح لهذه القناة."
                                    } finally {
                                        loading = false
                                    }
                                }
                            }.padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = Color(0xFF20384A), shape = CircleShape, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.LiveTv, null, tint = YacineMint)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(channel.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.PlayArrow, "تشغيل", tint = YacineMint, modifier = Modifier.size(30.dp))
                    }
                }
                if (channels.isEmpty()) item {
                    Text("لا توجد قنوات في هذا التصنيف.", color = YacineMuted, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

private fun yacineGet(path: String): JSONObject {
    val connection = URL("$YACINE_API$path").openConnection() as HttpURLConnection
    connection.connectTimeout = 15000
    connection.readTimeout = 20000
    connection.requestMethod = "GET"
    return try {
        if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
        JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }
}

private fun yacineDataArray(root: JSONObject): JSONArray {
    val data = root.opt("data")
    return when (data) {
        is JSONArray -> data
        is JSONObject -> data.optJSONArray("items") ?: JSONArray()
        else -> root.optJSONArray("items") ?: JSONArray()
    }
}

private fun fetchYacineCategories(): List<YacineCategory> {
    val root = yacineGet("/api/yacine/categories")
    val array = yacineDataArray(root)
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        YacineCategory(
            item.opt("id").toString().takeUnless { it == "null" }.orEmpty(),
            item.optString("name", item.optString("title", "تصنيف"))
        )
    }.filter { it.id.isNotBlank() }
}

private fun fetchYacineChannels(categoryId: String): List<YacineChannel> {
    val id = Uri.encode(categoryId)
    val root = yacineGet("/api/yacine/categories/$id/channels")
    val array = yacineDataArray(root)
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        YacineChannel(
            item.opt("id").toString().takeUnless { it == "null" }.orEmpty(),
            item.optString("name", item.optString("title", "قناة"))
        )
    }.filter { it.id.isNotBlank() }
}

private fun findHlsUrl(value: Any?): String? {
    when (value) {
        is JSONObject -> {
            val keys = listOf("url", "stream_url", "m3u8", "link")
            for (key in keys) {
                val candidate = value.optString(key, "")
                if (candidate.startsWith("https://") && candidate.contains(".m3u8", ignoreCase = true)) return candidate
            }
            val iterator = value.keys()
            while (iterator.hasNext()) {
                findHlsUrl(value.opt(iterator.next()))?.let { return it }
            }
        }
        is JSONArray -> {
            for (i in 0 until value.length()) findHlsUrl(value.opt(i))?.let { return it }
        }
    }
    return null
}

private fun fetchYacineStream(channelId: String): String {
    val id = Uri.encode(channelId)
    val root = yacineGet("/api/yacine/channel/$id")
    return findHlsUrl(root) ?: error("No HTTPS HLS stream in provider response")
}

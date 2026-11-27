package com.jarvis.news.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.news.feed.FeedCatalog
import com.jarvis.news.filter.NewsFilter
import com.jarvis.news.model.NewsItem
import com.jarvis.news.store.DayStore
import kotlinx.coroutines.launch
import java.io.File

private val Paper = Color(0xFFF2F2F7)
private val Ink = Color(0xFF1B3A4B)
private val Secondary = Color(0xFF8E8E93)
private val Hairline = Color(0x1F000000)

private val variantLabels = mapOf(
    "world" to "世界",
    "tech" to "科技",
    "finance" to "财经",
    "commodity" to "商品",
    "happy" to "建设性",
    "energy" to "能源",
)

private val variantNotes = mapOf(
    "world" to "政治与局势",
    "tech" to "技术与科学",
    "finance" to "市场与政策",
    "commodity" to "黄金与大宗",
    "happy" to "停火与合作",
    "energy" to "石油与能源",
)

private val coverColors = mapOf(
    "world" to Color(0xFF1B3A4B),
    "tech" to Color(0xFF243044),
    "finance" to Color(0xFF1E4D5A),
    "commodity" to Color(0xFF3E4A3A),
    "happy" to Color(0xFF4A4038),
    "energy" to Color(0xFF2C3E50),
)

private val layerLabels = mapOf(
    "news_politics" to "政治",
    "news_economics" to "经济",
    "news_technology" to "科技",
    "news_science" to "科学",
    "military" to "军事",
    "economic" to "经济压力",
    "disaster" to "灾害",
    "escalation" to "升级",
    "finance_exchanges" to "市场",
    "finance_commodities" to "商品",
    "finance_crypto" to "加密",
    "happy" to "建设性",
    "energy" to "能源",
)

private val categoryLabels = mapOf(
    "politics" to "政治",
    "economics" to "经济",
    "technology" to "科技",
    "science" to "科学",
    "markets" to "市场",
    "us-political" to "美国政策",
    "china-policy" to "中国政策",
    "crypto" to "加密",
    "gold" to "黄金",
    "oil" to "石油",
)

@Composable
fun NewsScreen() {
    val context = LocalContext.current
    val vm = remember {
        val feeds = context.assets.open("feeds.json").bufferedReader().use { it.readText() }
        NewsViewModel(DayStore(File(context.filesDir, "news")), FeedCatalog.parse(feeds))
    }
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("shelf") }
    var section by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.ensureToday() }

    Scaffold(
        containerColor = Paper,
        bottomBar = {
            if (section == null) {
                ShelfBar(
                    tab = tab,
                    onSelect = { next ->
                        tab = next
                        section = null
                    },
                )
            }
        },
    ) { padding ->
        when {
            section != null -> StoryPage(
                vm = vm,
                variant = section!!,
                modifier = Modifier.padding(padding),
                onBack = { section = null },
                onLookback = { days -> scope.launch { vm.selectLookback(days) } },
                onToggle = { layer -> scope.launch { vm.toggleLayer(layer) } },
            )
            tab == "fetch" -> FetchPage(
                vm = vm,
                modifier = Modifier.padding(padding),
                onRefresh = { scope.launch { vm.refresh() } },
            )
            else -> ShelfPage(
                vm = vm,
                modifier = Modifier.padding(padding),
                onOpen = { id ->
                    section = id
                    scope.launch { vm.selectVariant(id) }
                },
            )
        }
    }
}

@Composable
private fun ShelfPage(vm: NewsViewModel, modifier: Modifier, onOpen: (String) -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text(
            "简报",
            modifier = Modifier.padding(top = 28.dp),
            color = Color.Black,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
        )
        Text(
            "按分类翻看今天留下的条目",
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
            color = Secondary,
            fontSize = 15.sp,
        )
        NewsFilter.variants.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { id ->
                    Cover(id, vm.counts?.get(id), Modifier.weight(1f)) { onOpen(id) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Cover(id: String, count: Int?, modifier: Modifier, onOpen: () -> Unit) {
    Column(modifier.padding(bottom = 18.dp).clickable(onClick = onOpen)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.78f)
                .shadow(8.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(coverColors[id] ?: Ink),
            contentAlignment = Alignment.BottomStart,
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    variantLabels[id] ?: id,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    variantNotes[id].orEmpty(),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                )
            }
        }
        Text(
            if (count == null) " " else "$count 条",
            modifier = Modifier.padding(top = 8.dp, start = 2.dp),
            color = Secondary,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun StoryPage(
    vm: NewsViewModel,
    variant: String,
    modifier: Modifier,
    onBack: () -> Unit,
    onLookback: (Int) -> Unit,
    onToggle: (String) -> Unit,
) {
    val context = LocalContext.current
    Column(modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Ink)
            }
            Text(variantLabels[variant] ?: variant, color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        DayControl(vm.lookback, onLookback, Modifier.padding(horizontal = 16.dp))
        TopicRow(variant, vm.enabled, onToggle, Modifier.padding(top = 12.dp, bottom = 4.dp))
        if (vm.items.isEmpty()) {
            val expected = vm.counts?.get(variant) ?: 0
            Text(
                when {
                    vm.loading || expected > 0 -> "正在打开…"
                    else -> "这个分类没有条目"
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                color = Secondary,
                fontSize = 15.sp,
            )
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(vm.items, key = { "${it.url}|${it.title}" }) { item ->
                StoryRow(item) {
                    if (!isHttpUrl(item.url)) return@StoryRow
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                    runCatching { context.startActivity(intent) }
                }
            }
        }
    }
}

@Composable
private fun DayControl(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFE5E5EA))
            .padding(2.dp),
    ) {
        listOf(1 to "今天", 2 to "2 天", 5 to "5 天", 7 to "7 天").forEach { (days, label) ->
            val on = selected == days
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { onSelect(days) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = Color.Black, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun TopicRow(variant: String, enabled: Set<String>, onToggle: (String) -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        NewsFilter.layersFor(variant).forEach { layer ->
            val on = layer in enabled
            Text(
                layerLabels[layer] ?: layer,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) Ink else Color.White)
                    .clickable { onToggle(layer) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = if (on) Color.White else Ink,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun StoryRow(item: NewsItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(item.title, color = Color(0xFF1C1C1E), fontSize = 17.sp, lineHeight = 22.sp)
        val meta = buildString {
            append(item.sources.joinToString(" · "))
            if (item.published.isNotBlank()) {
                append("  ·  ")
                append(item.published)
            }
        }
        Text(meta, modifier = Modifier.padding(top = 4.dp), color = Secondary, fontSize = 13.sp)
    }
}

@Composable
private fun FetchPage(vm: NewsViewModel, modifier: Modifier, onRefresh: () -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text(
            "拉取",
            modifier = Modifier.padding(top = 28.dp),
            color = Color.Black,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
        )
        Text(
            "从各新闻源更新今天的条目。手机网络到不了的源会跳过，已经留下的内容还在。",
            modifier = Modifier.padding(top = 8.dp, bottom = 22.dp),
            color = Secondary,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        )
        Button(
            onClick = onRefresh,
            enabled = !vm.loading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White),
        ) {
            Text(if (vm.loading) "正在拉取…" else "开始拉取", fontSize = 17.sp)
        }
        Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("留下", if (vm.counts == null) "—" else "${vm.total}", Modifier.weight(1f))
            StatCard("没连上", if (vm.loading) "…" else "${vm.failures.size}", Modifier.weight(1f))
        }
        Text(
            "共 ${vm.sourceCount} 个源",
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
            color = Secondary,
            fontSize = 13.sp,
        )
        if (!vm.loading && vm.failures.isNotEmpty()) {
            Text("这些源这次没有返回内容", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif)
            vm.failures.forEach { id ->
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(sourceLabel(vm, id), color = Color(0xFF1C1C1E), fontSize = 16.sp)
                    val note = vm.notes[id]
                    if (!note.isNullOrBlank()) {
                        Text(noteInChinese(note), modifier = Modifier.padding(top = 2.dp), color = Secondary, fontSize = 13.sp)
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(Hairline))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(label, color = Secondary, fontSize = 13.sp)
        Text(value, color = Color.Black, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif)
    }
}

@Composable
private fun ShelfBar(tab: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Hairline))
        Row(Modifier.fillMaxWidth().height(52.dp)) {
            BarItem("书架", tab == "shelf", Modifier.weight(1f)) { onSelect("shelf") }
            BarItem("拉取", tab == "fetch", Modifier.weight(1f)) { onSelect("fetch") }
        }
    }
}

@Composable
private fun BarItem(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            label,
            color = if (selected) Ink else Secondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private fun sourceLabel(vm: NewsViewModel, id: String): String {
    val feed = vm.feedOrNull(id) ?: return id
    val kind = categoryLabels[feed.category] ?: feed.category
    return "${feed.display} · $kind"
}

private fun noteInChinese(note: String): String {
    val lower = note.lowercase()
    return when {
        "403" in note || "401" in note -> "对方拒绝了这次访问"
        "timeout" in lower || "timed out" in lower -> "连接超时"
        "unable to resolve" in lower || "unknownhost" in lower -> "域名没有解析开"
        "cleartext" in lower -> "这个地址不允许明文访问"
        "failed to connect" in lower || "connection refused" in lower || "unreachable" in lower -> "网络没有连上"
        else -> note
    }
}

internal fun isHttpUrl(url: String): Boolean {
    val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
    return scheme == "http" || scheme == "https"
}

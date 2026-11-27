package com.jarvis.wardrobe

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun WardrobeScreen(model: WardrobeViewModel = viewModel()) {
    val ui by model.ui.collectAsStateWithLifecycle()
    val addPhotos = rememberLauncherForActivityResult(PickMultipleVisualMedia(20)) { model.addPhotos(it) }
    val attachTo = remember { mutableStateOf<String?>(null) }
    val attachPhotos = rememberLauncherForActivityResult(PickMultipleVisualMedia(12)) { uris ->
        attachTo.value?.let { model.attachPhotos(it, uris) }
    }
    val pickRequest = PickVisualMediaRequest(PickVisualMedia.ImageOnly)
    val showBar = ui.screen is Screen.Today || ui.screen is Screen.Closet
    Box(Modifier.fillMaxSize().paperSurface()) {
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBar) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 6.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    BottomMark("今天", ui.screen is Screen.Today) { model.open(Screen.Today) }
                    BottomMark("衣橱", ui.screen is Screen.Closet) { model.open(Screen.Closet) }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            when (val screen = ui.screen) {
                Screen.Today -> TodayPage(ui, model) { addPhotos.launch(pickRequest) }
                Screen.Closet -> ClosetPage(ui, model, { addPhotos.launch(pickRequest) }) { model.open(Screen.Item(it)) }
                is Screen.Item -> ItemPage(
                    ui = ui,
                    item = ui.items.find { it.id == screen.id },
                    model = model,
                    onAttach = {
                        attachTo.value = screen.id
                        attachPhotos.launch(pickRequest)
                    },
                )
                is Screen.Outfit -> OutfitPage(ui, screen.index, model)
                Screen.Settings -> SettingsPage(ui, model)
                Screen.Taste -> TastePage(ui, model)
            }
        }
    }
    }
}

@Composable
private fun BottomMark(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick).padding(horizontal = 28.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label,
            color = if (selected) Ink else InkSoft,
            fontFamily = if (selected) SongFont else FontFamily.SansSerif,
            fontSize = if (selected) 18.sp else 14.sp,
        )
        Box(
            Modifier.padding(top = 4.dp).width(if (selected) 22.dp else 0.dp).height(1.dp).background(Ink),
        )
    }
}

@Composable
private fun TodayPage(ui: WardrobeUi, model: WardrobeViewModel, onAdd: () -> Unit) {
    var pickingMatch by remember { mutableStateOf(false) }
    var pickingReview by remember { mutableStateOf(false) }
    var reviewTaste by remember { mutableStateOf<StyleSetting?>(null) }
    val reviewPhotos = rememberLauncherForActivityResult(PickMultipleVisualMedia(8)) { uris ->
        model.reviewOutfit(uris, reviewTaste)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column {
                Text("TODAY", color = InkSoft, fontFamily = SansFont, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 3.sp)
                Text(ui.season.phrase(), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "衣品",
                    color = Ink,
                    fontFamily = SongFont,
                    fontSize = 16.sp,
                    modifier = Modifier.clickable { model.open(Screen.Taste) }.padding(bottom = 6.dp, end = 16.dp),
                )
                Text(
                    "设定",
                    color = Ink,
                    fontFamily = SongFont,
                    fontSize = 16.sp,
                    modifier = Modifier.clickable { model.open(Screen.Settings) }.padding(bottom = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.16f)))
        ChoiceRow(Season.entries.map { it.label() to it }, ui.season) { model.setSeason(it) }
        Spacer(Modifier.height(18.dp))
        val pending = ui.items.count { !it.confirmed }
        if (pending > 0) {
            Text("还有 $pending 件没确认，不参加搭配。", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
        }
        val confirmed = ui.items.filter { it.confirmed && it.category != Category.OTHER && it.category != Category.DRESS }
        when {
            confirmed.isEmpty() -> {
                Text("先把衣服放进衣橱，看过颜色再确认。", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                InkButton("添加照片", onAdd)
            }
            else -> {
                InkButton("匹配建议") { pickingMatch = true }
                InkButton("评价") { pickingReview = true }
                if (pickingReview) {
                    ReviewDialog(
                        onPick = { taste ->
                            pickingReview = false
                            reviewTaste = taste
                            reviewPhotos.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                        },
                        onClose = { pickingReview = false },
                    )
                }
                if (pickingMatch) {
                    MatchDialog(confirmed, { ids, taste ->
                        pickingMatch = false
                        model.askMatch(ids, taste)
                    }) { pickingMatch = false }
                }
                val asked = ui.askedIds.mapNotNull { id -> ui.items.find { it.id == id } }
                if (asked.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        asked.forEach { piece ->
                            Column(Modifier.width(88.dp)) {
                                GarmentPhoto(
                                    piece.photoPaths.firstOrNull(),
                                    Modifier.fillMaxWidth().height(110.dp).background(PaperRaised),
                                )
                                Text(
                                    "${piece.kindLabel()} ${piece.colors.first().name}",
                                    color = Ink,
                                    fontFamily = SongFont,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                ui.suggestion?.let { text ->
                    Text(text, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                }
                val suggested = ui.suggestedIds.mapNotNull { id -> ui.items.find { it.id == id } }
                if (suggested.isNotEmpty()) {
                    Text("配上", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        suggested.forEach { piece ->
                            Column(Modifier.width(88.dp)) {
                                GarmentPhoto(
                                    piece.photoPaths.firstOrNull(),
                                    Modifier.fillMaxWidth().height(110.dp).background(PaperRaised),
                                )
                                Text(
                                    "${piece.kindLabel()} ${piece.colors.first().name}",
                                    color = Ink,
                                    fontFamily = SongFont,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        StatusLine(ui.status)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ReviewDialog(onPick: (StyleSetting?) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        var taste by remember { mutableStateOf<StyleSetting?>(null) }
        Column(Modifier.fillMaxWidth().background(Paper).border(1.dp, Ink).padding(22.dp)) {
            Text("评价穿搭", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "从相册选一张或多张。衣品可以不选。",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            )
            ChoiceRow(
                listOf(
                    "不选" to null,
                    StyleSetting.YOUTHFUL.label() to StyleSetting.YOUTHFUL,
                    StyleSetting.COLOR_SAFE.label() to StyleSetting.COLOR_SAFE,
                ),
                taste,
            ) { taste = it }
            InkButton("从相册选择") { onPick(taste) }
            Text(
                "取消",
                color = Ink,
                fontFamily = SongFont,
                fontSize = 15.sp,
                modifier = Modifier.clickable(onClick = onClose).padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun MatchDialog(
    items: List<Garment>,
    onSend: (List<String>, StyleSetting?) -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var filter by remember { mutableStateOf("全部") }
        var selected by remember { mutableStateOf(setOf<String>()) }
        var taste by remember { mutableStateOf<StyleSetting?>(null) }
        var hint by remember { mutableStateOf<String?>(null) }
        val shown = items.filter { shelfAccepts(filter, it) }
        Column(Modifier.fillMaxSize().paperSurface().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("今天穿这些", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
                TextButton(onClick = onClose) { Text("取消") }
            }
            Text(
                "点今天要穿的。只点几件，就当成必穿，再从衣橱里配其余的。",
                modifier = Modifier.padding(horizontal = 22.dp),
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            )
            ChoiceRow(
                listOf("不选" to null, StyleSetting.YOUTHFUL.label() to StyleSetting.YOUTHFUL, StyleSetting.COLOR_SAFE.label() to StyleSetting.COLOR_SAFE),
                taste,
            ) { taste = it }
            hint?.let {
                Text(it, color = Seal, fontFamily = SongFont, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 22.dp))
            }
            ShelfRow(filter) { filter = it }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(shown, key = { it.id }) { item ->
                    val on = item.id in selected
                    Column(Modifier.clickable {
                        selected = if (on) {
                            hint = null
                            selected - item.id
                        } else if (selected.size >= 8) {
                            hint = "一次最多八件。"
                            selected
                        } else {
                            hint = null
                            selected + item.id
                        }
                    }) {
                        GarmentPhoto(
                            item.photoPaths.firstOrNull(),
                            Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .background(PaperRaised)
                                .border(if (on) 3.dp else 0.dp, if (on) Seal else Color.Transparent),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (on) "已选" else item.kindLabel(),
                            color = if (on) Seal else Ink,
                            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                        )
                        Text(item.colors.first().name, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Column(Modifier.padding(horizontal = 22.dp)) {
                InkButton("发给模型") {
                    if (selected.isEmpty()) hint = "先选一件衣服。"
                    else onSend(selected.toList(), taste)
                }
            }
        }
    }
}

@Composable
private fun OutfitCard(items: List<Garment>, advice: OutfitAdvice, onClick: () -> Unit) {
    val pieces = advice.pieceIds.mapNotNull { id -> items.find { it.id == id } }
    Column(
        Modifier.fillMaxWidth().border(1.dp, Ink.copy(alpha = 0.18f)).clickable(onClick = onClick).padding(16.dp),
    ) {
        Stamp(advice.colorPassed, "颜色")
        Spacer(Modifier.height(12.dp))
        pieces.forEach { piece ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                ColorSwatch(piece.colors.first().hex)
                Spacer(Modifier.width(10.dp))
                Text("${piece.kindLabel()}  ${piece.colors.first().name}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            }
        }
        if (advice.wear.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(advice.wear, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
        }
        val colorLines = advice.lines.filter { it.startsWith("颜色") }
        if (colorLines.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            colorLines.forEach { line ->
                Text(line, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp))
            }
        }
    }
}

@Composable
private fun ClosetPage(ui: WardrobeUi, model: WardrobeViewModel, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    var filter by remember { mutableStateOf("全部") }
    var zoomPath by remember { mutableStateOf<String?>(null) }
    val shown = ui.items.filter { shelfAccepts(filter, it) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text("衣橱", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
            Text(
                "添加照片",
                color = Ink,
                fontFamily = SongFont,
                fontSize = 15.sp,
                modifier = Modifier.clickable(onClick = onAdd).padding(bottom = 4.dp),
            )
        }
        ShelfRow(filter) { filter = it }
        Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp).height(1.dp).background(Ink.copy(alpha = 0.12f)))
        if (shown.isEmpty()) {
            Text(
                "一张照片先当成一件。同一件可以再补几张。",
                modifier = Modifier.padding(22.dp),
                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(shown, key = { it.id }) { item ->
                    Column {
                        Box {
                            GarmentPhoto(
                                item.photoPaths.firstOrNull(),
                                Modifier.fillMaxWidth().height(132.dp).background(PaperRaised).clickable { onOpen(item.id) },
                            )
                            if (item.photoPaths.firstOrNull() != null) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(26.dp)
                                        .background(Paper.copy(alpha = 0.92f))
                                        .clickable { zoomPath = item.photoPaths.first() },
                                    contentAlignment = Alignment.Center,
                                ) { LoupeMark() }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(item.kindLabel(), color = Ink, fontFamily = SongFont, fontSize = 13.sp)
                        Text(
                            if (item.confirmed) item.colors.first().name else "待确认",
                            color = if (item.confirmed) InkSoft else Seal,
                            fontFamily = SongFont,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
    zoomPath?.let { path ->
        PhotoZoom(path) { zoomPath = null }
    }
}

private val shelfLabels = listOf("全部", "内衣", "短袖", "T恤", "衬衫", "卫衣", "毛衣", "牛仔", "休闲", "外套", "帽子", "鞋")

private fun shelfAccepts(label: String, item: Garment): Boolean = when (label) {
    "全部" -> true
    "内衣" -> item.category == Category.TOP && item.topKind == TopKind.UNDER
    "短袖" -> item.category == Category.TOP && item.topKind == TopKind.SHORT
    "T恤" -> item.category == Category.TOP && item.topKind == TopKind.TEE
    "衬衫" -> item.category == Category.TOP && item.topKind == TopKind.SHIRT
    "卫衣" -> item.category == Category.TOP && item.topKind == TopKind.HOODIE
    "毛衣" -> item.category == Category.TOP && item.topKind == TopKind.SWEATER
    "牛仔" -> item.category == Category.BOTTOM && item.bottomKind == BottomKind.JEANS
    "休闲" -> item.category == Category.BOTTOM && item.bottomKind == BottomKind.CASUAL
    "外套" -> item.category == Category.OUTER
    "帽子" -> item.category == Category.HAT
    "鞋" -> item.category == Category.SHOES
    else -> true
}

@Composable
private fun ShelfRow(selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        shelfLabels.forEach { label ->
            val on = label == selected
            Column(Modifier.clickable { onSelect(label) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, color = if (on) Ink else InkSoft, fontFamily = SongFont, fontSize = 15.sp)
                Box(Modifier.padding(top = 5.dp).height(1.dp).width(if (on) 18.dp else 0.dp).background(Ink))
            }
        }
    }
}

@Composable
private fun LoupeMark() {
    Canvas(Modifier.size(14.dp)) {
        val radius = size.minDimension * 0.28f
        val center = Offset(size.width * 0.38f, size.height * 0.38f)
        drawCircle(color = Ink, radius = radius, center = center, style = Stroke(width = 1.4.dp.toPx()))
        drawLine(
            color = Ink,
            start = Offset(center.x + radius * 0.7f, center.y + radius * 0.7f),
            end = Offset(size.width * 0.92f, size.height * 0.92f),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun PhotoZoom(path: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().paperSurface().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("原图", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
                Text(
                    "关闭",
                    color = Ink,
                    fontFamily = SongFont,
                    fontSize = 16.sp,
                    modifier = Modifier.clickable(onClick = onClose),
                )
            }
            GarmentPhoto(path, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun ItemPage(ui: WardrobeUi, item: Garment?, model: WardrobeViewModel, onAttach: () -> Unit) {
    if (item == null) {
        Text("这件衣服不在了。", modifier = Modifier.padding(22.dp))
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        TextButton(onClick = { model.back() }) { Text("返回衣橱") }
        GarmentPhoto(item.photoPaths.firstOrNull(), Modifier.fillMaxWidth().height(320.dp))
        if (item.photoPaths.size > 1) {
            Text("点一张，把它当作主色来源。", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item.photoPaths.forEach { path ->
                    GarmentPhoto(
                        path,
                        Modifier.size(72.dp).clickable {
                            model.updateItem(item.id) { piece ->
                                piece.copy(photoPaths = listOf(path) + piece.photoPaths.filterNot { it == path })
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(if (item.confirmed) "已确认" else "还没确认", style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        ChoiceRow((wearableCategories() + Category.OTHER).map { it.label() to it }, item.category) { category ->
            val band = if (item.tempTouched) item.tempMin to item.tempMax else defaultBand(category)
            model.updateItem(item.id) {
                it.copy(
                    category = category,
                    tempMin = band.first,
                    tempMax = band.second,
                    topKind = if (category == Category.TOP) it.topKind else null,
                    bottomKind = if (category == Category.BOTTOM) it.bottomKind else null,
                )
            }
        }
        if (item.category == Category.TOP) {
            Text("细类", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            ChoiceRow(TopKind.entries.map { it.label() to it as TopKind? }, item.topKind) { kind ->
                if (kind != null) model.updateItem(item.id) { it.copy(topKind = kind) }
            }
        }
        if (item.category == Category.BOTTOM) {
            Text("细类", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            ChoiceRow(BottomKind.entries.map { it.label() to it as BottomKind? }, item.bottomKind) { kind ->
                if (kind != null) model.updateItem(item.id) { it.copy(bottomKind = kind) }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = plainDescription(item.description),
            onValueChange = { text ->
                model.updateItem(item.id, keepConfirmed = true) { piece ->
                    piece.copy(description = text).withFactsFromDescription()
                }
            },
            label = { Text("描述，自己写") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
        )
        Spacer(Modifier.height(12.dp))
        InkButton("让模型写描述") { model.describe(item.id) }
        TextButton(onClick = onAttach) { Text("给这一件再补照片") }
        InkButton(if (item.confirmed) "已确认" else "确认后参加搭配") { model.confirm(item.id) }
        TextButton(onClick = { model.delete(item.id) }) { Text("删除", color = Seal) }
        StatusLine(ui.status)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun OutfitPage(ui: WardrobeUi, index: Int, model: WardrobeViewModel) {
    val advice = ui.pick?.outfits?.getOrNull(index)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        TextButton(onClick = { model.back() }) { Text("返回今天") }
        if (advice == null) {
            Text("这套已经不在了。")
            return
        }
        ui.suggestion?.let { splitOutfitNotes(it)[index] }?.let { note ->
            Text(note, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(12.dp))
        }
        val pieces = advice.pieceIds.mapNotNull { id -> ui.items.find { it.id == id } }
        pieces.forEach { piece ->
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                GarmentPhoto(piece.photoPaths.firstOrNull(), Modifier.height(180.dp).fillMaxWidth())
                Text("${piece.kindLabel()} · ${piece.colors.first().name}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                if (piece.description.isNotBlank()) {
                    Text(plainDescription(piece.description), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Stamp(advice.colorPassed, "颜色")
        Spacer(Modifier.height(12.dp))
        advice.lines.forEach { line ->
            Text(line, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
        }
        InkButton("用原图再核对") { model.checkOutfit(index) }
        ui.checkText?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
        }
        StatusLine(ui.status)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun TastePage(ui: WardrobeUi, model: WardrobeViewModel) {
    var youthful by remember(ui.youthfulPrompt) { mutableStateOf(ui.youthfulPrompt) }
    var colorSafe by remember(ui.colorSafePrompt) { mutableStateOf(ui.colorSafePrompt) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        TextButton(onClick = { model.back() }) { Text("返回") }
        Text("衣品", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = Ink)
        Text(
            "匹配建议会把设定里的档案，和今天选中的这一段，一起作为系统提示发给模型。颜色过不过仍按固定规则。",
            color = InkSoft,
            fontFamily = SongFont,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
        SectionLabel("显年轻")
        OutlinedTextField(
            youthful,
            { youthful = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 8,
            colors = fieldColors(),
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
        )
        SectionLabel("只保颜色不错")
        OutlinedTextField(
            colorSafe,
            { colorSafe = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 8,
            colors = fieldColors(),
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        InkButton("保存衣品") { model.saveTaste(youthful, colorSafe) }
        Text(
            "恢复默认",
            color = Ink,
            fontFamily = SongFont,
            fontSize = 16.sp,
            modifier = Modifier.clickable { model.resetTaste() }.padding(vertical = 8.dp),
        )
        StatusLine(ui.status)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ProfileFields(ui: WardrobeUi, model: WardrobeViewModel) {
    var height by remember(ui.profile.heightCm) { mutableStateOf(ui.profile.heightCm.toString()) }
    var weight by remember(ui.profile.weightJin) { mutableStateOf(ui.profile.weightJin.toString()) }
    var male by remember(ui.profile.male) { mutableStateOf(ui.profile.male) }
    SectionLabel("档案", "默认是 170 厘米、107 斤、男性。匹配建议会带上这段。")
    ChoiceRow(listOf("男" to true, "女" to false), male) { male = it }
    OutlinedTextField(
        height,
        { height = it },
        label = { Text("身高，厘米") },
        modifier = Modifier.fillMaxWidth(),
        colors = fieldColors(),
    )
    OutlinedTextField(
        weight,
        { weight = it },
        label = { Text("体重，斤") },
        modifier = Modifier.fillMaxWidth(),
        colors = fieldColors(),
    )
    InkButton("保存档案") { model.saveProfile(height, weight, male) }
}

@Composable
private fun SettingsPage(ui: WardrobeUi, model: WardrobeViewModel) {
    var deepseek by remember(ui.deepseekKey) { mutableStateOf(ui.deepseekKey) }
    var mimo by remember(ui.mimoKey) { mutableStateOf(ui.mimoKey) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        TextButton(onClick = { model.back() }) { Text("返回") }
        Text("设定", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = Ink)
        ProfileFields(ui, model)
        SectionLabel("冷暖", "不填就不评脸")
        ChoiceRow(Undertone.entries.map { it.label() to it }, ui.undertone) { model.setUndertone(it) }
        SectionLabel("看图用哪一家")
        ChoiceRow(Provider.entries.map { it.label to it }, ui.provider) { model.setProvider(it) }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            deepseek,
            { deepseek = it },
            label = { Text("DeepSeek 密钥") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors(),
        )
        OutlinedTextField(
            mimo,
            { mimo = it },
            label = { Text("MiMo 密钥") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors(),
        )
        Spacer(Modifier.height(16.dp))
        InkButton("保存密钥") { model.saveKeys(deepseek, mimo) }
        Text("照片和密钥都留在这台手机上。搭配用你确认过的颜色，不让模型改口。", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
        StatusLine(ui.status)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SectionLabel(title: String, note: String? = null) {
    Column(Modifier.padding(top = 22.dp, bottom = 8.dp)) {
        Text(title, color = Ink, fontFamily = SongFont, fontSize = 22.sp)
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.14f)))
        if (note != null) {
            Text(note, color = InkSoft, fontFamily = SongFont, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun <T> ChoiceRow(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (label, value) ->
            val on = value == selected
            Text(
                text = label,
                color = if (on) Paper else Ink,
                fontFamily = SongFont,
                fontSize = 15.sp,
                modifier = Modifier
                    .background(if (on) Ink else Color.Transparent)
                    .border(1.dp, if (on) Ink else Ink.copy(alpha = 0.35f))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Seal,
    unfocusedBorderColor = Ink.copy(alpha = 0.28f),
    focusedLabelColor = Seal,
    unfocusedLabelColor = InkSoft,
    cursorColor = Seal,
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
)

@Composable
private fun Stamp(ok: Boolean, label: String) {
    Text(
        text = if (ok) "$label 过" else "$label 不过",
        color = if (ok) Moss else Seal,
        fontFamily = SongFont,
        fontSize = 14.sp,
        modifier = Modifier.border(1.dp, if (ok) Moss else Seal).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun ColorSwatch(hex: String, edge: androidx.compose.ui.unit.Dp = 18.dp) {
    val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(InkSoft)
    Box(Modifier.size(edge).background(color).border(1.dp, Ink.copy(alpha = 0.3f)))
}

@Composable
private fun GarmentPhoto(path: String?, modifier: Modifier) {
    val bitmap = remember(path) { path?.let { decodeScaled(it, 900) } }
    if (bitmap == null) {
        Box(modifier.background(PaperRaised), contentAlignment = Alignment.Center) {
            Text("没有照片", color = InkSoft)
        }
    } else {
        Image(bitmap.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    }
}

@Composable
private fun InkButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(1.dp, Ink)
            .padding(4.dp)
            .border(1.dp, Ink)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Ink, fontFamily = SongFont, fontSize = 18.sp)
    }
}

@Composable
private fun StatusLine(status: String?) {
    if (!status.isNullOrBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(status, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
    }
}

package com.jarvis.wardrobe

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Today : Screen
    data object Closet : Screen
    data class Item(val id: String) : Screen
    data class Outfit(val index: Int) : Screen
    data object Settings : Screen
    data object Taste : Screen
}

data class WardrobeUi(
    val items: List<Garment> = emptyList(),
    val season: Season = currentSeason(),
    val city: String = "上海",
    val comfort: ComfortBias = ComfortBias.NEUTRAL,
    val undertone: Undertone = Undertone.UNSET,
    val setting: StyleSetting = StyleSetting.YOUTHFUL,
    val youthfulPrompt: String = TastePrompt.YOUTHFUL,
    val colorSafePrompt: String = TastePrompt.COLOR_SAFE,
    val profile: Profile = Profile(),
    val suggestion: String? = null,
    val provider: Provider = Provider.DEEPSEEK,
    val deepseekKey: String = "",
    val mimoKey: String = "",
    val forecast: Forecast? = null,
    val weatherError: String? = null,
    val weatherLoading: Boolean = false,
    val pick: PickResult? = null,
    val requiredIds: Set<String> = emptySet(),
    val askedIds: List<String> = emptyList(),
    val suggestedIds: List<String> = emptyList(),
    val requestId: Long = 0,
    val status: String? = null,
    val checkText: String? = null,
    val screen: Screen = Screen.Today,
)

class WardrobeViewModel(app: Application) : AndroidViewModel(app) {
    private val store = WardrobeStore(app)
    private val prefs = app.getSharedPreferences("wardrobe", Application.MODE_PRIVATE)
    private val _ui = MutableStateFlow(WardrobeUi())
    val ui: StateFlow<WardrobeUi> = _ui

    init {
        val loaded = store.load()
        store.save(loaded)
        _ui.update {
            it.copy(
                items = loaded,
                season = enumPref("season", currentSeason()),
                city = prefs.getString("city", "上海") ?: "上海",
                comfort = enumPref("comfort", ComfortBias.NEUTRAL),
                undertone = enumPref("undertone", Undertone.UNSET),
                setting = enumPref("setting", StyleSetting.YOUTHFUL),
                youthfulPrompt = prefs.getString("taste_youthful", TastePrompt.YOUTHFUL)?.ifBlank { TastePrompt.YOUTHFUL }
                    ?: TastePrompt.YOUTHFUL,
                colorSafePrompt = storedTaste("taste_color", TastePrompt.COLOR_SAFE, "暖的大亮色和冷的大亮色不要同时占大面积"),
                profile = Profile(
                    heightCm = prefs.getInt("profile_height", 170),
                    weightJin = prefs.getInt("profile_weight", 107),
                    male = prefs.getBoolean("profile_male", true),
                ),
                provider = enumPref("provider", Provider.DEEPSEEK),
                deepseekKey = prefs.getString("deepseek", "") ?: "",
                mimoKey = prefs.getString("mimo", "") ?: "",
            )
        }
    }

    fun setSeason(season: Season) {
        prefs.edit().putString("season", season.name).apply()
        _ui.update { it.copy(season = season, suggestion = null) }
    }

    fun open(screen: Screen) = _ui.update { it.copy(screen = screen, checkText = null, status = null) }

    fun back() = _ui.update {
        it.copy(
            screen = when (it.screen) {
                is Screen.Item -> Screen.Closet
                else -> Screen.Today
            },
            checkText = null,
            status = null,
        )
    }

    fun setSetting(setting: StyleSetting) {
        prefs.edit().putString("setting", setting.name).apply()
        _ui.update { it.copy(setting = setting) }
        invalidatePick()
    }

    fun setComfort(comfort: ComfortBias) {
        prefs.edit().putString("comfort", comfort.name).apply()
        _ui.update { it.copy(comfort = comfort) }
        invalidatePick()
    }

    fun setUndertone(undertone: Undertone) {
        prefs.edit().putString("undertone", undertone.name).apply()
        _ui.update { it.copy(undertone = undertone) }
        invalidatePick()
    }

    fun saveProfile(heightText: String, weightText: String, male: Boolean) {
        val height = heightText.trim().toIntOrNull()?.coerceIn(120, 220) ?: 170
        val weight = weightText.trim().toIntOrNull()?.coerceIn(60, 400) ?: 107
        val profile = Profile(height, weight, male)
        prefs.edit().putInt("profile_height", height).putInt("profile_weight", weight).putBoolean("profile_male", male).apply()
        _ui.update { it.copy(profile = profile, suggestion = null, status = "档案已留在这台手机上") }
    }

    fun saveTaste(youthful: String, colorSafe: String) {
        val young = youthful.trim().ifBlank { TastePrompt.YOUTHFUL }
        val color = colorSafe.trim().ifBlank { TastePrompt.COLOR_SAFE }
        prefs.edit().putString("taste_youthful", young).putString("taste_color", color).apply()
        _ui.update { it.copy(youthfulPrompt = young, colorSafePrompt = color, status = "衣品已留在这台手机上") }
    }

    fun resetTaste() {
        prefs.edit().remove("taste_youthful").remove("taste_color").apply()
        _ui.update {
            it.copy(
                youthfulPrompt = TastePrompt.YOUTHFUL,
                colorSafePrompt = TastePrompt.COLOR_SAFE,
                status = "已恢复默认衣品",
            )
        }
    }

    fun setProvider(provider: Provider) {
        prefs.edit().putString("provider", provider.name).apply()
        _ui.update { it.copy(provider = provider) }
    }

    fun setCity(city: String) = _ui.update { it.copy(city = city) }

    fun saveKeys(deepseek: String, mimo: String) {
        prefs.edit().putString("deepseek", deepseek.trim()).putString("mimo", mimo.trim()).apply()
        _ui.update { it.copy(deepseekKey = deepseek.trim(), mimoKey = mimo.trim(), status = "密钥已留在这台手机上") }
    }

    fun refreshWeather() {
        val city = _ui.value.city.trim().ifBlank { "上海" }
        prefs.edit().putString("city", city).apply()
        _ui.update { it.copy(city = city, weatherLoading = true, weatherError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { WeatherClient.forecast(city) }
            }
            _ui.update {
                result.fold(
                    onSuccess = { forecast -> it.copy(forecast = forecast, weatherLoading = false, weatherError = null) },
                    onFailure = { error -> it.copy(weatherLoading = false, weatherError = weatherMessage(error)) },
                )
            }
            invalidatePick()
        }
    }

    fun toggleRequired(id: String) {
        _ui.update { state ->
            val piece = state.items.find { it.id == id } ?: return@update state
            val next = if (id in state.requiredIds) {
                state.requiredIds - id
            } else {
                val blocked = state.items.filter { other ->
                    other.category == piece.category ||
                        (piece.category == Category.DRESS && (other.category == Category.TOP || other.category == Category.BOTTOM)) ||
                        ((piece.category == Category.TOP || piece.category == Category.BOTTOM) && other.category == Category.DRESS)
                }.map { it.id }.toSet()
                (state.requiredIds - blocked) + id
            }
            state.copy(requiredIds = next, pick = null)
        }
    }

    fun useFeltTemperature(degrees: Int) {
        _ui.update { it.copy(forecast = Forecast.felt(degrees)) }
    }

    fun askMatch(ids: List<String>, taste: StyleSetting?) {
        val state = _ui.value
        val season = state.season
        val chosen = ids.mapNotNull { id -> state.items.find { it.id == id && it.confirmed } }
        if (chosen.isEmpty()) {
            _ui.update { it.copy(status = "先选一件衣服。") }
            return
        }
        val key = apiKey(state)
        if (key.isBlank()) {
            _ui.update { it.copy(status = "先在设定里填写 ${state.provider.label} 密钥，才能把照片发给模型", askedIds = chosen.map { it.id }) }
            return
        }
        val tasteText = when (taste) {
            StyleSetting.YOUTHFUL -> state.youthfulPrompt
            StyleSetting.COLOR_SAFE -> state.colorSafePrompt
            null -> null
        }
        val filled = chosen.map { it.category }.toSet()
        val pool = (chosen + state.items.filter { piece ->
            piece.confirmed && piece.id !in ids && canComplete(piece, filled, season)
        }.take(20)).distinctBy { it.id }
        val markOf = pool.mapIndexed { index, piece -> piece.id to "衣${index + 1}" }.toMap()
        val idOf = markOf.entries.associate { (id, mark) -> mark to id }
        val alternatives = pool.filter { it.id !in ids }.map { piece ->
            "${markOf.getValue(piece.id)} ${garmentBrief(piece)}"
        }
        val requestId = System.nanoTime()
        _ui.update {
            it.copy(
                askedIds = chosen.map { piece -> piece.id },
                suggestedIds = emptyList(),
                requestId = requestId,
                suggestion = null,
                pick = null,
                status = "正在把照片和文字发给模型",
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val photos = mutableListOf<Bitmap>()
                    val lines = chosen.map { piece ->
                        val bitmap = piece.photoPaths.firstOrNull()?.let { decodeScaled(it, 768) }
                        val marked = "${markOf.getValue(piece.id)} ${garmentBrief(piece)}"
                        if (bitmap != null) {
                            photos += bitmap
                            "图${photos.size}：$marked"
                        } else {
                            "没有照片：$marked"
                        }
                    }
                    try {
                        VisionClient.adviseSeen(
                            state.provider,
                            key,
                            systemPrompt(state.profile, tasteText),
                            VisionRequest.matchSeenUser(
                                season,
                                lines,
                                alternatives,
                                tasteText,
                                anchorsOnly = chosen.none { it.category == Category.TOP || it.category == Category.OUTER } ||
                                    chosen.none { it.category == Category.BOTTOM },
                                filled = filled,
                            ),
                            photos,
                        )
                    } finally {
                        photos.forEach { it.recycle() }
                    }
                }
            }
            _ui.update { current ->
                if (current.requestId != requestId) current
                else result.fold(
                    onSuccess = { text ->
                        val (shown, marked) = splitSuggestedIds(text, idOf)
                        val picked = if (marked.isNotEmpty()) {
                            marked
                        } else {
                            pool.filter { piece -> piece.id !in ids && descriptionMentioned(shown, piece) }.map { it.id }
                        }
                        current.copy(
                            suggestion = shown.ifBlank { "模型没有写出建议" },
                            suggestedIds = picked.filter { id ->
                                val piece = pool.find { it.id == id } ?: return@filter false
                                piece.id !in ids && canComplete(piece, filled, season)
                            },
                            status = null,
                        )
                    },
                    onFailure = { error -> current.copy(status = error.message ?: "建议没有写出来") },
                )
            }
        }
    }

    fun suggest() {
        val state = _ui.value
        val forecast = state.forecast
        if (forecast == null) {
            _ui.update { it.copy(status = "天气还没到，搭配先等一下。", pick = null) }
            return
        }
        val pick = OutfitPicker.pick(
            state.items,
            state.setting,
            forecast,
            state.comfort,
            state.undertone,
            requiredIds = state.requiredIds,
        )
        val taste = when (state.setting) {
            StyleSetting.YOUTHFUL -> state.youthfulPrompt
            StyleSetting.COLOR_SAFE -> state.colorSafePrompt
        }
        val system = systemPrompt(state.profile, taste)
        if (pick.outfits.isEmpty()) {
            _ui.update { it.copy(pick = pick, suggestion = null, status = null) }
            return
        }
        val key = apiKey(state)
        if (key.isBlank()) {
            _ui.update { it.copy(pick = pick, suggestion = null, status = "先在设定里填写 ${state.provider.label} 密钥，才能按档案和衣品写建议") }
            return
        }
        val lines = pick.outfits.mapIndexed { index, advice ->
            val pieces = advice.pieceIds.mapNotNull { id -> state.items.find { it.id == id } }
            val must = pieces.filter { it.id in state.requiredIds }
            val mustText = if (must.isEmpty()) {
                ""
            } else {
                "必穿：${must.joinToString("、") { "${it.kindLabel()}，主色 ${it.colors.first().name}" }}。"
            }
            "第${index + 1}套：$mustText${advice.wear}${pieces.joinToString("，") { garmentBrief(it) }}。天气${if (advice.weatherPassed) "过" else "不过"}，颜色${if (advice.colorPassed) "过" else "不过"}。"
        }
        _ui.update { it.copy(pick = pick, suggestion = null, status = "正在按档案和衣品写建议") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { VisionClient.advise(state.provider, key, system, VisionRequest.matchUser(forecast, lines)) }
            }
            _ui.update { current ->
                if (current.setting != state.setting) current
                else result.fold(
                    onSuccess = { text -> current.copy(suggestion = text.ifBlank { "模型没有写出建议" }, status = null) },
                    onFailure = { error -> current.copy(status = error.message ?: "建议没有写出来") },
                )
            }
        }
    }

    fun reviewOutfit(uris: List<Uri>, taste: StyleSetting?) {
        if (uris.isEmpty()) return
        val state = _ui.value
        val key = apiKey(state)
        if (key.isBlank()) {
            _ui.update { it.copy(status = "先在设定里填写 ${state.provider.label} 密钥，才能把照片发给模型") }
            return
        }
        val tasteText = when (taste) {
            StyleSetting.YOUTHFUL -> state.youthfulPrompt
            StyleSetting.COLOR_SAFE -> state.colorSafePrompt
            null -> null
        }
        val requestId = System.nanoTime()
        _ui.update { it.copy(requestId = requestId, askedIds = emptyList(), suggestedIds = emptyList(), suggestion = null, status = "正在看这身穿搭") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val photos = uris.mapNotNull { decodeUri(it) }
                    if (photos.isEmpty()) error("这些照片没有读出来")
                    try {
                        VisionClient.adviseSeen(
                            state.provider,
                            key,
                            systemPrompt(state.profile, tasteText),
                            VisionRequest.reviewUser(state.season, photos.size, tasteText),
                            photos,
                        )
                    } finally {
                        photos.forEach { it.recycle() }
                    }
                }
            }
            _ui.update { current ->
                if (current.requestId != requestId) current
                else result.fold(
                    onSuccess = { text -> current.copy(suggestion = text.ifBlank { "模型没有写出评价" }, status = null) },
                    onFailure = { error -> current.copy(status = error.message ?: "评价没有写出来") },
                )
            }
        }
    }

    private fun canComplete(piece: Garment, filled: Set<Category>, season: Season): Boolean {
        if (piece.category == Category.OTHER || piece.category == Category.DRESS || piece.category == Category.HAT) return false
        if (piece.category in filled) return false
        if (piece.category == Category.OUTER) {
            val cold = season == Season.AUTUMN || season == Season.WINTER
            return cold || Category.TOP !in filled
        }
        return true
    }

    private fun descriptionMentioned(text: String, piece: Garment): Boolean {
        val compact = text.replace("\\s".toRegex(), "")
        val color = piece.colors.firstOrNull()?.name.orEmpty()
        val kind = piece.kindLabel()
        if (color.isNotBlank() && kind.isNotBlank()) {
            val near = Regex(
                "${Regex.escape(color)}.{0,6}${Regex.escape(kind)}|${Regex.escape(kind)}.{0,6}${Regex.escape(color)}",
            )
            if (near.containsMatchIn(compact)) return true
        }
        val desc = plainDescription(piece.description).replace("\\s".toRegex(), "")
        if (desc.length >= 8) {
            for (start in 0..desc.length - 8) {
                if (compact.contains(desc.substring(start, start + 8))) return true
            }
        }
        return false
    }

    private fun decodeUri(uri: Uri): Bitmap? {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 768 || bounds.outHeight / sample > 768) sample *= 2
        return resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _ui.update { it.copy(status = "正在读 ${uris.size} 张照片") }
        viewModelScope.launch {
            val created = withContext(Dispatchers.IO) {
                uris.map { uri -> newGarment(store.copyPhoto(getApplication(), uri)) }
            }
            saveItems(_ui.value.items + created)
            _ui.update { it.copy(status = "已加入 ${created.size} 件，确认后才参加搭配", screen = Screen.Closet) }
        }
    }

    fun attachPhotos(id: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val paths = withContext(Dispatchers.IO) { uris.map { store.copyPhoto(getApplication(), it) } }
            updateItem(id) { it.copy(photoPaths = it.photoPaths + paths, confirmed = false) }
        }
    }

    fun updateItem(id: String, keepConfirmed: Boolean = false, change: (Garment) -> Garment) {
        saveItems(
            _ui.value.items.map { item ->
                if (item.id != id) item
                else if (keepConfirmed) change(item) else change(item).copy(confirmed = false)
            },
        )
    }

    fun confirm(id: String) {
        saveItems(_ui.value.items.map { if (it.id == id) it.copy(confirmed = true) else it })
        _ui.update { it.copy(status = "已确认，可以参加搭配") }
    }

    fun delete(id: String) {
        saveItems(_ui.value.items.filterNot { it.id == id })
        open(Screen.Closet)
    }

    fun describe(id: String) {
        val state = _ui.value
        val item = state.items.find { it.id == id } ?: return
        val key = apiKey(state)
        if (key.isBlank()) {
            _ui.update { it.copy(status = "先在设定里填写 ${state.provider.label} 密钥") }
            return
        }
        _ui.update { it.copy(status = "正在看这件衣服") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bitmaps = item.photoPaths.mapNotNull { decodeScaled(it, 768) }
                    try {
                        VisionClient.describe(state.provider, key, bitmaps)
                    } finally {
                        bitmaps.forEach { it.recycle() }
                    }
                }
            }
            result.fold(
                onSuccess = { draft ->
                    if (draft == null) {
                        _ui.update { it.copy(status = "模型没有返回能用的目录") }
                    } else {
                        saveItems(
                            state.items.map { piece ->
                                if (piece.id != id) piece
                                else {
                                    val filled = VisionParser.applyDraft(piece, draft)
                                    if (piece.description.isNotBlank()) filled.copy(description = piece.description) else filled
                                }
                            },
                        )
                        val kept = state.items.find { it.id == id }?.description?.isNotBlank() == true
                        _ui.update {
                            it.copy(status = if (kept) "描述留着你写的，颜色按描述改了。" else "描述写好了。颜色和怕湿从描述里取。")
                        }
                    }
                },
                onFailure = { error -> _ui.update { it.copy(status = error.message ?: "看图失败") } },
            )
        }
    }

    fun checkOutfit(index: Int) {
        val state = _ui.value
        val advice = state.pick?.outfits?.getOrNull(index) ?: return
        val key = apiKey(state)
        if (key.isBlank()) {
            _ui.update { it.copy(status = "先在设定里填写 ${state.provider.label} 密钥") }
            return
        }
        val pieces = advice.pieceIds.mapNotNull { id -> state.items.find { it.id == id } }
        val confirmed = pieces.joinToString("\n") { garmentBrief(it) }
        _ui.update { it.copy(status = "正在核对入选的照片", checkText = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bitmaps = pieces.mapNotNull { piece -> piece.photoPaths.firstOrNull()?.let { decodeScaled(it, 768) } }
                    try {
                        val taste = when (state.setting) {
                            StyleSetting.YOUTHFUL -> state.youthfulPrompt
                            StyleSetting.COLOR_SAFE -> state.colorSafePrompt
                        }
                        VisionClient.check(state.provider, key, bitmaps, confirmed, systemPrompt(state.profile, taste))
                    } finally {
                        bitmaps.forEach { it.recycle() }
                    }
                }
            }
            result.fold(
                onSuccess = { text -> _ui.update { it.copy(checkText = text.ifBlank { "没有可显示的核对结果" }, status = null) } },
                onFailure = { error -> _ui.update { it.copy(status = error.message ?: "核对失败") } },
            )
        }
    }

    private fun newGarment(path: String): Garment {
        val bitmap = decodeScaled(path)
        val colors = bitmap?.let { Palette.dominant(samplePixels(it), take = 2) }.orEmpty()
        bitmap?.recycle()
        val band = defaultBand(Category.OTHER)
        return Garment(
            id = java.util.UUID.randomUUID().toString(),
            photoPaths = listOf(path),
            category = Category.OTHER,
            colors = colors.ifEmpty { listOf(ColorSample("#8A847C", "灰", Lightness.MID, warm = false, saturated = false)) },
            pattern = Pattern.NONE,
            tempMin = band.first,
            tempMax = band.second,
            fearsWet = false,
            formality = Formality.SMART,
            confirmed = false,
            description = "",
        )
    }

    private fun saveItems(items: List<Garment>) {
        store.save(items)
        _ui.update { it.copy(items = items) }
        invalidatePick()
    }

    private fun invalidatePick() {
        _ui.update { state ->
            val stillThere = state.requiredIds.filter { id ->
                state.items.any { it.id == id && it.confirmed && it.category != Category.OTHER }
            }.toSet()
            state.copy(pick = null, suggestion = null, requiredIds = stillThere)
        }
    }

    private fun apiKey(state: WardrobeUi): String = when (state.provider) {
        Provider.DEEPSEEK -> state.deepseekKey
        Provider.MIMO -> state.mimoKey
    }

    private fun weatherMessage(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("timed out", ignoreCase = true) || raw.contains("timeout", ignoreCase = true) -> "天气读超时了"
            raw.contains("没有找到") -> raw
            else -> "天气没有读到"
        }
    }

    private fun storedTaste(key: String, fallback: String, retiredPhrase: String): String {
        val stored = prefs.getString(key, null)?.trim().orEmpty()
        val taste = when {
            stored.isEmpty() -> fallback
            stored.contains(retiredPhrase) && !stored.contains("浅雾粉配墨绿") -> fallback
            else -> stored.replace("再提温度", "再写这一季合不合适")
        }
        if (taste != stored) prefs.edit().putString(key, taste).apply()
        return taste
    }

    private inline fun <reified T : Enum<T>> enumPref(key: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == prefs.getString(key, fallback.name) } ?: fallback
}

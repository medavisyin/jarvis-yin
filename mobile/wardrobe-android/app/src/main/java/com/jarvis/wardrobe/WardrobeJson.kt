package com.jarvis.wardrobe

import org.json.JSONArray
import org.json.JSONObject

object WardrobeJson {
    fun encode(items: List<Garment>): String {
        val array = JSONArray()
        items.forEach { item ->
            val colors = JSONArray()
            item.colors.forEach { sample ->
                colors.put(
                    JSONObject()
                        .put("hex", sample.hex)
                        .put("name", sample.name)
                        .put("lightness", sample.lightness.name)
                        .put("warm", sample.warm)
                        .put("saturated", sample.saturated),
                )
            }
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("photoPaths", JSONArray(item.photoPaths))
                    .put("category", item.category.name)
                    .put("colors", colors)
                    .put("pattern", item.pattern.name)
                    .put("tempMin", item.tempMin)
                    .put("tempMax", item.tempMax)
                    .put("fearsWet", item.fearsWet)
                    .put("formality", item.formality.name)
                    .put("confirmed", item.confirmed)
                    .put("description", item.description)
                    .put("tempTouched", item.tempTouched)
                    .put("topKind", item.topKind?.name ?: "")
                    .put("bottomKind", item.bottomKind?.name ?: ""),
            )
        }
        return JSONObject().put("items", array).toString()
    }

    fun decode(text: String): List<Garment> {
        if (text.isBlank()) return emptyList()
        val array = JSONObject(text).optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val colorArray = item.optJSONArray("colors") ?: JSONArray()
                val colors = buildList {
                    for (colorIndex in 0 until colorArray.length()) {
                        val sample = colorArray.getJSONObject(colorIndex)
                        add(
                            ColorSample(
                                hex = sample.optString("hex", "#888888"),
                                name = sample.optString("name", "灰"),
                                lightness = enumOr(sample.optString("lightness"), Lightness.MID),
                                warm = sample.optBoolean("warm"),
                                saturated = sample.optBoolean("saturated"),
                            ),
                        )
                    }
                }
                val paths = item.optJSONArray("photoPaths") ?: JSONArray()
                add(
                    Garment(
                        id = item.getString("id"),
                        photoPaths = List(paths.length()) { paths.getString(it) },
                        category = enumOr(item.optString("category"), Category.OTHER).let {
                            if (it == Category.DRESS) Category.OTHER else it
                        },
                        colors = colors.ifEmpty {
                            listOf(ColorSample("#888888", "灰", Lightness.MID, warm = false, saturated = false))
                        },
                        pattern = enumOr(item.optString("pattern"), Pattern.NONE),
                        tempMin = item.optInt("tempMin", 10),
                        tempMax = item.optInt("tempMax", 25),
                        fearsWet = item.optBoolean("fearsWet"),
                        formality = enumOr(item.optString("formality"), Formality.SMART),
                        confirmed = item.optBoolean("confirmed"),
                        description = item.optString("description"),
                        tempTouched = item.optBoolean("tempTouched"),
                        topKind = enumOrNull<TopKind>(item.optString("topKind")),
                        bottomKind = enumOrNull<BottomKind>(item.optString("bottomKind")),
                    ).withFactsFromDescription(),
                )
            }
        }
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == raw } ?: fallback

    private inline fun <reified T : Enum<T>> enumOrNull(raw: String): T? =
        enumValues<T>().firstOrNull { it.name == raw }
}

package com.jarvis.wardrobe

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object WeatherClient {
    fun forecast(city: String): Forecast {
        val hit = geocode(city) ?: error("没有找到这个城市")
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${hit.latitude}&longitude=${hit.longitude}" +
            "&current=apparent_temperature,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min,apparent_temperature_max,apparent_temperature_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=1"
        return ForecastParser.parse(httpGet(url))
    }

    private fun geocode(city: String): GeoHit? {
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(city, "UTF-8")}&count=1&language=zh"
        return GeocodeParser.parse(httpGet(url))
    }
}

object VisionClient {
    fun describe(provider: Provider, apiKey: String, bitmaps: List<Bitmap>): Draft? {
        val text = chat(provider, apiKey, VisionRequest.describeBody(provider.model, bitmaps.map { dataUrl(it) }))
        return VisionParser.parseDraft(text)
    }

    fun check(provider: Provider, apiKey: String, bitmaps: List<Bitmap>, confirmed: String, system: String): String {
        val text = chat(provider, apiKey, VisionRequest.checkBody(provider.model, bitmaps.map { dataUrl(it) }, confirmed, system))
        return VisionParser.sanitizeCritique(text)
    }

    fun adviseSeen(provider: Provider, apiKey: String, system: String, user: String, bitmaps: List<Bitmap>): String {
        val text = chat(
            provider,
            apiKey,
            VisionRequest.matchSeenBody(provider.model, bitmaps.map { dataUrl(it) }, system, user),
            preferPlain = true,
        )
        return VisionParser.sanitizeCritique(text)
    }

    fun advise(provider: Provider, apiKey: String, system: String, user: String): String {
        val text = chat(provider, apiKey, VisionRequest.matchBody(provider.model, system, user), preferPlain = true)
        return VisionParser.sanitizeCritique(text)
    }

    private fun chat(provider: Provider, apiKey: String, body: String, preferPlain: Boolean = false): String {
        val connection = (URL(provider.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
        }
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
        val raw = stream.bufferedReader().readText()
        if (connection.responseCode !in 200..299) error(raw.take(280))
        val text = (if (preferPlain) VisionParser.answerText(raw) else VisionParser.messageText(raw)).trim()
        if (text.isBlank()) error("模型没有返回文字")
        return text
    }

    private fun dataUrl(bitmap: Bitmap): String {
        val bytes = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, bytes)
        val encoded = Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$encoded"
    }
}

fun decodeScaled(path: String, maxEdge: Int = 900): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > maxEdge || bounds.outHeight / sample > maxEdge) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}

fun samplePixels(bitmap: Bitmap): List<Rgb> {
    val step = maxOf(1, minOf(bitmap.width, bitmap.height) / 48)
    val pixels = ArrayList<Rgb>()
    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val color = bitmap.getPixel(x, y)
            pixels += Rgb(android.graphics.Color.red(color), android.graphics.Color.green(color), android.graphics.Color.blue(color))
            x += step
        }
        y += step
    }
    return pixels
}

private fun httpGet(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 20_000
    }
    return connection.inputStream.bufferedReader().readText()
}

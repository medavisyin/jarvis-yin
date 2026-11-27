package com.jarvis.wardrobe

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

class WardrobeStore(context: Context) {
    private val root = File(context.filesDir, "wardrobe").apply { mkdirs() }
    private val photos = File(root, "photos").apply { mkdirs() }
    private val index = File(root, "items.json")

    fun load(): List<Garment> = WardrobeJson.decode(if (index.exists()) index.readText() else "")

    fun save(items: List<Garment>) {
        index.writeText(WardrobeJson.encode(items))
    }

    fun copyPhoto(context: Context, uri: Uri): String {
        val file = File(photos, "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri).use { input ->
            checkNotNull(input) { "读不到这张照片" }
            file.outputStream().use { input.copyTo(it) }
        }
        return file.absolutePath
    }
}

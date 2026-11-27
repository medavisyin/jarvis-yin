# Mobile News (简报) Implementation Plan

> **For the implementing agent:** Follow this plan task-by-task. Complete each step, verify it works, then move to the next. Do not add maps, translation, audio, RAG, scrapers, finance-radar numbers, or a PC proxy. Do not vendor World Monitor source.

**Goal:** Add `mobile/news-android`, a Kotlin Compose app that fetches world, finance, and AI RSS on the phone, keeps 31 days of JSON, and shows original headlines.

**Architecture:** A bundled `feeds.json` lists RSS URLs. `FeedParser` reads RSS 2.0 and Atom with JDK `DocumentBuilder`. `NewsFilter` assigns layers and picks the visible list. `DayStore` writes `filesDir/news/YYYY-MM-DD.json` and deletes dates before today minus 31 days. `NewsFetcher` downloads with `HttpURLConnection` behind an interface so tests never hit the network. One Compose screen renders the filter result and opens the system browser.

**Tech Stack:** Android Gradle Plugin 8.13.0, Kotlin 2.1.10, Compose BOM 2025.01.01, minSdk 26, compileSdk 36, JDK 17, JUnit 4. Gradle wrapper 8.13 copied from `mobile/ir-android`. No native code, no Room, no Ollama.

**Feasibility:** This scope can be built. Feeds the phone cannot reach are skipped. AI coverage is five public RSS feeds, not the eleven HTML scrapers. 人民日报 and 新华社 need cleartext HTTP.

**Review fixes (2026-11-12):** `UrlHttpGetter` must call `HttpURLConnection` on `Dispatchers.IO`, and `NewsViewModel.refresh` must run the fetch on `Dispatchers.IO` as well. `FeedParser` must refuse a body that contains `<!DOCTYPE` before parsing, and must ignore `setFeature` calls the Android parser does not support. The screen must show a loading line while a refresh runs. Do not add `mipmap-mdpi/ic_launcher.xml`. If a known feed returns HTTP 403, retry that request with a browser User-Agent. Cleartext HTTP is limited to `people.com.cn` and `news.cn`. Do not add a scraper.

---

### Task 1: Gradle project

**Files:**
- Create: `mobile/news-android/settings.gradle.kts`
- Create: `mobile/news-android/build.gradle.kts`
- Create: `mobile/news-android/gradle.properties`
- Create: `mobile/news-android/gradle/wrapper/gradle-wrapper.properties`
- Copy: `mobile/ir-android/gradlew.bat` → `mobile/news-android/gradlew.bat`
- Copy: `mobile/ir-android/gradle/wrapper/gradle-wrapper.jar` → `mobile/news-android/gradle/wrapper/gradle-wrapper.jar`
- Create: `mobile/news-android/app/build.gradle.kts`
- Create: `mobile/news-android/.gitignore`

**Step 1: Copy the wrapper binary and script**

PowerShell, from `c:\jarvis`:

```powershell
New-Item -ItemType Directory -Force mobile\news-android\gradle\wrapper | Out-Null
Copy-Item mobile\ir-android\gradlew.bat mobile\news-android\gradlew.bat
Copy-Item mobile\ir-android\gradle\wrapper\gradle-wrapper.jar mobile\news-android\gradle\wrapper\gradle-wrapper.jar
```

**Step 2: Write the project files**

`settings.gradle.kts`

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "news-android"
include(":app")
```

`build.gradle.kts`

```kotlin
plugins {
    id("com.android.application") version "8.13.0" apply false
    id("org.jetbrains.kotlin.android") version "2.1.10" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.10" apply false
}
```

`gradle.properties`

```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
```

`gradle/wrapper/gradle-wrapper.properties`

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.13-bin.zip
networkTimeout=120000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

`app/build.gradle.kts`

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.jarvis.news"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.jarvis.news"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.01.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
```

`.gitignore`

```gitignore
.gradle/
build/
local.properties
*.iml
.idea/
```

Do not copy `abiFilters`. This app has no native library. Do not commit `local.properties`. Android Studio writes `sdk.dir` when the project is opened.

**Step 3: Confirm the wrapper is present**

```powershell
Test-Path mobile\news-android\gradlew.bat
Test-Path mobile\news-android\gradle\wrapper\gradle-wrapper.jar
```

Expected: both `True`.

---

### Task 2: Manifest, name, icon

**Files:**
- Create: `mobile/news-android/app/src/main/AndroidManifest.xml`
- Create: `mobile/news-android/app/src/main/res/values/strings.xml`
- Create: `mobile/news-android/app/src/main/res/values/themes.xml`
- Create: `mobile/news-android/app/src/main/res/values/colors.xml`
- Create: `mobile/news-android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Create: `mobile/news-android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- Create: `mobile/news-android/app/src/main/res/drawable/ic_launcher_foreground.xml`
- Create: `mobile/news-android/app/src/main/res/drawable/ic_launcher_background.xml`

minSdk is 26. The anydpi-v26 adaptive icon is enough. Do not also add `mipmap-mdpi/ic_launcher.xml`.

**Step 1: Manifest allows cleartext for two hosts**

人民日报 and 新华社 RSS are `http://`. Cleartext is allowed only for `people.com.cn` and `news.cn` via `res/xml/network_security_config.xml`. Other hosts stay on HTTPS.

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <application
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:networkSecurityConfig="@xml/network_security_config"
        android:theme="@style/Theme.News">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

`MainActivity` is added in Task 8. The manifest may fail to compile until then. That is fine. Do not run `assembleDebug` until Task 8.

**Step 2: Strings, color, theme**

`res/values/strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">简报</string>
</resources>
```

`res/values/colors.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ink_blue">#1B3A4B</color>
</resources>
```

`res/values/themes.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.News" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
```

**Step 3: Adaptive icon drawn in the repo**

Ink blue field, white sheet, three ink-blue rules. No globe, no downloaded logo.

`res/drawable/ic_launcher_background.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:fillColor="#1B3A4B" android:pathData="M0,0h108v108h-108z" />
</vector>
```

`res/drawable/ic_launcher_foreground.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:fillColor="#FFFFFF" android:pathData="M30,28h48c2.2,0 4,1.8 4,4v44c0,2.2 -1.8,4 -4,4H30c-2.2,0 -4,-1.8 -4,-4V32c0,-2.2 1.8,-4 4,-4z" />
    <path android:fillColor="#1B3A4B" android:pathData="M36,42h36v4h-36zM36,52h36v4h-36zM36,62h24v4h-24z" />
</vector>
```

`res/mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml` (same body):

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
```

---

### Task 3: RSS and Atom parser

**Files:**
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/model/NewsItem.kt`
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/feed/FeedParser.kt`
- Test: `mobile/news-android/app/src/test/java/com/jarvis/news/feed/FeedParserTest.kt`

**Step 1: Write the failing test**

```kotlin
package com.jarvis.news.feed

import org.junit.Assert.assertEquals
import org.junit.Test

class FeedParserTest {
    private val feed = Feed("bbc-world", "BBC", "world", "politics", "https://example.test/rss")

    @Test
    fun parsesRssItem() {
        val xml = """
            <rss version="2.0"><channel>
              <item>
                <title>Ceasefire talks</title>
                <link>https://example.test/a</link>
                <description>&lt;p&gt;Short summary&lt;/p&gt;</description>
                <pubDate>Thu, 12 Nov 2026 08:00:00 GMT</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val items = FeedParser.parse(feed, xml)
        assertEquals(1, items.size)
        assertEquals("Ceasefire talks", items[0].title)
        assertEquals("https://example.test/a", items[0].url)
        assertEquals("Short summary", items[0].summary)
        assertEquals("bbc-world", items[0].feedId)
        assertEquals("world", items[0].catalog)
        assertEquals("politics", items[0].category)
    }

    @Test
    fun parsesAtomEntry() {
        val xml = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Model card</title>
                <link rel="alternate" href="https://example.test/b"/>
                <summary>A note</summary>
                <updated>2026-11-12T01:00:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()
        val items = FeedParser.parse(feed, xml)
        assertEquals("Model card", items.single().title)
        assertEquals("https://example.test/b", items.single().url)
        assertEquals("A note", items.single().summary)
    }

    @Test
    fun skipsItemsWithoutTitleOrLink() {
        val xml = """
            <rss version="2.0"><channel>
              <item><title>Only title</title></item>
              <item><link>https://example.test/c</link></item>
            </channel></rss>
        """.trimIndent()
        assertEquals(0, FeedParser.parse(feed, xml).size)
    }

    @Test
    fun rejectsDoctype() {
        val xml = """
            <!DOCTYPE foo [<!ENTITY xxe "no">]>
            <rss><channel><item><title>&xxe;</title><link>https://example.test/x</link></item></channel></rss>
        """.trimIndent()
        val items = FeedParser.parse(feed, xml)
        assertEquals(0, items.size)
    }
}
```

**Step 2: Run the test and see it fail**

```powershell
cd c:\jarvis\mobile\news-android
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.feed.FeedParserTest
```

Expected: FAIL, `FeedParser` is not defined.

**Step 3: Minimal implementation**

`NewsItem.kt`

```kotlin
package com.jarvis.news.model

data class NewsItem(
    val title: String,
    val summary: String,
    val url: String,
    val source: String,
    val sources: List<String>,
    val feedId: String,
    val catalog: String,
    val category: String,
    val published: String,
)
```

`FeedParser.kt`

```kotlin
package com.jarvis.news.feed

import com.jarvis.news.model.NewsItem
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

data class Feed(
    val id: String,
    val display: String,
    val catalog: String,
    val category: String,
    val url: String,
)

object FeedParser {
    fun parse(feed: Feed, xml: String): List<NewsItem> {
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(xml.byteInputStream(Charsets.UTF_8))
        val root = doc.documentElement ?: return emptyList()
        val nodes = when {
            root.localName == "rss" || root.tagName == "rss" -> elements(root, "item")
            root.localName == "feed" -> elements(root, "entry")
            else -> emptyList()
        }
        return nodes.mapNotNull { node ->
            val title = text(node, "title")
            val link = rssLink(node) ?: atomLink(node)
            if (title.isBlank() || link.isBlank()) null
            else NewsItem(
                title = title,
                summary = stripTags(text(node, "description").ifBlank { text(node, "summary") }),
                url = link,
                source = feed.display,
                sources = listOf(feed.display),
                feedId = feed.id,
                catalog = feed.catalog,
                category = feed.category,
                published = text(node, "pubDate").ifBlank { text(node, "updated") },
            )
        }
    }

    private fun elements(root: Element, name: String): List<Element> {
        val out = ArrayList<Element>()
        val all = root.getElementsByTagName("*")
        for (i in 0 until all.length) {
            val n = all.item(i)
            if (n is Element && (n.localName == name || n.tagName == name)) out.add(n)
        }
        return out
    }

    private fun text(parent: Element, name: String): String {
        val all = parent.getElementsByTagName("*")
        for (i in 0 until all.length) {
            val n = all.item(i)
            if (n is Element && (n.localName == name || n.tagName == name) && n.parentNode === parent) {
                return n.textContent?.trim().orEmpty()
            }
        }
        return ""
    }

    private fun rssLink(item: Element): String? = text(item, "link").ifBlank { null }

    private fun atomLink(entry: Element): String? {
        val all = entry.getElementsByTagName("*")
        var fallback: String? = null
        for (i in 0 until all.length) {
            val n = all.item(i)
            if (n !is Element || n.parentNode !== entry) continue
            if (n.localName != "link" && n.tagName != "link") continue
            val href = n.getAttribute("href")
            if (href.isBlank()) continue
            if (n.getAttribute("rel").isBlank() || n.getAttribute("rel") == "alternate") return href
            fallback = fallback ?: href
        }
        return fallback
    }

    private fun stripTags(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
}
```

**Step 4: Run the test and see it pass**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.feed.FeedParserTest
```

Expected: `BUILD SUCCESSFUL` and 4 tests passed.

---

### Task 4: Dedupe and 31-day store

**Files:**
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/store/DayStore.kt`
- Test: `mobile/news-android/app/src/test/java/com/jarvis/news/store/DayStoreTest.kt`

**Step 1: Write the failing test**

```kotlin
package com.jarvis.news.store

import com.jarvis.news.model.NewsItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.LocalDate

class DayStoreTest {
    private fun item(title: String, url: String, source: String = "BBC") = NewsItem(
        title, "s", url, source, listOf(source), "bbc-world", "world", "politics", "",
    )

    @Test
    fun mergesSameUrlAndSameNormalizedTitle() {
        val merged = DayStore.dedupe(listOf(
            item("Hello, World!", "https://a"),
            item("Hello World", "https://b", "Reuters"),
            item("Other", "https://a", "DW"),
        ))
        assertEquals(1, merged.size)
        assertEquals(listOf("BBC", "Reuters", "DW"), merged.single().sources)
    }

    @Test
    fun keepsThirtyOneDaysAndDeletesOlder() {
        val dir = Files.createTempDirectory("news").toFile()
        val store = DayStore(dir)
        val today = LocalDate.of(2026, 11, 12)
        store.write(today.minusDays(40), emptyList(), emptyList(), today)
        store.write(today.minusDays(31), emptyList(), emptyList(), today)
        store.write(today, listOf(item("Now", "https://now")), listOf("bbc-world"), today)
        store.prune(today)
        assertFalse(dir.resolve("2026-10-03.json").exists())
        assertTrue(dir.resolve("2026-10-12.json").exists())
        assertEquals("Now", store.read(today).items.single().title)
        assertEquals(listOf("bbc-world"), store.read(today).failures)
    }

    @Test
    fun lookbackSkipsMissingDays() {
        val dir = Files.createTempDirectory("news2").toFile()
        val store = DayStore(dir)
        val today = LocalDate.of(2026, 11, 12)
        store.write(today, emptyList(), emptyList(), today)
        store.write(today.minusDays(2), emptyList(), emptyList(), today)
        val days = store.recentDays(today, 2)
        assertEquals(listOf(today, today.minusDays(2)), days)
    }
}
```

`2026-11-12` minus 40 days is `2026-10-03`. `2026-11-12` minus 31 days is `2026-10-12`. The prune rule keeps a file whose date is on or after today minus 31 days.

**Step 2: Run the test and see it fail**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.store.DayStoreTest
```

Expected: FAIL, `DayStore` is not defined.

**Step 3: Minimal implementation**

```kotlin
package com.jarvis.news.store

import com.jarvis.news.model.NewsItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class DayFile(val date: LocalDate, val items: List<NewsItem>, val failures: List<String>)

class DayStore(private val dir: File) {
    init { dir.mkdirs() }

    fun write(date: LocalDate, items: List<NewsItem>, failures: List<String>, today: LocalDate) {
        val merged = dedupe(items)
        val json = JSONObject()
            .put("date", date.toString())
            .put("failures", JSONArray(failures))
            .put("items", JSONArray(merged.map { it.toJson() }))
        file(date).writeText(json.toString(), Charsets.UTF_8)
        prune(today)
    }

    fun read(date: LocalDate): DayFile {
        val file = file(date)
        if (!file.isFile) return DayFile(date, emptyList(), emptyList())
        val json = JSONObject(file.readText(Charsets.UTF_8))
        val items = json.optJSONArray("items") ?: JSONArray()
        val failures = json.optJSONArray("failures") ?: JSONArray()
        return DayFile(
            date,
            (0 until items.length()).map { NewsItemJson.fromJson(items.getJSONObject(it)) },
            (0 until failures.length()).map { failures.getString(it) },
        )
    }

    fun prune(today: LocalDate) {
        val cutoff = today.minusDays(31)
        dir.listFiles()?.forEach { file ->
            val date = runCatching { LocalDate.parse(file.nameWithoutExtension) }.getOrNull() ?: return@forEach
            if (date.isBefore(cutoff)) file.delete()
        }
    }

    fun recentDays(today: LocalDate, count: Int): List<LocalDate> {
        val found = ArrayList<LocalDate>()
        var cursor = today
        while (found.size < count && !cursor.isBefore(today.minusDays(31))) {
            if (file(cursor).isFile) found.add(cursor)
            cursor = cursor.minusDays(1)
        }
        return found
    }

    private fun file(date: LocalDate) = File(dir, "${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json")

    companion object {
        fun dedupe(items: List<NewsItem>): List<NewsItem> {
            val byKey = LinkedHashMap<String, NewsItem>()
            for (item in items) {
                val key = item.url.ifBlank { normalize(item.title) }
                val titleKey = normalize(item.title)
                val existing = byKey[key] ?: byKey.values.firstOrNull { normalize(it.title) == titleKey }
                if (existing == null) {
                    byKey[key] = item
                } else {
                    val sources = (existing.sources + item.sources).distinct()
                    byKey[byKey.entries.first { it.value === existing }.key] =
                        existing.copy(sources = sources, source = sources.joinToString(" · "))
                }
            }
            return byKey.values.toList()
        }

        fun normalize(title: String): String =
            title.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    }
}
```

Put `NewsItem.toJson()` and `NewsItemJson.fromJson()` in `NewsItem.kt`. Store `sources` as a JSON array. `published` stays a string. Do not invent a timezone conversion.

**Step 4: Run the test and see it pass**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.store.DayStoreTest
```

Expected: 3 tests passed. If the 40-day filename assertion fails, print `today.minusDays(40)` and fix the expected filename. Do not change the cutoff rule.

---

### Task 5: Variants and topic filters

**Files:**
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/filter/NewsFilter.kt`
- Test: `mobile/news-android/app/src/test/java/com/jarvis/news/filter/NewsFilterTest.kt`

Keyword lists are copied from `scripts/pipeline/world_monitor.py`. ASCII keywords use whole words. Chinese keywords stay substrings.

Pools:

| Variant | Items considered | A row is kept when it has one of these layers |
|---|---|---|
| world | catalog `world` | `news_politics`, `news_economics`, `military`, `economic`, `disaster`, `escalation` |
| tech | catalog `world` or `ai` | `news_technology`, `news_science` |
| finance | catalog `finance` | `news_economics`, `economic`, `finance_exchanges`, `finance_commodities`, `finance_crypto` |
| commodity | catalog `finance` or `world` | `finance_commodities` |
| energy | catalog `finance` or `world` | `finance_commodities`, `energy` |
| happy | catalog `world` | `happy` |

Category to layer: `politics` → `news_politics`, `economics` → `news_economics`, `technology` → `news_technology`, `science` → `news_science`. Finance categories `markets`, `us-political`, `china-policy` → `finance_exchanges`. `gold` and `oil` → `finance_commodities`. `crypto` → `finance_crypto`.

**Step 1: Write the failing test**

```kotlin
package com.jarvis.news.filter

import com.jarvis.news.model.NewsItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsFilterTest {
    private fun item(title: String, catalog: String, category: String) = NewsItem(
        title, "", "https://e/$title", "S", listOf("S"), "id", catalog, category, "",
    )

    @Test
    fun aidDoesNotMatchInsideSaid() {
        val row = item("He said nothing", "world", "politics")
        assertTrue("happy" !in NewsFilter.layers(row))
    }

    @Test
    fun ceasefireIsHappyAndPoliticsStaysOnWorld() {
        val row = item("Ceasefire signed", "world", "politics")
        val layers = NewsFilter.layers(row)
        assertTrue(layers.contains("happy"))
        assertTrue(layers.contains("news_politics"))
        assertEquals(listOf(row.title), NewsFilter.visible(listOf(row), "happy", setOf("happy")).map { it.title })
        assertEquals(listOf(row.title), NewsFilter.visible(listOf(row), "world", setOf("news_politics")).map { it.title })
    }

    @Test
    fun techShowsAiAndHidesFinance() {
        val ai = item("New model", "ai", "technology")
        val gold = item("Gold rises", "finance", "gold")
        assertEquals(listOf("New model"), NewsFilter.visible(listOf(ai, gold), "tech", setOf("news_technology")).map { it.title })
        assertEquals(listOf("Gold rises"), NewsFilter.visible(listOf(ai, gold), "commodity", setOf("finance_commodities")).map { it.title })
    }
}
```

**Step 2: Run the test and see it fail**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.filter.NewsFilterTest
```

Expected: FAIL, `NewsFilter` is not defined.

**Step 3: Minimal implementation**

```kotlin
package com.jarvis.news.filter

import com.jarvis.news.model.NewsItem

object NewsFilter {
    val variants = listOf("world", "tech", "finance", "commodity", "happy", "energy")

    private val streamKeywords = mapOf(
        "military" to words("troop", "missile", "airstrike", "air strike", "nato", "warship", "drone strike", "artillery", "军队", "导弹", "空袭", "军演", "pla navy"),
        "economic" to words("sanctions", "tariff", "inflation", "rate cut", "default", "制裁", "关税", "降准", "降息"),
        "disaster" to words("earthquake", "flood", "hurricane", "wildfire", "famine", "typhoon", "地震", "洪水", "飓风", "山火", "饥荒"),
        "escalation" to words("invasion", "nuclear", "martial law", "mobilization", "red line", "invasion threat", "入侵", "核", "戒严", "总动员"),
        "happy" to words("ceasefire", "peace", "aid", "rescue", "agreement", "cooperation", "harvest", "停火", "和平", "救援", "合作", "丰收"),
        "energy" to words("oil", "gas", "opec", "lng", "hormuz", "brent", "petroleum", "nuclear plant", "石油", "天然气", "能源", "霍尔木兹"),
    )

    private val allowed = mapOf(
        "world" to setOf("news_politics", "news_economics", "military", "economic", "disaster", "escalation"),
        "tech" to setOf("news_technology", "news_science"),
        "finance" to setOf("news_economics", "economic", "finance_exchanges", "finance_commodities", "finance_crypto"),
        "commodity" to setOf("finance_commodities"),
        "energy" to setOf("finance_commodities", "energy"),
        "happy" to setOf("happy"),
    )

    fun layers(item: NewsItem): List<String> {
        val blob = "${item.title} ${item.summary}"
        val out = ArrayList<String>()
        when (item.category) {
            "politics" -> out.add("news_politics")
            "economics" -> out.add("news_economics")
            "technology" -> out.add("news_technology")
            "science" -> out.add("news_science")
            "markets", "us-political", "china-policy" -> out.add("finance_exchanges")
            "gold", "oil" -> out.add("finance_commodities")
            "crypto" -> out.add("finance_crypto")
        }
        for ((layer, keys) in streamKeywords) {
            if (keys.any { hit(blob, it) }) out.add(layer)
        }
        return out.distinct()
    }

    fun visible(items: List<NewsItem>, variant: String, enabled: Set<String>): List<NewsItem> {
        val pool = when (variant) {
            "tech" -> setOf("world", "ai")
            "finance" -> setOf("finance")
            "commodity", "energy" -> setOf("finance", "world")
            else -> setOf("world")
        }
        val layersOk = allowed[variant].orEmpty()
        return items.filter { it.catalog in pool && layers(it).any { layer -> layer in layersOk && layer in enabled } }
    }

    private fun hit(blob: String, keyword: String): Boolean {
        if (keyword.any { it.code > 127 }) return blob.lowercase().contains(keyword.lowercase())
        val pattern = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(keyword.lowercase())}(?![\\p{L}\\p{N}])")
        return pattern.containsMatchIn(blob.lowercase())
    }

    private fun words(vararg values: String) = values.toList()
}
```

**Step 4: Run the test and see it pass**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.filter.NewsFilterTest
```

Expected: 3 tests passed.

---

### Task 6: Feed catalog

**Files:**
- Create: `mobile/news-android/app/src/main/assets/feeds.json`
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/feed/FeedCatalog.kt`
- Test: `mobile/news-android/app/src/test/java/com/jarvis/news/feed/FeedCatalogTest.kt`

**Step 1: Write the failing test**

```kotlin
package com.jarvis.news.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedCatalogTest {
    @Test
    fun readsThreeCatalogsAndRejectsABlankUrl() {
        val json = """
          {"feeds":[
            {"id":"bbc-world","display":"BBC","catalog":"world","category":"politics","url":"https://example.test/a"},
            {"id":"blank","display":"X","catalog":"world","category":"politics","url":""}
          ]}
        """.trimIndent()
        val feeds = FeedCatalog.parse(json)
        assertEquals(1, feeds.size)
        assertEquals("bbc-world", feeds.single().id)
        assertTrue(feeds.single().catalog == "world")
    }
}
```

**Step 2: Run the test and see it fail**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.feed.FeedCatalogTest
```

Expected: FAIL, `FeedCatalog` is not defined.

**Step 3: Parser plus the asset**

```kotlin
package com.jarvis.news.feed

import org.json.JSONObject

object FeedCatalog {
    fun parse(json: String): List<Feed> {
        val arr = JSONObject(json).getJSONArray("feeds")
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val url = o.optString("url")
            if (url.isBlank()) null
            else Feed(
                id = o.getString("id"),
                display = o.getString("display"),
                catalog = o.getString("catalog"),
                category = o.getString("category"),
                url = url,
            )
        }
    }
}
```

`assets/feeds.json` uses only URLs already in the Python catalogs, plus five publisher RSS feeds for AI. If a URL returns 404 while implementing, delete that one object. Do not replace it with an HTML scraper.

World and finance URLs below are from `scripts/fetchers/news/` and `scripts/pipeline/finance_sources.json` / `world_sources.json`.

```json
{
  "feeds": [
    {"id": "bbc-world", "display": "BBC World News", "catalog": "world", "category": "politics", "url": "https://feeds.bbci.co.uk/news/world/rss.xml"},
    {"id": "bbc-business", "display": "BBC Business", "catalog": "world", "category": "economics", "url": "https://feeds.bbci.co.uk/news/business/rss.xml"},
    {"id": "bbc-technology", "display": "BBC Technology", "catalog": "world", "category": "technology", "url": "https://feeds.bbci.co.uk/news/technology/rss.xml"},
    {"id": "bbc-science", "display": "BBC Science", "catalog": "world", "category": "science", "url": "https://feeds.bbci.co.uk/news/science_and_environment/rss.xml"},
    {"id": "reuters-world", "display": "Reuters", "catalog": "world", "category": "politics", "url": "https://www.reuters.com/arc/outboundfeeds/newsletter-rss/world/"},
    {"id": "reuters-business", "display": "Reuters", "catalog": "world", "category": "economics", "url": "https://www.reuters.com/arc/outboundfeeds/newsletter-rss/business/"},
    {"id": "reuters-technology", "display": "Reuters", "catalog": "world", "category": "technology", "url": "https://www.reuters.com/arc/outboundfeeds/newsletter-rss/technology/"},
    {"id": "dw-world", "display": "Deutsche Welle", "catalog": "world", "category": "politics", "url": "https://rss.dw.com/xml/rss-en-world"},
    {"id": "dw-business", "display": "Deutsche Welle", "catalog": "world", "category": "economics", "url": "https://rss.dw.com/xml/rss-en-bus"},
    {"id": "dw-science", "display": "Deutsche Welle", "catalog": "world", "category": "science", "url": "https://rss.dw.com/xml/rss-en-sci"},
    {"id": "guardian-world", "display": "The Guardian", "catalog": "world", "category": "politics", "url": "https://www.theguardian.com/world/rss"},
    {"id": "guardian-business", "display": "The Guardian", "catalog": "world", "category": "economics", "url": "https://www.theguardian.com/uk/business/rss"},
    {"id": "guardian-technology", "display": "The Guardian", "catalog": "world", "category": "technology", "url": "https://www.theguardian.com/uk/technology/rss"},
    {"id": "guardian-science", "display": "The Guardian", "catalog": "world", "category": "science", "url": "https://www.theguardian.com/science/rss"},
    {"id": "peoples-daily-politics", "display": "人民日报", "catalog": "world", "category": "politics", "url": "http://www.people.com.cn/rss/politics.xml"},
    {"id": "peoples-daily-finance", "display": "人民日报", "catalog": "world", "category": "economics", "url": "http://www.people.com.cn/rss/finance.xml"},
    {"id": "xinhua-politics", "display": "新华社", "catalog": "world", "category": "politics", "url": "http://www.news.cn/politics/news_politics.xml"},
    {"id": "xinhua-world", "display": "新华社", "catalog": "world", "category": "politics", "url": "https://english.news.cn/rss/worldrss.xml"},
    {"id": "al-jazeera", "display": "Al Jazeera", "catalog": "world", "category": "politics", "url": "https://www.aljazeera.com/xml/rss/all.xml"},
    {"id": "the-diplomat", "display": "The Diplomat", "catalog": "world", "category": "politics", "url": "https://thediplomat.com/feed/"},
    {"id": "kyiv-independent", "display": "Kyiv Independent", "catalog": "world", "category": "politics", "url": "https://kyivindependent.com/feed/"},
    {"id": "reuters-markets", "display": "Reuters Markets", "catalog": "finance", "category": "markets", "url": "https://www.reuters.com/arc/outboundfeeds/newsletter-rss/markets/"},
    {"id": "cnbc-markets", "display": "CNBC Markets", "catalog": "finance", "category": "markets", "url": "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=10000664"},
    {"id": "yahoo-finance", "display": "Yahoo Finance", "catalog": "finance", "category": "markets", "url": "https://finance.yahoo.com/news/rssindex"},
    {"id": "yicai", "display": "第一财经", "catalog": "finance", "category": "china-policy", "url": "https://www.yicai.com/api/ajax/getrss?id=news"},
    {"id": "stcn", "display": "证券时报", "catalog": "finance", "category": "china-policy", "url": "https://www.stcn.com/rss/finance.xml"},
    {"id": "bls", "display": "BLS", "catalog": "finance", "category": "us-political", "url": "https://www.bls.gov/feed/bls_latest.rss"},
    {"id": "bea", "display": "BEA", "catalog": "finance", "category": "us-political", "url": "https://apps.bea.gov/rss/rss.xml"},
    {"id": "fed", "display": "Federal Reserve", "catalog": "finance", "category": "us-political", "url": "https://www.federalreserve.gov/feeds/press_all.xml"},
    {"id": "cnbc-economy", "display": "CNBC Economy", "catalog": "finance", "category": "us-political", "url": "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=20910258"},
    {"id": "politico-economy", "display": "Politico", "catalog": "finance", "category": "us-political", "url": "https://rss.politico.com/economy.xml"},
    {"id": "treasury", "display": "US Treasury", "catalog": "finance", "category": "us-political", "url": "https://home.treasury.gov/rss/press-releases"},
    {"id": "marketwatch", "display": "MarketWatch", "catalog": "finance", "category": "markets", "url": "https://feeds.content.dowjones.io/public/rss/mw_topstories"},
    {"id": "reuters-politics", "display": "Reuters Politics", "catalog": "finance", "category": "us-political", "url": "https://www.reuters.com/arc/outboundfeeds/rss/category/politics/?outputType=xml"},
    {"id": "coindesk", "display": "CoinDesk", "catalog": "finance", "category": "crypto", "url": "https://www.coindesk.com/arc/outboundfeeds/rss/"},
    {"id": "the-block", "display": "The Block", "catalog": "finance", "category": "crypto", "url": "https://www.theblock.co/rss.xml"},
    {"id": "mining-com", "display": "MINING.COM", "catalog": "finance", "category": "gold", "url": "https://www.mining.com/feed/"},
    {"id": "wgc", "display": "World Gold Council", "catalog": "finance", "category": "gold", "url": "https://www.gold.org/news/rss"},
    {"id": "reuters-metals", "display": "Reuters Metals", "catalog": "finance", "category": "gold", "url": "https://www.reuters.com/markets/commodities/rss"},
    {"id": "eia", "display": "EIA", "catalog": "finance", "category": "oil", "url": "https://www.eia.gov/rss/todayinenergy.xml"},
    {"id": "oilprice", "display": "OilPrice", "catalog": "finance", "category": "oil", "url": "https://oilprice.com/rss/main"},
    {"id": "reuters-energy", "display": "Reuters Energy", "catalog": "finance", "category": "oil", "url": "https://www.reuters.com/business/energy/rss"},
    {"id": "techcrunch", "display": "TechCrunch", "catalog": "ai", "category": "technology", "url": "https://techcrunch.com/feed/"},
    {"id": "the-verge", "display": "The Verge", "catalog": "ai", "category": "technology", "url": "https://www.theverge.com/rss/index.xml"},
    {"id": "mit-review", "display": "MIT Technology Review", "catalog": "ai", "category": "technology", "url": "https://www.technologyreview.com/feed/"},
    {"id": "arxiv-cs-ai", "display": "arXiv cs.AI", "catalog": "ai", "category": "science", "url": "https://export.arxiv.org/rss/cs.AI"},
    {"id": "venturebeat", "display": "VentureBeat", "catalog": "ai", "category": "technology", "url": "https://venturebeat.com/feed/"}
  ]
}
```

Leave out AP, PBOC, CSRC, 财联社, Census, ISM, ADP, Kitco, and every `scripts/fetchers/ai/fetch-*.py` scraper.

**Step 4: Run the test and see it pass**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.feed.FeedCatalogTest
```

Expected: 1 test passed.

---

### Task 7: Fetcher that survives dead feeds

**Files:**
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/fetch/NewsFetcher.kt`
- Test: `mobile/news-android/app/src/test/java/com/jarvis/news/fetch/NewsFetcherTest.kt`

**Step 1: Write the failing test**

```kotlin
package com.jarvis.news.fetch

import com.jarvis.news.feed.Feed
import com.jarvis.news.store.DayStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.LocalDate

class NewsFetcherTest {
    @Test
    fun writesSuccessesAndRecordsFailures() = runBlocking {
        val good = Feed("ok", "OK", "world", "politics", "https://example.test/ok")
        val bad = Feed("bad", "Bad", "world", "politics", "https://example.test/bad")
        val xml = """<rss><channel><item><title>One</title><link>https://example.test/1</link></item></channel></rss>"""
        val http = HttpGetter { feed -> if (feed.id == "ok") xml else error("down") }
        val dir = Files.createTempDirectory("fetch").toFile()
        val today = LocalDate.of(2026, 11, 12)
        NewsFetcher(DayStore(dir), http).refresh(listOf(good, bad), today)
        val day = DayStore(dir).read(today)
        assertEquals("One", day.items.single().title)
        assertEquals(listOf("bad"), day.failures)
        assertTrue(dir.resolve("2026-11-12.json").isFile)
    }
}
```

**Step 2: Run the test and see it fail**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.fetch.NewsFetcherTest
```

Expected: FAIL, `NewsFetcher` is not defined.

**Step 3: Minimal implementation**

```kotlin
package com.jarvis.news.fetch

import com.jarvis.news.feed.Feed
import com.jarvis.news.feed.FeedParser
import com.jarvis.news.store.DayStore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

fun interface HttpGetter {
    suspend fun get(feed: Feed): String
}

class NewsFetcher(
    private val store: DayStore,
    private val http: HttpGetter,
) {
    suspend fun refresh(feeds: List<Feed>, today: LocalDate) {
        val failures = ArrayList<String>()
        val items = coroutineScope {
            val gate = Semaphore(6)
            feeds.map { feed ->
                async {
                    gate.withPermit {
                        runCatching { FeedParser.parse(feed, http.get(feed)) }
                            .onFailure { synchronized(failures) { failures.add(feed.id) } }
                            .getOrDefault(emptyList())
                    }
                }
            }.awaitAll().flatten()
        }
        store.write(today, items, failures.toList(), today)
    }
}

object UrlHttpGetter : HttpGetter {
    override suspend fun get(feed: Feed): String = withContext(Dispatchers.IO) {
        getOnce(feed, "JarvisNews/0.1").recoverCatching { first ->
            val denied = first.message?.contains("HTTP 403") == true
            if (!denied) throw first
            getOnce(feed, "Mozilla/5.0").getOrThrow()
        }.getOrThrow()
    }

    private fun getOnce(feed: Feed, userAgent: String): Result<String> = runCatching {
        val conn = (URL(feed.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
```

`synchronized` on an `ArrayList` from several coroutines is acceptable at this size. Cap concurrency at 6.

**Step 4: Run the test and see it pass**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.jarvis.news.fetch.NewsFetcherTest
```

Expected: 1 test passed. The test must not open a socket. `UrlHttpGetter` is not used in the test.

---

### Task 8: One screen

**Files:**
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/MainActivity.kt`
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/ui/NewsScreen.kt`
- Create: `mobile/news-android/app/src/main/java/com/jarvis/news/ui/NewsViewModel.kt`

**Step 1: View model behavior**

- On first composition, if `DayStore` has no file for `LocalDate.now()`, call `NewsFetcher.refresh` with `FeedCatalog.parse` of `assets/feeds.json` and `UrlHttpGetter`.
- While that call is running, show `正在拉取…` and ignore extra refresh taps.
- Refresh button always calls `refresh` again after the current one finishes.
- Lookback chips are 1, 2, 5, 7. Read those date files with `recentDays`, concatenate items, then `DayStore.dedupe`, then `NewsFilter.visible` for the selected variant and enabled layers. The status line and the list use that filtered result.
- Variant chips call `NewsFilter.variants`. Default variant `world`. When the variant changes, set enabled layers to every layer allowed for that variant.
- Topic chips toggle a layer. A chip is shown only if that layer is allowed for the variant.
- Row text is title, then `sources.joinToString(" · ")`, then `published` when present.
- Tap starts `Intent.ACTION_VIEW` with the item URL.
- Status line: if today's failures are not empty, show the count and the feed ids. Empty list and no failure: `今天还没有条目`. Empty list with failures: `源都失败了，点刷新再试`.

**Step 2: Compose layout**

One `Scaffold`. Top bar title is the string resource `简报` plus a refresh icon button. Below it, three `FlowRow`s or wrapping `Row`s: variants, day windows, topic layers. Then a `LazyColumn`. Use Material 3 `FilterChip` and `TextButton`. No second card for correlation, radar, or a map.

Labels:

| id | label |
|---|---|
| world | World |
| tech | Tech |
| finance | Finance |
| commodity | Commodity |
| happy | Constructive |
| energy | Energy |
| news_politics | Politics |
| news_economics | Economics |
| news_technology | Technology |
| news_science | Science |
| military | Military |
| economic | Economic stress |
| disaster | Disaster |
| escalation | Escalation |
| finance_exchanges | Exchanges |
| finance_commodities | Commodities |
| finance_crypto | Crypto |
| happy | Constructive news |
| energy | Energy |

Day chips display `1d`, `2d`, `5d`, `7d`.

**Step 3: Wire MainActivity**

```kotlin
package com.jarvis.news

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.jarvis.news.ui.NewsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NewsScreen() }
    }
}
```

`NewsScreen` builds `DayStore(File(filesDir, "news"))` from `LocalContext.current` and reads assets with `context.assets.open("feeds.json")`.

**Step 4: Build the APK**

```powershell
cd c:\jarvis\mobile\news-android
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`. Unit tests from Tasks 3–7 still pass. APK at `mobile/news-android/app/build/outputs/apk/debug/app-debug.apk`.

---

### Task 9: Phone check

This cannot be proven by unit tests. Do it once on a device or emulator.

**Step 1: Install**

```powershell
cd c:\jarvis\mobile\news-android
.\gradlew.bat :app:installDebug
```

Expected: `Installed on 1 device.` If no device is attached, say so and stop. Do not claim the UI was verified.

**Step 2: Open 简报**

Confirm all of these:

- Launcher icon is a blue square with a white sheet and three dark lines. The name under it is `简报`.
- The first open starts a fetch without a separate button press.
- At least one title appears, or the failure line names the feeds that failed.
- World / Tech / Finance / Commodity / Constructive / Energy change the list.
- `1d` and `7d` do not crash when only today exists.
- A tap opens the system browser.
- Refresh overwrites today's file.
- After a second open the same day, it does not need the network to show the list already stored.

**Step 3: Retention spot check**

Unit test Task 4 already covers the cutoff. Do not wait 31 days. Do not add a debug button.

---

## Out of scope

Do not build these in this plan:

- 3D globe, 2D map, hub coordinates, Ollama insight
- Finance radar (Fear & Greed, VIX, quotes)
- Chinese translation, MP3, Edge TTS
- RAG index, wiki, Jira, commit reports
- HTML scrapers and the 财联社 API
- Room, WorkManager, a fixed 08:00 alarm
- The PC SOCKS proxy

## Verification summary

- `.\gradlew.bat :app:testDebugUnitTest` passes `FeedParserTest`, `DayStoreTest`, `NewsFilterTest`, `FeedCatalogTest`, `NewsFetcherTest`.
- `.\gradlew.bat :app:assembleDebug` ends with `BUILD SUCCESSFUL`.
- Phone check in Task 9 is recorded as done only after a device install. A green unit-test run is not a substitute for that install.

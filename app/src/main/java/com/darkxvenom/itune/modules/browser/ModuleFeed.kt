// the module browser's open feed layer: loads open JSON catalogs, parses full store feeds or simple catalog.json lists, and downloads modules directly without verification gates

package com.darkxvenom.itune.modules.browser

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** one module in the open store; [id] identifies it in catalogs and favourites */
data class FeedModule(
    val id: String,
    val name: String,
    val moduleId: String?,
    val version: String?,
    val author: String?,
    val description: String,
    val blurb: String,
    val kind: FeedKind,
    val tags: List<String>,
    val paid: Boolean = false,
    val locked: Boolean = false,
    val icon: String? = null,
    val banner: String? = null,
    val previews: List<String> = emptyList(),
    val install: FeedInstall = FeedInstall.Link,
    val pack: List<PackItem> = emptyList(),
    val size: Long? = null,
    val updated: Long? = null,
    val link: String? = null,
    val postUrl: String = "",
    val downloads: Int = 0,
    val category: String? = null,
    val subcategory: String? = null,
    val zipUrl: String? = null,
    val ai: FeedAi = FeedAi.None,
    val weekly: Int = 0,
    val lastWeek: Int = 0,
    val favourites: Int = 0,
    val favourite: Boolean = false,
)

enum class FeedAi { None, Contains, Full }

fun isAiTag(name: String): Boolean = AiTagPattern.containsMatchIn(name)

private val AiTagPattern = Regex("fully\\s*ai|contains\\s*ai", RegexOption.IGNORE_CASE)

enum class FeedInstall { Zip, Link, Web, Pack }

data class PackItem(
    val id: String,
    val isLink: Boolean,
    val name: String,
    val moduleId: String?,
    val version: String?,
    val size: Long?,
    val icon: String?,
    val link: String?,
    val zipUrl: String? = null,
)

enum class FeedKind { Look, Player, Source, Other }

enum class StoreChart(val wire: String) {
    TopPicks("top_picks"),
    Popular("popular"),
    MustHave("must_have"),
    HiRes("hi_res"),
    Minigames("minigame"),
    Trending("trending"),
    Favourited("favourited"),
    Newest("newest"),
    ;

    val isCollection: Boolean get() = this == MustHave || this == HiRes || this == Minigames

    companion object {
        fun fromWire(wire: String?): StoreChart? = entries.firstOrNull { it.wire == wire }
    }
}

data class FeedPerson(val name: String, val avatar: String?, val member: Boolean = true, val invite: String? = null)

fun FeedResult.Modules.withFavourite(postId: String, on: Boolean, count: Int): FeedResult.Modules {
    fun List<FeedModule>.swap() = map { if (it.id == postId) it.copy(favourite = on, favourites = count) else it }
    return copy(
        modules = modules.swap(),
        chart = chart.swap(),
        popular = popular.swap(),
        collections = collections.mapValues { it.value.swap() },
        trending = trending.swap(),
        favourited = favourited.swap(),
        newest = newest.swap(),
        best = best.mapValues { it.value.swap() },
    )
}

sealed interface FeedResult {
    data class Modules(
        val person: FeedPerson? = null,
        val modules: List<FeedModule>,
        val chart: List<FeedModule> = emptyList(),
        val categories: List<String> = emptyList(),
        val popular: List<FeedModule> = emptyList(),
        val collections: Map<StoreChart, List<FeedModule>> = emptyMap(),
        val trending: List<FeedModule> = emptyList(),
        val favourited: List<FeedModule> = emptyList(),
        val newest: List<FeedModule> = emptyList(),
        val best: Map<FeedKind, List<FeedModule>> = emptyMap(),
    ) : FeedResult

    data object Empty : FeedResult
    data object Offline : FeedResult
}

object ModuleFeed {

    private val client by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /** Load and merge all configured open catalog URLs into one store feed page */
    suspend fun loadCatalogs(
        urls: List<String>,
        favourites: Set<String>,
    ): FeedResult = withContext(Dispatchers.IO) {
        if (urls.isEmpty()) return@withContext FeedResult.Empty
        val collected = LinkedHashMap<String, FeedModule>()
        val categories = LinkedHashSet<String>()
        val chartIds = mutableListOf<String>()
        val popularIds = mutableListOf<String>()
        val trendingIds = mutableListOf<String>()
        val favouritedIds = mutableListOf<String>()
        val collectionsIds = mutableMapOf<StoreChart, MutableList<String>>()
        var anyLoaded = false

        for (rawUrl in urls) {
            val url = rawUrl.trim()
            if (url.isEmpty()) continue
            runCatching {
                val body = client.newCall(Request.Builder().url(url).header("User-Agent", "iTune").build()).execute().use { res ->
                    if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
                    res.body?.string().orEmpty()
                }
                val json = JSONObject(body)
                val parsed = parseCatalogJson(json, sourceUrl = url)
                anyLoaded = true
                parsed.modules.forEach { mod ->
                    val isFav = mod.id in favourites
                    collected[mod.id] = mod.copy(
                        favourite = isFav,
                        favourites = mod.favourites + if (isFav && !mod.favourite) 1 else 0,
                    )
                }
                categories.addAll(parsed.categories)
                chartIds.addAll(parsed.chart.map { it.id })
                popularIds.addAll(parsed.popular.map { it.id })
                trendingIds.addAll(parsed.trending.map { it.id })
                favouritedIds.addAll(parsed.favourited.map { it.id })
                parsed.collections.forEach { (chart, list) ->
                    collectionsIds.getOrPut(chart) { mutableListOf() }.addAll(list.map { it.id })
                }
            }
        }

        if (!anyLoaded) return@withContext FeedResult.Offline
        val all = collected.values.toList()
        if (all.isEmpty()) return@withContext FeedResult.Empty

        val byId = all.associateBy { it.id }
        fun resolve(ids: List<String>) = ids.distinct().mapNotNull { byId[it] }

        val chart = resolve(chartIds).ifEmpty { all.take(5) }
        val popular = resolve(popularIds).ifEmpty { all.sortedByDescending { it.downloads }.take(20) }
        val trending = resolve(trendingIds).ifEmpty {
            all.sortedWith(compareByDescending<FeedModule> { it.weekly }.thenByDescending { it.downloads }).take(20)
        }
        val favourited = resolve(favouritedIds).ifEmpty {
            all.sortedWith(compareByDescending<FeedModule> { it.favourites }.thenByDescending { it.favourite }).take(20)
        }
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60_000L
        val newest = all.filter { (it.updated ?: 0L) >= weekAgo }.sortedByDescending { it.updated }.take(30)
            .ifEmpty { all.sortedByDescending { it.updated ?: 0L }.take(10) }

        val collections = StoreChart.entries.filter { it.isCollection }.associateWith { chartKey ->
            resolve(collectionsIds[chartKey].orEmpty()).ifEmpty {
                when (chartKey) {
                    StoreChart.MustHave -> all.filter { m -> m.tags.any { it.contains("must", true) || it.contains("essential", true) } }
                    StoreChart.HiRes -> all.filter { m -> m.tags.any { it.contains("hi-res", true) || it.contains("lossless", true) || it.contains("flac", true) } }
                    StoreChart.Minigames -> all.filter { m -> m.tags.any { it.contains("game", true) } || m.category.equals("minigames", true) }
                    else -> emptyList()
                }
            }
        }
        val best = listOf(FeedKind.Source, FeedKind.Look).associateWith { kind ->
            all.filter { it.kind == kind }.sortedWith(compareByDescending<FeedModule> { it.downloads }.thenByDescending { it.updated ?: 0L }).take(3)
        }
        val finalCategories = categories.ifEmpty {
            all.flatMap { it.tags }.filterNot(::isAiTag).distinct().take(12)
        }.toList()

        FeedResult.Modules(
            modules = all,
            chart = chart,
            categories = finalCategories,
            popular = popular,
            collections = collections,
            trending = trending,
            favourited = favourited,
            newest = newest,
            best = best,
        )
    }

    /** Download a direct zip/pack/module URL into cache for local inspection and installation */
    suspend fun downloadFile(context: Context, url: String, fileNameHint: String): File? = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "module_browser").apply { mkdirs() }
        val safeName = fileNameHint.replace(Regex("[^A-Za-z0-9._-]"), "-").take(80).ifBlank { "module.zip" }
        val target = File(folder, safeName)
        runCatching {
            client.newCall(Request.Builder().url(url).header("User-Agent", "iTune").build()).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val input = res.body?.byteStream() ?: return@use null
                val buffer = ByteArray(16 * 1024)
                var written = 0L
                val ok = target.outputStream().use { out ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) return@use true
                        written += n
                        if (written > MaxZipBytes) return@use false
                        out.write(buffer, 0, n)
                    }
                    @Suppress("UNREACHABLE_CODE")
                    false
                }
                if (!ok) {
                    target.delete()
                    null
                } else target
            }
        }.getOrNull()
    }

    /** Parses either the rich store feed schema or a simple catalog.json schema */
    fun parseCatalogJson(body: JSONObject, sourceUrl: String = ""): FeedResult.Modules {
        val modules = modulesOf(body, sourceUrl)
        val byId = modules.associateBy { it.id }
        fun idsOf(array: JSONArray?) = array?.let { ids -> (0 until ids.length()).mapNotNull { byId[ids.optString(it)] } }.orEmpty()
        val chart = idsOf(body.optJSONArray("chart"))
        val lists = body.optJSONObject("collections")
        val collections = StoreChart.entries
            .filter { it.isCollection }
            .associateWith { idsOf(lists?.optJSONArray(it.wire)) }
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60_000L
        val newest = modules.filter { (it.updated ?: 0L) >= weekAgo }.sortedByDescending { it.updated }.take(30)
        val best = listOf(FeedKind.Source, FeedKind.Look).associateWith { kind ->
            modules.filter { it.kind == kind }.sortedWith(compareByDescending<FeedModule> { it.downloads }.thenByDescending { it.updated ?: 0L }).take(3)
        }
        return FeedResult.Modules(
            modules = modules,
            chart = chart,
            categories = body.optJSONArray("categories")?.let { names -> (0 until names.length()).map { names.optString(it) } }.orEmpty().filter { it.isNotBlank() },
            popular = idsOf(body.optJSONArray("popular")),
            collections = collections,
            trending = idsOf(body.optJSONArray("trending")),
            favourited = idsOf(body.optJSONArray("favourited")),
            newest = newest,
            best = best,
        )
    }

    private fun packItemOf(item: JSONObject?): PackItem? {
        val id = item?.optString("id")?.takeIf { it.isNotBlank() } ?: return null
        val url = item.optString("link").ifBlank { item.optString("url") }.takeIf { it.startsWith("http") }
        val zip = item.optString("zip").ifBlank { item.optString("zipUrl") }.takeIf { it.startsWith("http") }
        return PackItem(
            id = id,
            isLink = item.optString("kind").equals("link", true) || (zip == null && url != null && !url.endsWith(".zip", true)),
            name = item.optString("name").ifBlank { id },
            moduleId = item.optString("moduleId").takeIf { it.isNotBlank() && !item.isNull("moduleId") },
            version = item.optString("version").takeIf { it.isNotBlank() && !item.isNull("version") },
            size = item.optLong("size", -1).takeIf { it >= 0 && !item.isNull("size") },
            icon = item.optString("icon").takeIf { it.startsWith("http") },
            link = url,
            zipUrl = zip,
        )
    }

    private fun modulesOf(body: JSONObject, sourceUrl: String): List<FeedModule> {
        val modulesArr = body.optJSONArray("modules")
        if (modulesArr != null) {
            return parseModulesArray(modulesArr, sourceUrl)
        }
        val entriesArr = body.optJSONArray("entries")
        if (entriesArr != null) {
            return parseEntriesArray(entriesArr, sourceUrl)
        }
        return emptyList()
    }

    private fun parseEntriesArray(list: JSONArray, sourceUrl: String): List<FeedModule> {
        return (0 until list.length()).mapNotNull { index ->
            val item = list.optJSONObject(index) ?: return@mapNotNull null
            if (item.has("available") && !item.optBoolean("available", true)) return@mapNotNull null
            val assets = item.optJSONArray("assets")
            val firstZipUrl = if (assets != null) {
                (0 until assets.length()).firstNotNullOfOrNull { a ->
                    val ao = assets.optJSONObject(a)
                    val au = ao?.optString("url")?.takeIf { it.startsWith("http") }
                    val fmt = ao?.optString("format")?.lowercase().orEmpty()
                    val name = ao?.optString("name")?.lowercase().orEmpty()
                    if (au != null && (fmt == "zip" || name.endsWith(".zip") || au.endsWith(".zip", true))) au else null
                } ?: assets.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
            } else null
            val firstModuleUrl = item.optJSONArray("modules")?.let { arr ->
                (0 until arr.length()).firstNotNullOfOrNull { i ->
                    arr.optString(i).takeIf { it.startsWith("http") }
                }
            }
            val linkUrl = firstZipUrl ?: firstModuleUrl ?: item.optString("url").takeIf { it.startsWith("http") }
                ?: item.optString("repo").takeIf { it.isNotBlank() }?.let { "https://github.com/$it" }
            val name = item.optString("name").ifBlank { item.optString("repo").substringAfterLast('/') }.ifBlank { "module_$index" }
            val id = item.optString("id").ifBlank {
                (item.optString("repo").ifBlank { name }).lowercase().replace(Regex("[^a-z0-9._-]"), "_")
            }
            val desc = item.optString("description").ifBlank { item.optString("readme") }
            val rawKind = item.optString("kind").lowercase()
            val kind = when (rawKind) {
                "look", "theme", "skin" -> FeedKind.Look
                "player" -> FeedKind.Player
                "source", "audio", "songs" -> FeedKind.Source
                else -> FeedKind.Other
            }
            val install = when {
                firstZipUrl != null || linkUrl?.endsWith(".zip", true) == true -> FeedInstall.Zip
                else -> FeedInstall.Link
            }
            val iconUrl = item.optString("avatar").takeIf { it.startsWith("http") }
                ?: item.optString("image").takeIf { it.startsWith("http") }
            val bannerUrl = item.optString("image").takeIf { it.startsWith("http") }
            val updatedMs = item.optLong("updated", -1L).takeIf { it > 0L }
                ?: item.optString("updatedAt").takeIf { it.isNotBlank() }?.let(::parseIsoStamp)
            FeedModule(
                id = id,
                name = name,
                moduleId = null,
                version = item.optString("version").takeIf { it.isNotBlank() && !item.isNull("version") },
                author = item.optString("author").takeIf { it.isNotBlank() && !item.isNull("author") },
                description = desc,
                blurb = item.optString("description").ifBlank { desc.lineSequence().firstOrNull().orEmpty() }
                    .replace(Regex("[*_`~>#]"), "").trim(),
                kind = kind,
                tags = listOfNotNull(rawKind.takeIf { it.isNotBlank() }?.replaceFirstChar { c -> c.uppercase() }),
                paid = false,
                locked = false,
                icon = iconUrl,
                banner = bannerUrl,
                previews = listOfNotNull(bannerUrl),
                install = install,
                pack = emptyList(),
                link = linkUrl,
                size = null,
                updated = updatedMs,
                postUrl = item.optString("url").ifBlank { linkUrl ?: sourceUrl },
                downloads = item.optInt("downloads", 0).coerceAtLeast(0),
                category = rawKind.takeIf { it.isNotBlank() },
                subcategory = null,
                zipUrl = firstZipUrl,
                ai = FeedAi.None,
                weekly = 0,
                lastWeek = 0,
                favourites = 0,
                favourite = false,
            )
        }
    }

    private fun parseIsoStamp(raw: String): Long? = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            java.time.Instant.parse(raw.trim()).toEpochMilli()
        } else {
            val clean = raw.trim().substringBefore('.').removeSuffix("Z")
            java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }.parse(clean)?.time
        }
    }.getOrNull()

    private fun parseModulesArray(list: JSONArray, sourceUrl: String): List<FeedModule> {
        return (0 until list.length()).mapNotNull { index ->
            val item = list.optJSONObject(index) ?: return@mapNotNull null
            val linkUrl = item.optString("link").ifBlank { item.optString("url") }.ifBlank { item.optString("downloadUrl") }.takeIf { it.startsWith("http") }
            val zipUrl = item.optString("zip").ifBlank { item.optString("zipUrl") }.takeIf { it.startsWith("http") }
            val id = item.optString("id").ifBlank {
                (item.optString("name").ifBlank { linkUrl ?: "mod_$index" }).lowercase().replace(Regex("[^a-z0-9._-]"), "_")
            }
            val desc = item.optString("description")
            val adds = item.optJSONArray("adds")?.let { arr -> (0 until arr.length()).map { arr.optString(it).lowercase() } }.orEmpty()
            val rawKind = item.optString("kind").lowercase().ifBlank {
                when {
                    "player" in adds -> "player"
                    "look" in adds || "theme" in adds || "skin" in adds -> "look"
                    "source" in adds || "audio" in adds || "songs" in adds -> "source"
                    else -> ""
                }
            }
            val installStr = item.optString("install").lowercase()
            val packItems = item.optJSONArray("pack")?.let { items ->
                (0 until items.length()).mapNotNull { packItemOf(items.optJSONObject(it)) }
            }.orEmpty()
            val install = when {
                installStr == "pack" || packItems.isNotEmpty() -> FeedInstall.Pack
                installStr == "web" -> FeedInstall.Web
                installStr == "zip" || zipUrl != null || linkUrl?.endsWith(".zip", true) == true -> FeedInstall.Zip
                else -> FeedInstall.Link
            }
            val tags = buildList {
                item.optJSONArray("tags")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.forEach(::add) }
                if (isEmpty()) {
                    item.optString("category").takeIf { it.isNotBlank() }?.let(::add)
                    adds.take(2).forEach { add(it.replaceFirstChar { c -> c.uppercase() }) }
                }
            }
            FeedModule(
                id = id,
                name = item.optString("name").ifBlank { id },
                moduleId = item.optString("moduleId").takeIf { it.isNotBlank() && !item.isNull("moduleId") },
                version = item.optString("version").takeIf { it.isNotBlank() && !item.isNull("version") },
                author = item.optString("author").takeIf { it.isNotBlank() && !item.isNull("author") },
                description = desc,
                blurb = desc.replace(Regex("[*_`~>#]"), "").trim(),
                kind = when (rawKind) {
                    "look", "theme", "skin" -> FeedKind.Look
                    "player" -> FeedKind.Player
                    "source", "audio", "songs" -> FeedKind.Source
                    else -> FeedKind.Other
                },
                tags = tags,
                paid = item.optBoolean("paid", false),
                locked = false, // Open store: zero locked gates
                icon = item.optString("icon").takeIf { it.startsWith("http") },
                banner = item.optString("banner").takeIf { it.startsWith("http") },
                previews = item.optJSONArray("previews")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it.startsWith("http") }
                }.orEmpty(),
                install = install,
                pack = packItems,
                link = linkUrl,
                size = item.optLong("size", -1).takeIf { it >= 0 && !item.isNull("size") },
                updated = item.optLong("updated", -1).takeIf { it > 0 },
                postUrl = item.optString("postUrl").ifBlank { item.optString("repo") }.ifBlank { linkUrl ?: sourceUrl },
                downloads = item.optInt("downloads", 0).coerceAtLeast(0),
                category = item.optString("category").takeIf { it.isNotBlank() && !item.isNull("category") },
                subcategory = item.optString("subcategory").takeIf { it.isNotBlank() && !item.isNull("subcategory") },
                zipUrl = zipUrl ?: linkUrl?.takeIf { it.endsWith(".zip", true) },
                ai = when (item.optString("ai").lowercase()) {
                    "full" -> FeedAi.Full
                    "contains" -> FeedAi.Contains
                    else -> FeedAi.None
                },
                weekly = item.optInt("weekly", 0).coerceAtLeast(0),
                lastWeek = item.optInt("lastWeek", 0).coerceAtLeast(0),
                favourites = item.optInt("favourites", 0).coerceAtLeast(0),
                favourite = item.optBoolean("favourite", false),
            )
        }
    }

    private const val MaxZipBytes = 48L * 1024 * 1024
}

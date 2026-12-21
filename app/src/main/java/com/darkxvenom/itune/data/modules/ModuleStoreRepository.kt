/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.data.modules

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.sources.PlaybackSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Open module hub and store repository.
 * Installs open catalogs, GitHub release packages, direct ZIP/JSON/JS URLs, and local files
 * with zero account or signature gates.
 */
object ModuleStoreRepository {
    private const val PREFS_NAME = "itune_module_store_prefs"
    private const val KEY_INSTALLED = "installed_modules_v1"
    private const val KEY_FAVOURITES = "favourite_modules_v1"

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile private var prefs: SharedPreferences? = null
    @Volatile private var modulesDir: File? = null

    private val _installed = MutableStateFlow<List<InstalledModuleRecord>>(emptyList())
    val installed: StateFlow<List<InstalledModuleRecord>> = _installed.asStateFlow()

    private val _catalog = MutableStateFlow<List<StoreModuleItem>>(emptyList())
    val catalog: StateFlow<List<StoreModuleItem>> = _catalog.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _favourites = MutableStateFlow<Set<String>>(emptySet())
    val favourites: StateFlow<Set<String>> = _favourites.asStateFlow()

    private val _activeSkin = MutableStateFlow<ModuleSkinManifest?>(null)
    val activeSkin: StateFlow<ModuleSkinManifest?> = _activeSkin.asStateFlow()

    private val _menuActions = MutableStateFlow<List<ModuleMenuActionItem>>(emptyList())
    val menuActions: StateFlow<List<ModuleMenuActionItem>> = _menuActions.asStateFlow()

    val defaultBuiltInSkin = ModuleSkinManifest(
        id = "builtin_obsidian_glass",
        name = "Obsidian Glass",
        author = "iTune",
        version = "1.0",
        description = "Frosted glass controls, cover-matched glow, and canvas art support.",
        accentColorHex = 0xFFFA2D48L,
        backgroundColorHex = 0xFF0A0A0EL,
        surfaceColorHex = 0xFF1A1A22L,
        useCoverAmbient = true,
        useCanvasArtwork = true,
        coverShape = "Rounded",
        coverCornerDp = 24,
        showLyricsStrip = true,
        showQualityBadge = true,
        frostedControls = true,
    )

    fun ensureInit(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val app = context.applicationContext
            val p = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = p
            modulesDir = File(app.filesDir, "installed_modules").apply { mkdirs() }
            _favourites.value = p.getStringSet(KEY_FAVOURITES, emptySet())?.toSet().orEmpty()
            _installed.value = decodeInstalled(p.getString(KEY_INSTALLED, "[]").orEmpty())
            rebuildDerivedState()
        }
    }

    fun availableSkins(): List<ModuleSkinManifest> {
        val fromModules = _installed.value
            .filter { it.enabled && it.skin != null }
            .mapNotNull { it.skin }
        return if (fromModules.isEmpty()) listOf(defaultBuiltInSkin) else fromModules + defaultBuiltInSkin
    }

    fun selectActiveSkin(context: Context, skinId: String) {
        ensureInit(context)
        SettingsStore.setString(context, SettingsStore.KEY_ACTIVE_MODULE_SKIN_ID, skinId)
        rebuildDerivedState()
    }

    fun toggleModuleEnabled(context: Context, moduleId: String, enabled: Boolean) {
        ensureInit(context)
        val updated = _installed.value.map {
            if (it.id == moduleId) it.copy(enabled = enabled) else it
        }
        saveInstalled(updated)
    }

    fun removeModule(context: Context, moduleId: String) {
        ensureInit(context)
        val victim = _installed.value.firstOrNull { it.id == moduleId }
        victim?.localPath?.let { path -> runCatching { File(path).deleteRecursively() } }
        saveInstalled(_installed.value.filterNot { it.id == moduleId })
    }

    fun toggleFavourite(context: Context, moduleId: String) {
        ensureInit(context)
        val next = _favourites.value.toMutableSet()
        if (!next.add(moduleId)) next.remove(moduleId)
        _favourites.value = next
        prefs?.edit()?.putStringSet(KEY_FAVOURITES, next)?.apply()
    }

    /** Called by ModuleManager so player/nav/menu surfaces stay in sync with every installed module. */
    fun syncFromManager(context: Context, records: List<InstalledModuleRecord>) {
        ensureInit(context)
        saveInstalled(records)
    }

    fun updateSkinSettings(context: Context, skin: ModuleSkinManifest) {
        ensureInit(context)
        val existing = _installed.value.firstOrNull { it.id == skin.id }
        if (existing != null) {
            saveInstalled(_installed.value.map { if (it.id == skin.id) it.copy(skin = skin) else it })
        } else {
            val record = InstalledModuleRecord(
                id = skin.id,
                name = skin.name,
                author = skin.author,
                version = skin.version,
                description = skin.description,
                kind = ModuleKind.LOOK,
                enabled = true,
                skin = skin,
            )
            saveInstalled(listOf(record) + _installed.value)
        }
        SettingsStore.setString(context, SettingsStore.KEY_ACTIVE_MODULE_SKIN_ID, skin.id)
        rebuildDerivedState()
    }

    suspend fun refreshCatalogs(context: Context) = withContext(Dispatchers.IO) {
        ensureInit(context)
        _loading.value = true
        _statusMessage.value = null
        try {
            val urls = parseCatalogUrls(SettingsStore.state.value.moduleCatalogUrls)
            val collected = LinkedHashMap<String, StoreModuleItem>()
            for (url in urls) {
                runCatching {
                    val items = fetchCatalogFromUrl(url)
                    items.forEach { collected[it.id] = it }
                }.onFailure { err ->
                    _statusMessage.value = "Could not load catalog: ${err.message ?: "network error"}"
                }
            }
            _catalog.value = collected.values.toList()
        } finally {
            _loading.value = false
        }
    }

    suspend fun installFromUrl(context: Context, rawUrl: String): Result<InstalledModuleRecord> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            runCatching {
                val url = rawUrl.trim()
                require(url.startsWith("http://") || url.startsWith("https://")) {
                    "Enter a valid http(s) module, JSON catalog, or GitHub URL."
                }
                val resolvedUrl = resolveGitHubReleaseAssetIfNeeded(url)
                val lower = resolvedUrl.lowercase()

                when {
                    lower.endsWith(".zip") -> installZipFromUrl(context, resolvedUrl)
                    lower.endsWith(".js") -> installScriptModule(context, resolvedUrl)
                    else -> {
                        val body = fetchText(resolvedUrl)
                        val trimmed = body.trim()
                        val json = JSONObject(trimmed)
                        when {
                            json.has("modules") -> {
                                val existing = SettingsStore.state.value.moduleCatalogUrls
                                val merged = (parseCatalogUrls(existing) + resolvedUrl).distinct().joinToString("\n")
                                SettingsStore.setString(context, SettingsStore.KEY_MODULE_CATALOG_URLS, merged)
                                val parsed = parseCatalogJson(json)
                                _catalog.value = (parsed + _catalog.value).distinctBy { it.id }
                                val first = parsed.firstOrNull()
                                InstalledModuleRecord(
                                    id = "catalog_${resolvedUrl.hashCode()}",
                                    name = first?.name?.let { "$it Catalog" } ?: "Module Catalog",
                                    author = "Open Catalog",
                                    version = "${parsed.size} items",
                                    description = "Added open module catalog from $resolvedUrl",
                                    kind = ModuleKind.PACK,
                                    sourceUrl = resolvedUrl,
                                    enabled = true,
                                )
                            }
                            json.keys().asSequence().any { it.startsWith("category:") } -> {
                                registerExternalSource(context, resolvedUrl, json.optString("name").ifBlank { "Source Module Index" })
                                InstalledModuleRecord(
                                    id = "source_index_${resolvedUrl.hashCode()}",
                                    name = json.optString("name").ifBlank { "Source Module Index" },
                                    author = json.optString("author").ifBlank { "Community" },
                                    version = json.optString("version").ifBlank { "1.0" },
                                    description = "Registered source index for live playback.",
                                    kind = ModuleKind.SOURCE,
                                    sourceUrl = resolvedUrl,
                                    enabled = true,
                                )
                            }
                            else -> {
                                val skin = parseSkinJson(json, fallbackId = "skin_${resolvedUrl.hashCode()}")
                                val record = InstalledModuleRecord(
                                    id = skin.id,
                                    name = skin.name,
                                    author = skin.author,
                                    version = skin.version,
                                    description = skin.description,
                                    kind = if (json.optString("kind").equals("player", true)) ModuleKind.PLAYER else ModuleKind.LOOK,
                                    sourceUrl = resolvedUrl,
                                    iconUrl = json.optString("icon").takeIf { it.startsWith("https://") },
                                    enabled = true,
                                    skin = skin,
                                )
                                saveInstalled(listOf(record) + _installed.value.filterNot { it.id == record.id })
                                SettingsStore.setString(context, SettingsStore.KEY_ACTIVE_MODULE_SKIN_ID, skin.id)
                                rebuildDerivedState()
                                record
                            }
                        }
                    }
                }
            }
        }

    suspend fun installFromStoreItem(context: Context, item: StoreModuleItem): Result<InstalledModuleRecord> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            val targetUrl = item.downloadUrl.ifBlank { item.repoUrl }
            if (targetUrl.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Module has no download link."))
            }
            installFromUrl(context, targetUrl).map { rec ->
                val enriched = rec.copy(
                    id = item.id.ifBlank { rec.id },
                    name = item.name.ifBlank { rec.name },
                    author = item.author.ifBlank { rec.author },
                    version = item.version.ifBlank { rec.version },
                    description = item.description.ifBlank { rec.description },
                    kind = item.kind,
                    iconUrl = item.iconUrl ?: rec.iconUrl,
                )
                saveInstalled(listOf(enriched) + _installed.value.filterNot { it.id == enriched.id || it.id == rec.id })
                enriched
            }
        }

    suspend fun installFromLocalUri(context: Context, uri: Uri, displayName: String? = null): Result<InstalledModuleRecord> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            runCatching {
                val resolver = context.contentResolver
                val name = displayName.orEmpty().ifBlank { uri.lastPathSegment.orEmpty().ifBlank { "module.zip" } }
                resolver.openInputStream(uri)?.use { input ->
                    if (name.endsWith(".json", ignoreCase = true)) {
                        val text = input.bufferedReader().readText()
                        val json = JSONObject(text)
                        val skin = parseSkinJson(json, fallbackId = "local_${System.currentTimeMillis()}")
                        val record = InstalledModuleRecord(
                            id = skin.id,
                            name = skin.name,
                            author = skin.author,
                            version = skin.version,
                            description = skin.description,
                            kind = ModuleKind.LOOK,
                            enabled = true,
                            skin = skin,
                        )
                        saveInstalled(listOf(record) + _installed.value.filterNot { it.id == record.id })
                        SettingsStore.setString(context, SettingsStore.KEY_ACTIVE_MODULE_SKIN_ID, skin.id)
                        rebuildDerivedState()
                        record
                    } else {
                        installZipStream(context, input, sourceUrl = "", fallbackName = name.substringBeforeLast('.'))
                    }
                } ?: error("Unable to open selected file.")
            }
        }

    private suspend fun installScriptModule(context: Context, url: String): InstalledModuleRecord {
        val name = url.substringAfterLast('/').substringBefore('?').removeSuffix(".js").ifBlank { "Script Source" }
        registerExternalSource(context, url, name)
        val record = InstalledModuleRecord(
            id = "script_${url.hashCode()}",
            name = name,
            author = "Community",
            version = "1.0",
            description = "Installed JavaScript playback source module.",
            kind = ModuleKind.SOURCE,
            sourceUrl = url,
            enabled = true,
        )
        saveInstalled(listOf(record) + _installed.value.filterNot { it.id == record.id })
        return record
    }

    private suspend fun registerExternalSource(context: Context, url: String, label: String) {
        PlaybackSources.ensureInit(context)
        runCatching {
            val discovered = PlaybackSources.discoverAddons(url).getOrNull()
            if (!discovered.isNullOrEmpty()) {
                PlaybackSources.installAddons(discovered)
            }
        }
        val registry = com.darkxvenom.itune.data.sources.SourceRegistry
        val alreadyPresent = registry.configs.value.any { it.baseUrl.equals(url, ignoreCase = true) }
        if (!alreadyPresent) {
            registry.add(
                com.darkxvenom.itune.data.sources.SourceConfig(
                    kind = com.darkxvenom.itune.data.sources.SourceKind.CUSTOM_MODULE,
                    label = label,
                    baseUrl = url,
                    enabled = true,
                ),
            )
        }
    }

    private fun installZipFromUrl(context: Context, url: String): InstalledModuleRecord {
        val req = Request.Builder().url(url).build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} downloading module archive")
            val stream = resp.body?.byteStream() ?: error("Empty archive response")
            val fallbackName = url.substringAfterLast('/').substringBefore('?').substringBeforeLast('.').ifBlank { "module" }
            return installZipStream(context, stream, sourceUrl = url, fallbackName = fallbackName)
        }
    }

    private fun installZipStream(
        context: Context,
        input: InputStream,
        sourceUrl: String,
        fallbackName: String,
    ): InstalledModuleRecord {
        val baseDir = modulesDir ?: File(context.filesDir, "installed_modules").apply { mkdirs() }
        val safeFolder = fallbackName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "module" }
        val destDir = File(baseDir, "${safeFolder}_${System.currentTimeMillis()}").apply { mkdirs() }
        val canonicalRoot = destDir.canonicalPath + File.separator

        var manifestJson: JSONObject? = null
        var skinJson: JSONObject? = null

        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                    entry = zis.nextEntry
                    continue
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { zis.copyTo(it) }
                    val fileName = outFile.name.lowercase()
                    if (fileName == "manifest.json" && manifestJson == null) {
                        manifestJson = runCatching { JSONObject(outFile.readText()) }.getOrNull()
                    } else if ((fileName == "skin.json" || fileName == "player.json" || fileName == "look.json") && skinJson == null) {
                        skinJson = runCatching { JSONObject(outFile.readText()) }.getOrNull()
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val combined = skinJson ?: manifestJson
        val skin = combined?.let { parseSkinJson(it, fallbackId = manifestJson?.optString("id")?.ifBlank { null } ?: safeFolder) }
        val id = manifestJson?.optString("id")?.ifBlank { null } ?: skin?.id ?: safeFolder
        val name = manifestJson?.optString("name")?.ifBlank { null } ?: skin?.name ?: fallbackName
        val author = manifestJson?.optString("author")?.ifBlank { null } ?: skin?.author ?: "Community"
        val version = manifestJson?.optString("version")?.ifBlank { null } ?: "1.0"
        val description = manifestJson?.optString("description")?.ifBlank { null } ?: skin?.description.orEmpty()
        val kind = ModuleKind.fromRaw(manifestJson?.optString("kind") ?: manifestJson?.optString("type"))

        val record = InstalledModuleRecord(
            id = id,
            name = name,
            author = author,
            version = version,
            description = description,
            kind = if (kind == ModuleKind.OTHER && skin != null) ModuleKind.LOOK else kind,
            sourceUrl = sourceUrl,
            enabled = true,
            localPath = destDir.absolutePath,
            skin = skin,
        )
        saveInstalled(listOf(record) + _installed.value.filterNot { it.id == record.id })
        if (skin != null) {
            SettingsStore.setString(context, SettingsStore.KEY_ACTIVE_MODULE_SKIN_ID, skin.id)
        }
        rebuildDerivedState()
        return record
    }

    private fun resolveGitHubReleaseAssetIfNeeded(url: String): String {
        val match = Regex("^https?://github\\.com/([^/]+)/([^/#?]+)/?(?:[#?].*)?$", RegexOption.IGNORE_CASE).find(url)
            ?: return url
        val owner = match.groupValues[1]
        val repo = match.groupValues[2].removeSuffix(".git")
        val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        return runCatching {
            val json = JSONObject(fetchText(apiUrl))
            val assets = json.optJSONArray("assets") ?: return url
            val preferred = (0 until assets.length())
                .mapNotNull { assets.optJSONObject(it) }
                .firstOrNull { asset ->
                    val n = asset.optString("name").lowercase()
                    n.endsWith(".zip") || n.endsWith(".js") || n.endsWith(".json")
                }
            preferred?.optString("browser_download_url")?.takeIf { it.startsWith("https://") } ?: url
        }.getOrDefault(url)
    }

    private fun fetchCatalogFromUrl(url: String): List<StoreModuleItem> {
        val json = JSONObject(fetchText(url))
        return parseCatalogJson(json)
    }

    private fun parseCatalogJson(root: JSONObject): List<StoreModuleItem> {
        val arr = root.optJSONArray("modules") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val url = obj.optString("url").ifBlank { obj.optString("downloadUrl") }.ifBlank { obj.optString("link") }
            val id = obj.optString("id").ifBlank { url.hashCode().toString() }
            if (url.isBlank()) return@mapNotNull null
            val tags = obj.optJSONArray("tags")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf(String::isNotBlank) } }.orEmpty()
            val previews = obj.optJSONArray("previews")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.startsWith("https://") } } }.orEmpty()
            val kind = ModuleKind.fromRaw(obj.optString("kind").ifBlank { tags.firstOrNull() })
            val installKind = when (obj.optString("install").lowercase()) {
                "zip" -> ModuleInstallKind.ZIP
                "script", "js" -> ModuleInstallKind.SCRIPT
                "skin", "look" -> ModuleInstallKind.SKIN
                "pack" -> ModuleInstallKind.PACK
                else -> if (url.endsWith(".zip", true)) ModuleInstallKind.ZIP else ModuleInstallKind.LINK
            }
            StoreModuleItem(
                id = id,
                name = obj.optString("name").ifBlank { id },
                author = obj.optString("author").ifBlank { "Community" },
                version = obj.optString("version").ifBlank { "1.0" },
                description = obj.optString("description"),
                kind = kind,
                installKind = installKind,
                downloadUrl = url,
                repoUrl = obj.optString("repo").ifBlank { obj.optString("postUrl") }.ifBlank { url },
                iconUrl = obj.optString("icon").takeIf { it.startsWith("https://") },
                bannerUrl = obj.optString("banner").takeIf { it.startsWith("https://") },
                previews = previews,
                tags = tags,
                sizeBytes = obj.optLong("size", -1L).takeIf { it >= 0L },
                updatedAtMs = obj.optLong("updated", -1L).takeIf { it > 0L },
            )
        }
    }

    private fun parseSkinJson(obj: JSONObject, fallbackId: String): ModuleSkinManifest {
        val colors = obj.optJSONObject("colors") ?: obj
        val player = obj.optJSONObject("player") ?: obj
        val nav = obj.optJSONObject("navBar") ?: obj.optJSONObject("navbar")

        val actions = obj.optJSONArray("menuActions")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val item = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = item.optString("title").takeIf(String::isNotBlank) ?: return@mapNotNull null
                ModuleMenuActionItem(
                    id = item.optString("id").ifBlank { "act_$i" },
                    title = title,
                    urlTemplate = item.optString("url"),
                    searchTemplate = item.optString("search"),
                )
            }
        }.orEmpty()

        val tabs = nav?.optJSONArray("tabs")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val item = arr.optJSONObject(i) ?: return@mapNotNull null
                val route = item.optString("route").takeIf(String::isNotBlank) ?: return@mapNotNull null
                ModuleNavTabConfig(
                    route = route,
                    label = item.optString("label").ifBlank { route },
                )
            }
        }.orEmpty()

        return ModuleSkinManifest(
            id = obj.optString("id").ifBlank { fallbackId },
            name = obj.optString("name").ifBlank { "Custom Look" },
            author = obj.optString("author").ifBlank { "Community" },
            version = obj.optString("version").ifBlank { "1.0" },
            description = obj.optString("description"),
            accentColorHex = parseHexColor(colors.optString("accent"), 0xFFFA2D48L),
            backgroundColorHex = parseHexColor(colors.optString("background"), 0xFF0A0A0EL),
            surfaceColorHex = parseHexColor(colors.optString("surface"), 0xFF1A1A20L),
            textColorHex = parseHexColor(colors.optString("text"), 0xFFFFFFFFL),
            secondaryTextHex = parseHexColor(colors.optString("secondaryText"), 0xB3FFFFFFL),
            useCoverAmbient = player.optBoolean("useCoverAmbient", true),
            useCanvasArtwork = player.optBoolean("useCanvasArtwork", true),
            coverShape = player.optString("coverShape").ifBlank { "Rounded" },
            coverCornerDp = player.optInt("coverCornerDp", 20).coerceIn(0, 48),
            showLyricsStrip = player.optBoolean("showLyricsStrip", true),
            showQualityBadge = player.optBoolean("showQualityBadge", true),
            showVolumeSlider = player.optBoolean("showVolumeSlider", false),
            frostedControls = player.optBoolean("frostedControls", true),
            centerAlignInfo = player.optBoolean("centerAlignInfo", false),
            navBarStyle = nav?.optString("style")?.ifBlank { null } ?: "Floating",
            navBarCornerDp = nav?.optInt("cornerDp", 28)?.coerceIn(0, 40) ?: 28,
            navBarHeightDp = nav?.optInt("heightDp", 58)?.coerceIn(48, 72) ?: 58,
            navBarShowLabels = nav?.optBoolean("showLabels", true) ?: true,
            navBarTabs = tabs,
            menuActions = actions,
        )
    }

    private fun parseHexColor(raw: String?, fallback: Long): Long {
        if (raw.isNullOrBlank()) return fallback
        val clean = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return runCatching {
            when (clean.length) {
                6 -> ("FF$clean").toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
        }.getOrDefault(fallback)
    }

    private fun fetchText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.string() ?: error("Empty response")
        }
    }

    private fun parseCatalogUrls(raw: String): List<String> =
        raw.split('\n', ',', ';')
            .map { it.trim() }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()

    private fun saveInstalled(list: List<InstalledModuleRecord>) {
        _installed.value = list
        prefs?.edit()?.putString(KEY_INSTALLED, encodeInstalled(list))?.apply()
        rebuildDerivedState()
    }

    private fun rebuildDerivedState() {
        val activeId = SettingsStore.state.value.activeModuleSkinId
        val enabledSkins = _installed.value.filter { it.enabled && it.skin != null }.mapNotNull { it.skin }
        _activeSkin.value = enabledSkins.firstOrNull { it.id == activeId }
            ?: enabledSkins.firstOrNull()
            ?: defaultBuiltInSkin
        _menuActions.value = _installed.value
            .filter { it.enabled }
            .flatMap { it.skin?.menuActions.orEmpty() }
    }

    private fun encodeInstalled(list: List<InstalledModuleRecord>): String {
        val arr = JSONArray()
        list.forEach { rec ->
            val obj = JSONObject()
                .put("id", rec.id)
                .put("name", rec.name)
                .put("author", rec.author)
                .put("version", rec.version)
                .put("description", rec.description)
                .put("kind", rec.kind.name)
                .put("sourceUrl", rec.sourceUrl)
                .put("iconUrl", rec.iconUrl.orEmpty())
                .put("enabled", rec.enabled)
                .put("localPath", rec.localPath.orEmpty())
                .put("installedAtMs", rec.installedAtMs)
            rec.skin?.let { s ->
                obj.put(
                    "skin",
                    JSONObject()
                        .put("id", s.id)
                        .put("name", s.name)
                        .put("author", s.author)
                        .put("version", s.version)
                        .put("description", s.description)
                        .put("accent", "%08X".format(s.accentColorHex))
                        .put("background", "%08X".format(s.backgroundColorHex))
                        .put("surface", "%08X".format(s.surfaceColorHex))
                        .put("text", "%08X".format(s.textColorHex))
                        .put("secondaryText", "%08X".format(s.secondaryTextHex))
                        .put("useCoverAmbient", s.useCoverAmbient)
                        .put("useCanvasArtwork", s.useCanvasArtwork)
                        .put("coverShape", s.coverShape)
                        .put("coverCornerDp", s.coverCornerDp)
                        .put("showLyricsStrip", s.showLyricsStrip)
                        .put("showQualityBadge", s.showQualityBadge)
                        .put("showVolumeSlider", s.showVolumeSlider)
                        .put("frostedControls", s.frostedControls)
                        .put("centerAlignInfo", s.centerAlignInfo)
                        .put(
                            "navBar",
                            JSONObject()
                                .put("style", s.navBarStyle)
                                .put("cornerDp", s.navBarCornerDp)
                                .put("heightDp", s.navBarHeightDp)
                                .put("showLabels", s.navBarShowLabels),
                        )
                        .put(
                            "menuActions",
                            JSONArray().apply {
                                s.menuActions.forEach { a ->
                                    put(
                                        JSONObject()
                                            .put("id", a.id)
                                            .put("title", a.title)
                                            .put("url", a.urlTemplate)
                                            .put("search", a.searchTemplate),
                                    )
                                }
                            },
                        ),
                )
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeInstalled(raw: String): List<InstalledModuleRecord> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val skin = obj.optJSONObject("skin")?.let { parseSkinJson(it, id) }
            InstalledModuleRecord(
                id = id,
                name = obj.optString("name").ifBlank { id },
                author = obj.optString("author").ifBlank { "Community" },
                version = obj.optString("version").ifBlank { "1.0" },
                description = obj.optString("description"),
                kind = runCatching { ModuleKind.valueOf(obj.optString("kind")) }.getOrDefault(ModuleKind.OTHER),
                sourceUrl = obj.optString("sourceUrl"),
                iconUrl = obj.optString("iconUrl").takeIf(String::isNotBlank),
                enabled = obj.optBoolean("enabled", true),
                localPath = obj.optString("localPath").takeIf(String::isNotBlank),
                installedAtMs = obj.optLong("installedAtMs", System.currentTimeMillis()),
                skin = skin,
            )
        }
    }.getOrDefault(emptyList())
}

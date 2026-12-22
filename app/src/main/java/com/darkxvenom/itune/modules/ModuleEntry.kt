// unified module manager & registry backing the Store, Manager hub, Category shelves, Detail pages, Options, Packs, and Looks

package com.darkxvenom.itune.modules

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.modules.InstalledModuleRecord
import com.darkxvenom.itune.data.modules.ModuleKind
import com.darkxvenom.itune.data.modules.ModuleMenuActionItem
import com.darkxvenom.itune.data.modules.ModuleNavTabConfig
import com.darkxvenom.itune.data.modules.ModuleSkinManifest
import com.darkxvenom.itune.data.modules.ModuleStoreRepository
import com.darkxvenom.itune.data.modules.StoreModuleItem
import com.darkxvenom.itune.data.sources.PlaybackSources
import com.darkxvenom.itune.modules.browser.FeedInstall
import com.darkxvenom.itune.modules.browser.FeedKind
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.FeedResult
import com.darkxvenom.itune.modules.browser.ModuleFeed
import com.darkxvenom.itune.modules.browser.PackItem
import com.darkxvenom.itune.modules.browser.withFavourite
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.LookValues
import com.darkxvenom.itune.modules.skin.ModuleMenu
import com.darkxvenom.itune.modules.skin.ModuleSkin
import com.darkxvenom.itune.modules.skin.SkinParser
import com.darkxvenom.itune.modules.skin.SkinParts
import com.darkxvenom.itune.modules.skin.SkinPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

enum class FieldKind { Toggle, Select, Text }

data class StreamOption(val id: String, val label: String, val description: String = "")

data class ModuleChoice(val id: String, val label: String, val options: List<StreamOption>)

data class FieldRange(val min: Float, val max: Float, val step: Float = 0f, val suffix: String = "")

data class ModuleField(
    val id: String,
    val label: String,
    val kind: FieldKind,
    val default: String = "",
    val description: String = "",
    val options: List<StreamOption> = emptyList(),
    val range: FieldRange? = null,
    val optionLooks: Map<String, Map<String, String>> = emptyMap(),
    val toggleLook: Map<String, String> = emptyMap(),
)

data class ModuleUpdate(val version: String?, val url: String, val stamp: String? = null)

data class ModuleSourceRef(val link: String, val label: String)

sealed interface ModuleOrigin {
    data object BuiltIn : ModuleOrigin
    data class Web(val base: String) : ModuleOrigin
    data class File(val fileName: String) : ModuleOrigin
    data class Pack(
        val packId: String,
        val packName: String,
        val preinstalled: Boolean = false,
        val official: Boolean = false,
    ) : ModuleOrigin
}

data class InstalledPackInfo(
    val packId: String,
    val name: String,
    val version: String,
    val iconPath: String? = null,
    val official: Boolean = false,
    val preinstalled: Boolean = false,
    val providerIds: List<String> = emptyList(),
    val fingerprint: String = "",
)

data class ModuleEntry(
    val id: String,
    val name: String,
    val version: String,
    val author: String?,
    val description: String,
    val adds: Set<ModuleFeature>,
    val category: String? = null,
    val subcategory: String? = null,
    val flairs: List<String> = emptyList(),
    val icon: String? = null,
    val banner: String? = null,
    val enabled: Boolean = true,
    val origin: ModuleOrigin,
    val source: ModuleSourceRef? = null,
    val installedAt: Long = System.currentTimeMillis(),
    val addedAt: Long = System.currentTimeMillis(),
    val checkedAt: Long? = null,
    val update: ModuleUpdate? = null,
    val choices: List<ModuleChoice> = emptyList(),
    val fields: List<ModuleField> = emptyList(),
    val picks: Map<String, String> = emptyMap(),
    val values: Map<String, String> = emptyMap(),
    val look: Map<String, String> = emptyMap(),
    val baseLook: Map<String, String> = emptyMap(),
    val skin: ModuleSkinManifest? = null,
    val parsedSkin: ModuleSkin? = null,
    val hasPlayerLayout: Boolean = false,
    val hasSurface: Boolean = false,
    val localPath: String? = null,
    val coveredBy: String? = null,
) {
    val active: Boolean get() = enabled
    fun adds(feature: ModuleFeature): Boolean = feature in adds
    val removable: Boolean
        get() = origin !is ModuleOrigin.BuiltIn && !(origin is ModuleOrigin.Pack && origin.preinstalled)
    val restyles: Boolean get() = parsedSkin?.restyles == true || look.isNotEmpty() || skin != null
}

/** Result of checking a link, GitHub repo, catalog URL, or local file before confirming installation */
sealed interface LinkCheck {
    data class Ready(
        val id: String,
        val name: String,
        val version: String,
        val author: String?,
        val description: String,
        val adds: Set<ModuleFeature>,
        val category: String? = null,
        val subcategory: String? = null,
        val icon: String? = null,
        val banner: String? = null,
        val fromLabel: String,
        val url: String? = null,
        val localFile: java.io.File? = null,
        val isCatalog: Boolean = false,
        val isPack: Boolean = false,
        val isUpdate: Boolean = false,
        val jsonPayload: String? = null,
    ) : LinkCheck

    data class Failed(val message: String) : LinkCheck
}

object ModuleManager {
    private const val PREFS = "itune_module_manager_v1"
    private const val KEY_ENTRIES = "entries_json"
    private const val KEY_PACKS = "packs_json"
    private const val KEY_FAVS = "favourites_set"
    private const val KEY_ACTIVE_STYLE_PICK = "active_style_pick"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile private var prefs: SharedPreferences? = null
    @Volatile private var modulesDir: File? = null
    @Volatile private var appContext: Context? = null

    private val _entries = MutableStateFlow<List<ModuleEntry>>(emptyList())
    val entries: StateFlow<List<ModuleEntry>> = _entries.asStateFlow()

    private val _packs = MutableStateFlow<List<InstalledPackInfo>>(emptyList())
    val installedPacks: StateFlow<List<InstalledPackInfo>> = _packs.asStateFlow()

    private val _feed = MutableStateFlow<FeedResult?>(null)
    val feed: StateFlow<FeedResult?> = _feed.asStateFlow()

    private val _favourites = MutableStateFlow<Set<String>>(emptySet())
    val favourites: StateFlow<Set<String>> = _favourites.asStateFlow()

    private val _fetching = MutableStateFlow<String?>(null)
    val fetching: StateFlow<String?> = _fetching.asStateFlow()

    private val _updating = MutableStateFlow<String?>(null)
    val updating: StateFlow<String?> = _updating.asStateFlow()

    private val _checkingUpdate = MutableStateFlow<String?>(null)
    val checkingUpdate: StateFlow<String?> = _checkingUpdate.asStateFlow()

    private val _catalogUrls = MutableStateFlow<List<String>>(emptyList())
    val catalogUrls: StateFlow<List<String>> = _catalogUrls.asStateFlow()

    fun ensureInit(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val app = context.applicationContext
            appContext = app
            SettingsStore.ensureInit(app)
            val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs = p
            modulesDir = File(app.filesDir, "installed_modules").apply { mkdirs() }
            _favourites.value = p.getStringSet(KEY_FAVS, emptySet())?.toSet().orEmpty()
            _catalogUrls.value = parseCatalogUrls(SettingsStore.state.value.moduleCatalogUrls)
            _packs.value = decodePacks(p.getString(KEY_PACKS, "[]").orEmpty())
            val savedPick = p.getString(KEY_ACTIVE_STYLE_PICK, "").orEmpty()
            if (savedPick.isNotBlank()) ActiveSkin.restorePick(savedPick)
            ActiveSkin.onPick = { key ->
                prefs?.edit()?.putString(KEY_ACTIVE_STYLE_PICK, key)?.apply()
                appContext?.let { ctx ->
                    val currentStyle = SettingsStore.state.value.playerStyle
                    if (currentStyle == SettingsStore.PLAYER_STYLE_MODULE || currentStyle.startsWith("module:")) {
                        SettingsStore.setString(ctx, SettingsStore.KEY_PLAYER_STYLE, "module:$key")
                    }
                }
            }
            val loaded = decodeEntries(p.getString(KEY_ENTRIES, "[]").orEmpty())
            // Migrate any previously installed records from ModuleStoreRepository once if empty
            val migrated = if (loaded.isEmpty()) migrateFromLegacy() else loaded
            _entries.value = computeCoverage(migrated)
            syncDerivedToRepository(app)
        }
    }

    private fun migrateFromLegacy(): List<ModuleEntry> {
        val legacy = ModuleStoreRepository.installed.value
        if (legacy.isEmpty()) return emptyList()
        return legacy.map { rec ->
            val adds = when (rec.kind) {
                ModuleKind.LOOK, ModuleKind.PLAYER -> setOf(ModuleFeature.Look)
                ModuleKind.SOURCE -> setOf(ModuleFeature.AudioSource)
                ModuleKind.AUDIO_FX -> setOf(ModuleFeature.AudioProcessor)
                ModuleKind.LYRICS -> setOf(ModuleFeature.Lyrics)
                else -> emptySet()
            }
            ModuleEntry(
                id = rec.id,
                name = rec.name,
                version = rec.version,
                author = rec.author,
                description = rec.description,
                adds = adds,
                category = rec.kind.name.lowercase(),
                icon = rec.iconUrl,
                enabled = rec.enabled,
                origin = if (rec.sourceUrl.isNotBlank()) ModuleOrigin.Web(rec.sourceUrl) else ModuleOrigin.File("local"),
                source = rec.sourceUrl.takeIf { it.isNotBlank() }?.let { ModuleSourceRef(it, it.substringAfter("://").substringBefore("/")) },
                installedAt = rec.installedAtMs,
                addedAt = rec.installedAtMs,
                skin = rec.skin,
                hasPlayerLayout = rec.skin != null,
                localPath = rec.localPath,
            )
        }.also(::saveEntriesInternal)
    }

    fun refreshCatalogUrls(context: Context) {
        ensureInit(context)
        _catalogUrls.value = parseCatalogUrls(SettingsStore.state.value.moduleCatalogUrls)
    }

    suspend fun loadStore(context: Context, fresh: Boolean = false) {
        ensureInit(context)
        val urls = parseCatalogUrls(SettingsStore.state.value.moduleCatalogUrls)
        _catalogUrls.value = urls
        if (!fresh && _feed.value is FeedResult.Modules) return
        _feed.value = null
        val startedAt = System.currentTimeMillis()
        val result = ModuleFeed.loadCatalogs(urls, _favourites.value, context = context)
        val elapsed = System.currentTimeMillis() - startedAt
        if (elapsed < 420L) delay(420L - elapsed)
        _feed.value = result
    }

    suspend fun addCatalogUrl(context: Context, url: String): Result<Int> = withContext(Dispatchers.IO) {
        ensureInit(context)
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) { "Invalid URL" }
            val body = http.newCall(Request.Builder().url(trimmed).header("User-Agent", "iTune").build()).execute().use { res ->
                if (!res.isSuccessful) error("HTTP ${res.code}")
                res.body?.string().orEmpty()
            }
            val parsed = ModuleFeed.parseCatalogJson(JSONObject(body), trimmed)
            val merged = (parseCatalogUrls(SettingsStore.state.value.moduleCatalogUrls) + trimmed).distinct()
            SettingsStore.setString(context, SettingsStore.KEY_MODULE_CATALOG_URLS, merged.joinToString("\n"))
            _catalogUrls.value = merged
            _feed.value = ModuleFeed.loadCatalogs(merged, _favourites.value, context = context)
            parsed.modules.size
        }
    }

    suspend fun removeCatalogUrl(context: Context, url: String) {
        ensureInit(context)
        val next = _catalogUrls.value.filterNot { it == url }
        SettingsStore.setString(context, SettingsStore.KEY_MODULE_CATALOG_URLS, next.joinToString("\n"))
        _catalogUrls.value = next
        _feed.value = ModuleFeed.loadCatalogs(next, _favourites.value, context = context)
    }

    fun toggleFavourite(context: Context, module: FeedModule) {
        ensureInit(context)
        val next = _favourites.value.toMutableSet()
        val nowOn = if (!next.add(module.id)) {
            next.remove(module.id); false
        } else true
        _favourites.value = next
        prefs?.edit()?.putStringSet(KEY_FAVS, next)?.apply()
        val current = _feed.value
        if (current is FeedResult.Modules) {
            val count = (module.favourites + if (nowOn) 1 else -1).coerceAtLeast(0)
            _feed.value = current.withFavourite(module.id, nowOn, count)
        }
    }

    fun setEnabled(context: Context, id: String, enabled: Boolean) {
        ensureInit(context)
        val next = _entries.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
        updateEntriesAndSync(context, next)
    }

    fun setPackEnabled(context: Context, packId: String, enabled: Boolean) {
        ensureInit(context)
        val next = _entries.value.map { entry ->
            if ((entry.origin as? ModuleOrigin.Pack)?.packId == packId) entry.copy(enabled = enabled) else entry
        }
        updateEntriesAndSync(context, next)
    }

    fun reorder(context: Context, ids: List<String>, looksOnly: Boolean = false) {
        ensureInit(context)
        val byId = _entries.value.associateBy { it.id }
        val reorderedSubset = ids.mapNotNull { byId[it] }
        val remaining = _entries.value.filterNot { it.id in ids }
        val next = if (looksOnly) reorderedSubset + remaining else reorderedSubset + remaining
        updateEntriesAndSync(context, next)
    }

    fun raise(context: Context, id: String) {
        ensureInit(context)
        val target = _entries.value.firstOrNull { it.id == id } ?: return
        val next = listOf(target) + _entries.value.filterNot { it.id == id }
        updateEntriesAndSync(context, next)
    }

    fun setPick(context: Context, id: String, choiceId: String, optionId: String) {
        ensureInit(context)
        val next = _entries.value.map { entry ->
            if (entry.id == id) entry.copy(picks = entry.picks + (choiceId to optionId)) else entry
        }
        updateEntriesAndSync(context, next)
    }

    fun setField(context: Context, id: String, fieldId: String, value: String) {
        ensureInit(context)
        val next = _entries.value.map { entry ->
            if (entry.id != id) entry else {
                val updatedValues = entry.values + (fieldId to value)
                val updatedLook = computeEffectiveLook(entry.baseLook, entry.fields, updatedValues, fieldId)
                entry.copy(values = updatedValues, look = updatedLook)
            }
        }
        updateEntriesAndSync(context, next)
    }

    fun fieldValues(id: String): Map<String, String> =
        _entries.value.firstOrNull { it.id == id }?.values.orEmpty()

    fun remove(context: Context, id: String) {
        ensureInit(context)
        val victim = _entries.value.firstOrNull { it.id == id }
        victim?.localPath?.let { path -> runCatching { File(path).deleteRecursively() } }
        val next = _entries.value.filterNot { it.id == id }
        updateEntriesAndSync(context, next)
    }

    fun packModuleCount(packId: String): Int =
        _entries.value.count { (it.origin as? ModuleOrigin.Pack)?.packId == packId }

    fun removePack(context: Context, packId: String, withModules: Boolean) {
        ensureInit(context)
        _packs.value = _packs.value.filterNot { it.packId == packId }
        savePacksInternal(_packs.value)
        if (withModules) {
            val victims = _entries.value.filter { (it.origin as? ModuleOrigin.Pack)?.packId == packId }
            victims.forEach { it.localPath?.let { p -> runCatching { File(p).deleteRecursively() } } }
            val next = _entries.value.filterNot { (it.origin as? ModuleOrigin.Pack)?.packId == packId }
            updateEntriesAndSync(context, next)
        }
    }

    private fun resolveRemoteIcon(raw: String, sourceUrl: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("file:///android_asset/")) {
            return clean
        }
        if (sourceUrl.startsWith("asset://")) {
            val rel = clean.removePrefix("./")
            return "file:///android_asset/$rel"
        }
        if (sourceUrl.startsWith("http://") || sourceUrl.startsWith("https://")) {
            val base = sourceUrl.substringBeforeLast("/")
            return "$base/${clean.removePrefix("./")}"
        }
        return null
    }

    private fun linkCheckFromJson(
        json: JSONObject,
        body: String,
        sourceUrl: String,
        fromLabel: String,
    ): LinkCheck = when {
        json.has("modules") || json.has("entries") -> {
            val count = (json.optJSONArray("modules") ?: json.optJSONArray("entries"))?.length() ?: 0
            LinkCheck.Ready(
                id = "catalog_${sourceUrl.hashCode()}",
                name = json.optString("name").ifBlank { "Open Module Catalog" },
                version = "$count modules",
                author = json.optString("author").ifBlank { fromLabel },
                description = json.optString("about").ifBlank { "Adds $count browsable modules to Module Store." },
                adds = setOf(ModuleFeature.Catalog),
                category = "packs",
                fromLabel = fromLabel,
                url = sourceUrl,
                isCatalog = true,
                jsonPayload = body,
            )
        }
        json.keys().asSequence().any { it.startsWith("category:") } -> {
            val id = "src.${sourceUrl.hashCode()}"
            LinkCheck.Ready(
                id = id,
                name = json.optString("name").ifBlank { "Source Module Index" },
                version = json.optString("version").ifBlank { "1.0" },
                author = json.optString("author").ifBlank { fromLabel },
                description = json.optString("description").ifBlank { "Streaming source index for real-time song switching." },
                adds = setOf(ModuleFeature.AudioSource),
                category = "sources",
                subcategory = "stream",
                fromLabel = fromLabel,
                url = sourceUrl,
                isUpdate = _entries.value.any { it.id == id },
                jsonPayload = body,
            )
        }
        else -> {
            val id = json.optString("id").ifBlank { "mod_${sourceUrl.hashCode()}" }.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
            LinkCheck.Ready(
                id = id,
                name = json.optString("name").ifBlank { id },
                version = json.optString("version").ifBlank { "1.0" },
                author = json.optString("author").takeIf { it.isNotBlank() },
                description = json.optString("description").ifBlank { "Module manifest imported from link." },
                adds = parseAddsFromJson(json),
                category = json.optString("category").takeIf { it.isNotBlank() },
                subcategory = json.optString("subcategory").takeIf { it.isNotBlank() },
                icon = resolveRemoteIcon(json.optString("icon"), sourceUrl),
                banner = resolveRemoteIcon(json.optString("banner"), sourceUrl),
                fromLabel = fromLabel,
                url = sourceUrl,
                isPack = json.has("pack") || json.optString("category").equals("packs", true),
                isUpdate = _entries.value.any { it.id == id },
                jsonPayload = body,
            )
        }
    }

    /** Check a pasted URL or bundled asset link (catalog JSON, GitHub repo, archive, or JS source) */
    suspend fun checkLink(context: Context, rawUrl: String): LinkCheck = withContext(Dispatchers.IO) {
        ensureInit(context)
        val trimmed = rawUrl.trim()
        if (trimmed.startsWith("asset://")) {
            return@withContext runCatching {
                val assetPath = trimmed.removePrefix("asset://").trimStart('/')
                val body = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                linkCheckFromJson(JSONObject(body), body, trimmed, "Built-in Store")
            }.getOrElse { err ->
                LinkCheck.Failed(err.message ?: "Couldn't load built-in module manifest.")
            }
        }
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return@withContext LinkCheck.Failed("Enter a valid http:// or https:// link.")
        }
        val gh = GitHubReleases.parse(trimmed)
        if (gh != null) {
            val found = GitHubReleases.download(http, context.cacheDir, gh)
            return@withContext when (found) {
                is GitHubReleases.Found.Zip -> inspectLocalFile(found.file, found.from, found.release.url)
                GitHubReleases.Found.NoRelease -> LinkCheck.Failed("That GitHub repo has no published release yet.")
                GitHubReleases.Found.NoModule -> LinkCheck.Failed("No .zip, .pack, .json, or .js asset found in the latest release.")
                GitHubReleases.Found.Unreachable -> LinkCheck.Failed("Couldn't reach GitHub release. Check the URL and your connection.")
                is GitHubReleases.Found.Newest -> LinkCheck.Failed("Release asset ${found.release.asset} was not downloaded.")
            }
        }
        val lower = trimmed.lowercase()
        val looksLikeArchiveUrl = lower.endsWith(".zip") || lower.endsWith(".itunepack") || lower.endsWith(".pack") ||
            lower.endsWith("pck") || lower.endsWith(".module") ||
            lower.contains(".zip?")
        if (looksLikeArchiveUrl) {
            val file = ModuleFeed.downloadFile(context, trimmed, trimmed.substringAfterLast("/").substringBefore("?"))
                ?: return@withContext LinkCheck.Failed("Couldn't download that archive.")
            return@withContext inspectLocalFile(file, trimmed.substringAfter("://").substringBefore("/"), trimmed)
        }
        if (lower.endsWith(".js")) {
            val name = trimmed.substringAfterLast("/").substringBefore("?").removeSuffix(".js").ifBlank { "Plugin" }
            val id = "js.${name.lowercase().replace(Regex("[^a-z0-9._-]"), "_")}"
            return@withContext LinkCheck.Ready(
                id = id,
                name = name,
                version = "1.0",
                author = "Community",
                description = "JavaScript source plugin loaded directly from link.",
                adds = setOf(ModuleFeature.AudioSource),
                category = "sources",
                subcategory = "stream",
                fromLabel = trimmed.substringAfter("://").substringBefore("/"),
                url = trimmed,
                isUpdate = _entries.value.any { it.id == id },
            )
        }
        // Try reading remote payload: inspect ZIP magic bytes first for custom release archive extensions, else parse JSON manifest
        runCatching {
            val bytes = http.newCall(Request.Builder().url(trimmed).header("User-Agent", "iTune").build()).execute().use { res ->
                if (!res.isSuccessful) error("HTTP ${res.code}")
                res.body?.bytes() ?: ByteArray(0)
            }
            val fromLabel = trimmed.substringAfter("://").substringBefore("/")
            if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                val folder = File(context.cacheDir, "module_browser").apply { mkdirs() }
                val safeName = trimmed.substringAfterLast("/").substringBefore("?").replace(Regex("[^A-Za-z0-9._-]"), "-").ifBlank { "module.zip" }
                val archive = File(folder, safeName).apply { writeBytes(bytes) }
                return@runCatching inspectLocalFile(archive, fromLabel, trimmed)
            }
            val body = bytes.decodeToString()
            linkCheckFromJson(JSONObject(body), body, trimmed, fromLabel)
        }.getOrElse { err ->
            LinkCheck.Failed(err.message ?: "Couldn't read that link as a module or catalog.")
        }
    }

    /** Fetch a Store module's package and return a Ready confirmation */
    suspend fun fetchStoreModule(context: Context, module: FeedModule): LinkCheck = withContext(Dispatchers.IO) {
        ensureInit(context)
        _fetching.value = module.id
        try {
            val target = module.zipUrl ?: module.link ?: module.postUrl
            if (target.isBlank()) return@withContext LinkCheck.Failed("${module.name} has no download link.")
            val res = checkLink(context, target)
            if (res is LinkCheck.Ready) {
                res.copy(
                    id = module.moduleId ?: module.id,
                    name = module.name.ifBlank { res.name },
                    version = module.version ?: res.version,
                    author = module.author ?: res.author,
                    description = module.blurb.ifBlank { res.description },
                    category = module.category ?: res.category,
                    subcategory = module.subcategory ?: res.subcategory,
                    icon = module.icon ?: res.icon,
                    banner = module.banner ?: res.banner,
                    isUpdate = _entries.value.any { it.id == (module.moduleId ?: module.id) },
                )
            } else res
        } finally {
            _fetching.value = null
        }
    }

    suspend fun fetchPackItem(context: Context, module: FeedModule, item: PackItem): LinkCheck = withContext(Dispatchers.IO) {
        val key = "${module.id}:${item.id}"
        _fetching.value = key
        try {
            val target = item.zipUrl ?: item.link ?: return@withContext LinkCheck.Failed("${item.name} has no link.")
            val res = checkLink(context, target)
            if (res is LinkCheck.Ready) {
                res.copy(
                    id = item.moduleId ?: item.id,
                    name = item.name.ifBlank { res.name },
                    version = item.version ?: res.version,
                    icon = item.icon ?: res.icon,
                    isUpdate = _entries.value.any { it.id == (item.moduleId ?: item.id) },
                )
            } else res
        } finally {
            _fetching.value = null
        }
    }

    suspend fun inspectLocalUri(context: Context, uri: Uri, displayName: String?): LinkCheck = withContext(Dispatchers.IO) {
        ensureInit(context)
        runCatching {
            val name = displayName.orEmpty().ifBlank { uri.lastPathSegment.orEmpty().ifBlank { "module.zip" } }
            val folder = File(context.cacheDir, "module_picker").apply { mkdirs() }
            val copy = File(folder, name.replace(Regex("[^A-Za-z0-9._-]"), "-"))
            context.contentResolver.openInputStream(uri)?.use { input ->
                copy.outputStream().use { out -> input.copyTo(out) }
            } ?: return@runCatching LinkCheck.Failed("Could not open selected file.")
            if (name.endsWith(".json", true)) {
                val text = copy.readText()
                val json = JSONObject(text)
                if (json.has("modules")) {
                    val count = json.optJSONArray("modules")?.length() ?: 0
                    LinkCheck.Ready(
                        id = "local_catalog_${System.currentTimeMillis()}",
                        name = json.optString("name").ifBlank { name.removeSuffix(".json") },
                        version = "$count modules",
                        author = json.optString("author").takeIf { it.isNotBlank() },
                        description = "Local catalog JSON with $count modules.",
                        adds = setOf(ModuleFeature.Catalog),
                        category = "packs",
                        fromLabel = name,
                        localFile = copy,
                        isCatalog = true,
                        jsonPayload = text,
                    )
                } else {
                    val id = json.optString("id").ifBlank { name.removeSuffix(".json") }.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
                    LinkCheck.Ready(
                        id = id,
                        name = json.optString("name").ifBlank { name.removeSuffix(".json") },
                        version = json.optString("version").ifBlank { "1.0" },
                        author = json.optString("author").takeIf { it.isNotBlank() },
                        description = json.optString("description").ifBlank { "Local module manifest." },
                        adds = parseAddsFromJson(json),
                        category = json.optString("category").takeIf { it.isNotBlank() },
                        subcategory = json.optString("subcategory").takeIf { it.isNotBlank() },
                        fromLabel = name,
                        localFile = copy,
                        isUpdate = _entries.value.any { it.id == id },
                        jsonPayload = text,
                    )
                }
            } else if (name.endsWith(".js", true)) {
                val id = "js.${name.removeSuffix(".js").lowercase().replace(Regex("[^a-z0-9._-]"), "_")}"
                LinkCheck.Ready(
                    id = id,
                    name = name.removeSuffix(".js"),
                    version = "1.0",
                    author = "Local",
                    description = "Local JavaScript source plugin.",
                    adds = setOf(ModuleFeature.AudioSource),
                    category = "sources",
                    subcategory = "stream",
                    fromLabel = name,
                    localFile = copy,
                    isUpdate = _entries.value.any { it.id == id },
                )
            } else {
                inspectLocalFile(copy, name, null)
            }
        }.getOrElse { LinkCheck.Failed(it.message ?: "Failed to read file.") }
    }

    private fun inspectLocalFile(file: File, fromLabel: String, url: String?): LinkCheck {
        return runCatching {
            val manifestText = readEntryFromZip(file, "manifest.json")
                ?: readEntryFromZip(file, "skin.json")
                ?: readEntryFromZip(file, "pack.json")
            if (manifestText == null) {
                val id = "zip.${file.nameWithoutExtension.lowercase().replace(Regex("[^a-z0-9._-]"), "_")}"
                return@runCatching LinkCheck.Ready(
                    id = id,
                    name = file.nameWithoutExtension,
                    version = "1.0",
                    author = null,
                    description = "Module archive (no manifest.json found inside; imported as tool).",
                    adds = emptySet(),
                    fromLabel = fromLabel,
                    url = url,
                    localFile = file,
                    isUpdate = _entries.value.any { it.id == id },
                )
            }
            val json = JSONObject(manifestText)
            val id = json.optString("id").ifBlank { file.nameWithoutExtension }.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
            val isPack = json.has("modules") || json.optString("category").equals("packs", true) || file.name.endsWith(".itunepack", true) || file.name.endsWith(".pack", true)
            LinkCheck.Ready(
                id = id,
                name = json.optString("name").ifBlank { file.nameWithoutExtension },
                version = json.optString("version").ifBlank { "1.0" },
                author = json.optString("author").takeIf { it.isNotBlank() },
                description = json.optString("description").ifBlank { "Module archive ready to install." },
                adds = parseAddsFromJson(json),
                category = json.optString("category").takeIf { it.isNotBlank() },
                subcategory = json.optString("subcategory").takeIf { it.isNotBlank() },
                fromLabel = fromLabel,
                url = url,
                localFile = file,
                isPack = isPack,
                isUpdate = _entries.value.any { it.id == id },
                jsonPayload = manifestText,
            )
        }.getOrElse { LinkCheck.Failed("Could not inspect archive: ${it.message}") }
    }

    /** Commit a checked LinkCheck.Ready into ModuleManager + ModuleLooks + ModuleStoreRepository */
    suspend fun install(context: Context, ready: LinkCheck.Ready): String? = withContext(Dispatchers.IO) {
        ensureInit(context)
        if (ready.isCatalog && ready.url != null) {
            addCatalogUrl(context, ready.url).getOrNull() ?: return@withContext null
            return@withContext ready.id
        }
        if (ready.isCatalog && ready.jsonPayload != null) {
            val parsed = ModuleFeed.parseCatalogJson(JSONObject(ready.jsonPayload), ready.fromLabel)
            _feed.value = parsed
            return@withContext ready.id
        }
        runCatching {
            val destDir = File(modulesDir ?: File(context.filesDir, "installed_modules"), ready.id).apply {
                deleteRecursively()
                mkdirs()
            }
            var manifestJson = ready.jsonPayload?.let { runCatching { JSONObject(it) }.getOrNull() }
            var iconPath: String? = ready.icon
            var bannerPath: String? = ready.banner

            val localFile = ready.localFile
            val isZipFile = localFile != null && localFile.exists() && isZipArchiveFile(localFile)
            if (isZipFile && localFile != null) {
                localFile.inputStream().use { unzipSafely(it, destDir) }
                val manifestFile = File(destDir, "manifest.json").takeIf { it.exists() }
                    ?: File(destDir, "skin.json").takeIf { it.exists() }
                    ?: File(destDir, "pack.json").takeIf { it.exists() }
                manifestFile?.let { f -> manifestJson = runCatching { JSONObject(f.readText()) }.getOrNull() }
                manifestJson?.optString("icon")?.takeIf { it.isNotBlank() && !it.startsWith("http") }?.let { rel ->
                    File(destDir, rel).takeIf { it.exists() }?.let { iconPath = it.absolutePath }
                }
                manifestJson?.optString("banner")?.takeIf { it.isNotBlank() && !it.startsWith("http") }?.let { rel ->
                    File(destDir, rel).takeIf { it.exists() }?.let { bannerPath = it.absolutePath }
                }
                if (bannerPath == null && manifestJson?.optString("banner")?.let { it.startsWith("http") || it.startsWith("file:///android_asset/") } == true) {
                    bannerPath = manifestJson?.optString("banner")
                }
            } else if (localFile != null && localFile.exists()) {
                localFile.copyTo(File(destDir, localFile.name), overwrite = true)
            } else {
                if (bannerPath == null) {
                    bannerPath = manifestJson?.optString("banner")?.takeIf { it.startsWith("http") || it.startsWith("file:///android_asset/") }
                }
            }
            if (!File(destDir, "manifest.json").exists() && manifestJson != null) {
                runCatching { File(destDir, "manifest.json").writeText(manifestJson.toString()) }
            }

            // Register source index / JS plugin into PlaybackSources
            val sourceUrl = ready.url
            if (sourceUrl != null && ModuleFeature.AudioSource in ready.adds) {
                PlaybackSources.ensureInit(context)
                if (manifestJson?.keys()?.asSequence()?.any { it.startsWith("category:") } == true) {
                    runCatching {
                        val discovered = PlaybackSources.discoverAddons(sourceUrl).getOrNull()
                        if (!discovered.isNullOrEmpty()) {
                            PlaybackSources.installAddons(discovered)
                        }
                    }
                }
                val registry = com.darkxvenom.itune.data.sources.SourceRegistry
                val alreadyPresent = registry.configs.value.any { it.baseUrl.equals(sourceUrl, ignoreCase = true) }
                if (!alreadyPresent) {
                    runCatching {
                        registry.add(
                            com.darkxvenom.itune.data.sources.SourceConfig(
                                kind = com.darkxvenom.itune.data.sources.SourceKind.CUSTOM_MODULE,
                                label = ready.name,
                                baseUrl = sourceUrl,
                                enabled = true,
                            ),
                        )
                    }
                }
            }

            val baseLook = manifestJson?.optJSONObject("look")?.let { jsonToStringMap(it) }.orEmpty()
            val parsedChoices = parseChoices(manifestJson)
            val parsedFields = parseFields(manifestJson)
            val initialValues = parsedFields.associate { f -> f.id to f.default }
            val effectiveLook = computeEffectiveLook(baseLook, parsedFields, initialValues, null)
            val manifestTextForSkin = File(destDir, "manifest.json").takeIf { it.exists() }?.readText()
                ?: manifestJson?.toString()
            val parsedRichSkin = manifestTextForSkin?.let { rawText ->
                SkinParser.parseFromManifestText(
                    moduleId = ready.id,
                    moduleName = ready.name,
                    manifestText = rawText,
                    files = if (isZipFile) destDir else null,
                    baseUrl = sourceUrl?.substringBeforeLast("/"),
                )
            }
            val parsedSkin = manifestJson?.let { json ->
                if (parsedRichSkin != null || ModuleFeature.Look in ready.adds || json.has("player") || json.has("players") || json.has("skin") || json.has("bar") || json.has("mini") || json.has("navBar") || json.has("accentColor")) {
                    parseSkinFromManifest(json, ready.id, ready.name, ready.author ?: "Community", ready.version, ready.description)
                } else null
            }

            val now = System.currentTimeMillis()
            val flairs = manifestJson?.optJSONArray("flairs")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            }.orEmpty()
            val hasSurface = parsedRichSkin?.players.orEmpty().any { p -> p.all.any { it is com.darkxvenom.itune.modules.skin.SkinBlock.Surface } }
            val entry = ModuleEntry(
                id = ready.id,
                name = ready.name,
                version = ready.version,
                author = ready.author,
                description = ready.description,
                adds = ready.adds,
                category = ready.category ?: manifestJson?.optString("category")?.takeIf { it.isNotBlank() },
                subcategory = ready.subcategory ?: manifestJson?.optString("subcategory")?.takeIf { it.isNotBlank() },
                flairs = flairs,
                icon = iconPath,
                banner = bannerPath,
                enabled = true,
                origin = when {
                    sourceUrl != null -> ModuleOrigin.Web(sourceUrl)
                    else -> ModuleOrigin.File(ready.fromLabel)
                },
                source = sourceUrl?.let { ModuleSourceRef(it, ready.fromLabel) },
                installedAt = now,
                addedAt = now,
                choices = parsedChoices,
                fields = parsedFields,
                values = initialValues,
                look = effectiveLook,
                baseLook = baseLook,
                skin = parsedSkin,
                parsedSkin = parsedRichSkin,
                hasPlayerLayout = parsedRichSkin?.players?.isNotEmpty() == true || manifestJson?.has("player") == true || manifestJson?.has("players") == true,
                hasSurface = hasSurface,
                localPath = destDir.absolutePath,
            )

            // If pack manifest contains nested module entries, register the pack card too
            if (ready.isPack && manifestJson != null) {
                val packInfo = InstalledPackInfo(
                    packId = ready.id,
                    name = ready.name,
                    version = ready.version,
                    iconPath = iconPath,
                    official = false,
                    preinstalled = false,
                    providerIds = listOf(ready.id),
                    fingerprint = ready.id,
                )
                _packs.value = listOf(packInfo) + _packs.value.filterNot { it.packId == packInfo.packId }
                savePacksInternal(_packs.value)
            }

            val next = listOf(entry) + _entries.value.filterNot { it.id == entry.id }
            updateEntriesAndSync(context, next)
            entry.id
        }.getOrNull()
    }

    suspend fun checkUpdate(context: Context, id: String) = withContext(Dispatchers.IO) {
        ensureInit(context)
        val entry = _entries.value.firstOrNull { it.id == id } ?: return@withContext
        val link = entry.source?.link ?: return@withContext
        _checkingUpdate.value = id
        try {
            val gh = GitHubReleases.parse(link)
            val update: ModuleUpdate? = if (gh != null) {
                val found = GitHubReleases.release(http, gh)
                if (found is GitHubReleases.Found.Newest && found.release.tag != entry.version) {
                    ModuleUpdate(found.release.tag, found.release.url, found.release.stamp)
                } else null
            } else null
            val next = _entries.value.map {
                if (it.id == id) it.copy(checkedAt = System.currentTimeMillis(), update = update) else it
            }
            _entries.value = next
            saveEntriesInternal(next)
        } finally {
            _checkingUpdate.value = null
        }
    }

    suspend fun update(context: Context, id: String): LinkCheck = withContext(Dispatchers.IO) {
        ensureInit(context)
        val entry = _entries.value.firstOrNull { it.id == id } ?: return@withContext LinkCheck.Failed("Module not found.")
        val target = entry.update?.url ?: entry.source?.link ?: return@withContext LinkCheck.Failed("No update link available.")
        _updating.value = id
        try {
            val check = checkLink(context, target)
            if (check is LinkCheck.Ready) {
                install(context, check.copy(id = entry.id))
            }
            check
        } finally {
            _updating.value = null
        }
    }

    private fun updateEntriesAndSync(context: Context, next: List<ModuleEntry>) {
        val withCoverage = computeCoverage(next)
        _entries.value = withCoverage
        saveEntriesInternal(withCoverage)
        syncDerivedToRepository(context)
    }

    private fun computeCoverage(list: List<ModuleEntry>): List<ModuleEntry> {
        var topLookName: String? = null
        return list.map { entry ->
            val isLook = entry.enabled && (ModuleFeature.Look in entry.adds || entry.look.isNotEmpty() || entry.skin != null)
            if (isLook) {
                val covered = topLookName
                if (topLookName == null) topLookName = entry.name
                entry.copy(coveredBy = covered)
            } else entry.copy(coveredBy = null)
        }
    }

    private fun syncDerivedToRepository(context: Context) {
        val enabledEntries = _entries.value.filter { it.enabled }
        val activeLooks = enabledEntries.map { entry ->
            val extra = buildMap {
                putAll(entry.look)
                val rich = entry.parsedSkin
                if (rich != null) {
                    if (rich.players.isNotEmpty() && LookSetting.PLAYER_STYLE !in entry.look) {
                        val firstStyle = "${rich.moduleId}/${rich.players.first().id}"
                        put(LookSetting.PLAYER_STYLE, "module:$firstStyle")
                    }
                    if (rich.bar != null && LookSetting.BOTTOM_BAR !in entry.look) {
                        put(LookSetting.BOTTOM_BAR, SettingsStore.NAV_BAR_STYLE_MODULE)
                    }
                }
            }
            extra
        }.filter { it.isNotEmpty() }
        scope.launch { ModuleLooks.sync(context, activeLooks) }

        val skinLookList = enabledEntries.mapNotNull { entry ->
            entry.parsedSkin?.let { LookValues(it, entry.values) }
        }
        val skinParts = SkinParts(
            players = skinLookList.filter { it.skin.players.isNotEmpty() },
            lockScreens = skinLookList.filter { it.skin.lockScreens.isNotEmpty() },
            font = skinLookList.firstOrNull { it.skin.font?.wholeApp == true }?.skin,
            glassSkin = skinLookList.firstOrNull { it.skin.glass != null }?.skin,
            glass = skinLookList.firstOrNull { it.skin.glass != null }?.skin?.glass,
            bar = skinLookList.firstOrNull { it.skin.bar != null },
            mini = skinLookList.firstOrNull { it.skin.mini != null },
            pages = skinLookList.filter { it.skin.takeovers.isNotEmpty() || it.skin.pages.isNotEmpty() },
            floating = skinLookList.firstOrNull { it.skin.floating != null },
            sheet = skinLookList.firstOrNull { it.skin.sheet != null },
            appBackground = skinLookList.firstOrNull { it.skin.appBackground != null },
            menuStyle = skinLookList.firstOrNull { it.skin.menuStyle != null },
            sheets = skinLookList.filter { it.skin.sheets.isNotEmpty() },
            theme = skinLookList.firstOrNull { it.skin.theme != null },
        )
        ActiveSkin.publish(skinParts, scope)
        ModuleMenu.publish(skinLookList.map { it.skin })

        val records = _entries.value.map { entry ->
            InstalledModuleRecord(
                id = entry.id,
                name = entry.name,
                author = entry.author ?: "Community",
                version = entry.version,
                description = entry.description,
                kind = when (ModuleCategories.of(entry)) {
                    ModuleCategory.Looks -> if (entry.hasPlayerLayout) ModuleKind.PLAYER else ModuleKind.LOOK
                    ModuleCategory.Sources -> ModuleKind.SOURCE
                    ModuleCategory.AudioFx -> ModuleKind.AUDIO_FX
                    ModuleCategory.Lyrics -> ModuleKind.LYRICS
                    ModuleCategory.Packs -> ModuleKind.PACK
                    else -> ModuleKind.OTHER
                },
                sourceUrl = entry.source?.link.orEmpty(),
                iconUrl = entry.icon,
                enabled = entry.enabled,
                localPath = entry.localPath,
                installedAtMs = entry.installedAt,
                skin = entry.skin,
            )
        }
        ModuleStoreRepository.syncFromManager(context, records)
    }

    private fun parseAddsFromJson(json: JSONObject): Set<ModuleFeature> {
        val out = LinkedHashSet<ModuleFeature>()
        json.optJSONArray("adds")?.let { arr ->
            for (i in 0 until arr.length()) {
                when (arr.optString(i).lowercase()) {
                    "audio", "source", "songs", "stream" -> out += ModuleFeature.AudioSource
                    "catalog", "search", "home" -> out += ModuleFeature.Catalog
                    "lyrics", "lyric" -> out += ModuleFeature.Lyrics
                    "cover", "covers" -> out += ModuleFeature.Cover
                    "canvas" -> out += ModuleFeature.Canvas
                    "metadata", "info" -> out += ModuleFeature.Metadata
                    "look", "theme", "skin", "player", "bar", "font" -> out += ModuleFeature.Look
                    "fx", "effects", "dsp", "audio_fx", "mixer" -> out += ModuleFeature.AudioProcessor
                    "integration", "account", "sync" -> out += ModuleFeature.Integration
                }
            }
        }
        if (json.has("look") || json.has("player") || json.has("players") || json.has("bar") || json.has("mini") || json.has("theme") || json.has("skin") || json.has("accentColor")) {
            out += ModuleFeature.Look
        }
        if (json.optString("category").equals("looks", true) || json.optString("category").equals("theme", true)) out += ModuleFeature.Look
        if (json.optString("category").equals("sources", true)) out += ModuleFeature.AudioSource
        if (json.optString("category").equals("audio_fx", true) || json.optString("category").equals("fx", true)) out += ModuleFeature.AudioProcessor
        if (json.optString("category").equals("lyrics", true)) out += ModuleFeature.Lyrics
        if (json.optString("category").equals("integrations", true)) out += ModuleFeature.Integration
        return out
    }

    private fun parseChoices(json: JSONObject?): List<ModuleChoice> {
        val arr = json?.optJSONArray("choices") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val opts = obj.optJSONArray("options")?.let { oArr ->
                (0 until oArr.length()).mapNotNull { j ->
                    val o = oArr.optJSONObject(j) ?: return@mapNotNull null
                    val oId = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    StreamOption(oId, o.optString("label").ifBlank { oId }, o.optString("description"))
                }
            }.orEmpty()
            ModuleChoice(id, obj.optString("label").ifBlank { id }, opts)
        }
    }

    private fun parseFields(json: JSONObject?): List<ModuleField> {
        val arr = json?.optJSONArray("fields") ?: json?.optJSONArray("settings") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id").ifBlank { obj.optString("key") }.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val typeStr = obj.optString("type").ifBlank { obj.optString("kind") }.lowercase()
            val kind = when (typeStr) {
                "toggle", "bool", "boolean", "switch" -> FieldKind.Toggle
                "select", "choice", "enum" -> FieldKind.Select
                else -> FieldKind.Text
            }
            val optionLooks = LinkedHashMap<String, Map<String, String>>()
            val opts = obj.optJSONArray("options")?.let { oArr ->
                (0 until oArr.length()).mapNotNull { j ->
                    val o = oArr.optJSONObject(j)
                    if (o != null) {
                        val oId = o.optString("value").ifBlank { o.optString("id") }.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        o.optJSONObject("look")?.let { lk -> optionLooks[oId] = jsonToStringMap(lk) }
                        StreamOption(oId, o.optString("label").ifBlank { oId }, o.optString("description"))
                    } else {
                        val raw = oArr.optString(j).takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        StreamOption(raw, raw.replaceFirstChar { it.uppercase() })
                    }
                }
            }.orEmpty()
            val range = if (obj.has("min") && obj.has("max")) {
                FieldRange(
                    min = obj.optDouble("min", 0.0).toFloat(),
                    max = obj.optDouble("max", 100.0).toFloat(),
                    step = obj.optDouble("step", 0.0).toFloat(),
                    suffix = obj.optString("suffix"),
                )
            } else null
            val toggleLook = obj.optJSONObject("look")?.let(::jsonToStringMap).orEmpty()
            val defaultVal = obj.optString("default").ifBlank {
                when (kind) {
                    FieldKind.Toggle -> "false"
                    FieldKind.Select -> opts.firstOrNull()?.id.orEmpty()
                    else -> if (range != null) range.min.toString() else ""
                }
            }
            ModuleField(
                id = id,
                label = obj.optString("label").ifBlank { id },
                kind = kind,
                default = defaultVal,
                description = obj.optString("description"),
                options = opts,
                range = range,
                optionLooks = optionLooks,
                toggleLook = toggleLook,
            )
        }
    }

    private fun computeEffectiveLook(
        baseLook: Map<String, String>,
        fields: List<ModuleField>,
        values: Map<String, String>,
        changedFieldId: String?,
    ): Map<String, String> {
        val merged = LinkedHashMap(baseLook)
        fields.forEach { field ->
            val currentVal = (values[field.id] ?: field.default).trim()
            if (field.kind == FieldKind.Toggle && currentVal.equals("true", ignoreCase = true) && field.toggleLook.isNotEmpty()) {
                merged.putAll(field.toggleLook)
            }
            field.optionLooks[currentVal]?.let { patch ->
                merged.putAll(patch)
            }
        }
        if (changedFieldId != null && changedFieldId.startsWith("look.")) {
            values[changedFieldId]?.let { v -> merged[changedFieldId.removePrefix("look.")] = v }
        }
        return merged
    }

    private fun isZipArchiveFile(file: File): Boolean {
        val lower = file.name.lowercase()
        if (lower.endsWith(".zip") || lower.endsWith(".itunepack") || lower.endsWith(".pack") || lower.endsWith("pck") || lower.endsWith(".module")) {
            return true
        }
        return runCatching {
            file.inputStream().use { s ->
                val sig = ByteArray(4)
                s.read(sig) == 4 && sig[0] == 0x50.toByte() && sig[1] == 0x4B.toByte()
            }
        }.getOrDefault(false)
    }

    private fun parseSkinFromManifest(
        json: JSONObject,
        id: String,
        name: String,
        author: String,
        version: String,
        description: String,
    ): ModuleSkinManifest {
        val skinObj = json.optJSONObject("skin") ?: json.optJSONObject("player") ?: json
        val navObj = json.optJSONObject("navBar") ?: json.optJSONObject("bar") ?: skinObj.optJSONObject("navBar")
        val tabs = navObj?.optJSONArray("tabs")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val route = o.optString("route").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                ModuleNavTabConfig(route, o.optString("label").ifBlank { route })
            }
        }.orEmpty()
        val actions = (json.optJSONArray("actions") ?: skinObj.optJSONArray("menuActions"))?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = o.optString("title").ifBlank { o.optString("label") }.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                ModuleMenuActionItem(
                    id = o.optString("id").ifBlank { "act_$i" },
                    title = title,
                    urlTemplate = o.optString("url"),
                    searchTemplate = o.optString("search"),
                )
            }
        }.orEmpty()
        return ModuleSkinManifest(
            id = id,
            name = name,
            author = author,
            version = version,
            description = description,
            accentColorHex = parseHexColorLong(skinObj.optString("accentColor").ifBlank { json.optString("accent") }, 0xFFFA2D48L),
            backgroundColorHex = parseHexColorLong(skinObj.optString("backgroundColor").ifBlank { skinObj.optString("background") }, 0xFF0A0A0EL),
            surfaceColorHex = parseHexColorLong(skinObj.optString("surfaceColor"), 0xFF1A1A20L),
            textColorHex = parseHexColorLong(skinObj.optString("textColor"), 0xFFFFFFFFL),
            secondaryTextHex = parseHexColorLong(skinObj.optString("secondaryTextColor"), 0xB3FFFFFFL),
            useCoverAmbient = skinObj.optBoolean("useCoverAmbient", true),
            useCanvasArtwork = skinObj.optBoolean("useCanvasArtwork", true),
            coverShape = skinObj.optString("coverShape").ifBlank { "Rounded" },
            coverCornerDp = skinObj.optInt("coverCornerDp", 20).coerceIn(0, 48),
            showLyricsStrip = skinObj.optBoolean("showLyricsStrip", true),
            showQualityBadge = skinObj.optBoolean("showQualityBadge", true),
            showVolumeSlider = skinObj.optBoolean("showVolumeSlider", false),
            frostedControls = skinObj.optBoolean("frostedControls", true),
            centerAlignInfo = skinObj.optBoolean("centerAlignInfo", false),
            navBarStyle = navObj?.optString("style")?.ifBlank { "Floating" } ?: "Floating",
            navBarCornerDp = navObj?.optInt("cornerDp", 28)?.coerceIn(8, 40) ?: 28,
            navBarHeightDp = navObj?.optInt("heightDp", 58)?.coerceIn(44, 72) ?: 58,
            navBarShowLabels = navObj?.optBoolean("showLabels", true) ?: true,
            navBarTabs = tabs,
            menuActions = actions,
        )
    }

    private fun parseHexColorLong(raw: String?, fallback: Long): Long {
        val clean = raw?.trim()?.removePrefix("#").orEmpty()
        if (clean.isEmpty()) return fallback
        return runCatching {
            when (clean.length) {
                6 -> ("FF$clean").toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
        }.getOrDefault(fallback)
    }

    private fun readEntryFromZip(zipFile: File, targetName: String): String? {
        return runCatching {
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val base = entry.name.substringAfterLast('/')
                    if (!entry.isDirectory && base.equals(targetName, ignoreCase = true)) {
                        return@use zis.bufferedReader().readText()
                    }
                    entry = zis.nextEntry
                }
                null
            }
        }.getOrNull()
    }

    private fun findManifestPrefix(zipFile: File): String {
        return runCatching {
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name.replace('\\', '/')
                    if (!entry.isDirectory && !name.startsWith("__MACOSX/") &&
                        (name.substringAfterLast('/').equals("manifest.json", true) ||
                            name.substringAfterLast('/').equals("skin.json", true))
                    ) {
                        val idx = name.lastIndexOf('/')
                        return@use if (idx >= 0) name.substring(0, idx + 1) else ""
                    }
                    entry = zis.nextEntry
                }
                ""
            }
        }.getOrDefault("")
    }

    private fun unzipSafely(input: InputStream, destDir: File) {
        val tempZip = File.createTempFile("mod_unzip_", ".zip", destDir.parentFile ?: destDir)
        try {
            tempZip.outputStream().use { out -> input.copyTo(out) }
            val commonPrefix = findManifestPrefix(tempZip)
            val canonicalRoot = destDir.canonicalPath
            ZipInputStream(tempZip.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                var count = 0
                while (entry != null && count < 512) {
                    val rel = entry.name.replace('\\', '/').removePrefix(commonPrefix)
                    if (rel.isNotEmpty() && !rel.startsWith("__MACOSX/") && !rel.substringAfterLast('/').startsWith("._")) {
                        val outFile = File(destDir, rel)
                        val outPath = outFile.canonicalPath
                        if (outPath == canonicalRoot || outPath.startsWith(canonicalRoot + File.separator)) {
                            if (entry.isDirectory) outFile.mkdirs() else {
                                outFile.parentFile?.mkdirs()
                                outFile.outputStream().use { out -> zis.copyTo(out) }
                            }
                        }
                    }
                    count++
                    entry = zis.nextEntry
                }
            }
        } finally {
            tempZip.delete()
        }
    }

    private fun parseCatalogUrls(raw: String): List<String> =
        raw.lines().map { it.trim() }.filter { it.startsWith("http://") || it.startsWith("https://") }.distinct()

    private fun jsonToStringMap(obj: JSONObject): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optString(k)
        }
        return map
    }

    private fun saveEntriesInternal(list: List<ModuleEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            val obj = JSONObject()
                .put("id", e.id)
                .put("name", e.name)
                .put("version", e.version)
                .put("author", e.author ?: "")
                .put("description", e.description)
                .put("adds", JSONArray(e.adds.map { it.name }))
                .put("category", e.category ?: "")
                .put("subcategory", e.subcategory ?: "")
                .put("flairs", JSONArray(e.flairs))
                .put("icon", e.icon ?: "")
                .put("banner", e.banner ?: "")
                .put("enabled", e.enabled)
                .put("originKind", when (e.origin) {
                    ModuleOrigin.BuiltIn -> "builtin"
                    is ModuleOrigin.Web -> "web"
                    is ModuleOrigin.File -> "file"
                    is ModuleOrigin.Pack -> "pack"
                })
                .put("originVal", when (val o = e.origin) {
                    ModuleOrigin.BuiltIn -> ""
                    is ModuleOrigin.Web -> o.base
                    is ModuleOrigin.File -> o.fileName
                    is ModuleOrigin.Pack -> "${o.packId}|${o.packName}|${o.preinstalled}|${o.official}"
                })
                .put("sourceLink", e.source?.link ?: "")
                .put("sourceLabel", e.source?.label ?: "")
                .put("installedAt", e.installedAt)
                .put("addedAt", e.addedAt)
                .put("hasPlayerLayout", e.hasPlayerLayout)
                .put("hasSurface", e.hasSurface)
                .put("localPath", e.localPath ?: "")
                .put("picks", JSONObject(e.picks))
                .put("values", JSONObject(e.values))
                .put("look", JSONObject(e.look))
            e.skin?.let { s ->
                obj.put("skin", JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("author", s.author)
                    .put("version", s.version)
                    .put("description", s.description)
                    .put("accentColorHex", s.accentColorHex)
                    .put("backgroundColorHex", s.backgroundColorHex)
                    .put("surfaceColorHex", s.surfaceColorHex)
                    .put("textColorHex", s.textColorHex)
                    .put("secondaryTextHex", s.secondaryTextHex)
                    .put("useCoverAmbient", s.useCoverAmbient)
                    .put("useCanvasArtwork", s.useCanvasArtwork)
                    .put("coverShape", s.coverShape)
                    .put("coverCornerDp", s.coverCornerDp)
                    .put("showLyricsStrip", s.showLyricsStrip)
                    .put("showQualityBadge", s.showQualityBadge)
                    .put("showVolumeSlider", s.showVolumeSlider)
                    .put("frostedControls", s.frostedControls)
                    .put("centerAlignInfo", s.centerAlignInfo)
                    .put("navBarStyle", s.navBarStyle)
                    .put("navBarCornerDp", s.navBarCornerDp)
                    .put("navBarHeightDp", s.navBarHeightDp)
                    .put("navBarShowLabels", s.navBarShowLabels))
            }
            arr.put(obj)
        }
        prefs?.edit()?.putString(KEY_ENTRIES, arr.toString())?.apply()
    }

    private fun decodeEntries(raw: String): List<ModuleEntry> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val adds = o.optJSONArray("adds")?.let { a ->
                (0 until a.length()).mapNotNull { idx -> runCatching { ModuleFeature.valueOf(a.optString(idx)) }.getOrNull() }.toSet()
            }.orEmpty()
            val originVal = o.optString("originVal")
            val origin = when (o.optString("originKind")) {
                "builtin" -> ModuleOrigin.BuiltIn
                "web" -> ModuleOrigin.Web(originVal)
                "pack" -> {
                    val parts = originVal.split('|')
                    ModuleOrigin.Pack(
                        packId = parts.getOrElse(0) { id },
                        packName = parts.getOrElse(1) { "Pack" },
                        preinstalled = parts.getOrNull(2)?.toBooleanStrictOrNull() ?: false,
                        official = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: false,
                    )
                }
                else -> ModuleOrigin.File(originVal.ifBlank { "local" })
            }
            val srcLink = o.optString("sourceLink")
            val skin = o.optJSONObject("skin")?.let { s ->
                ModuleSkinManifest(
                    id = s.optString("id", id),
                    name = s.optString("name", o.optString("name", id)),
                    author = s.optString("author", "Community"),
                    version = s.optString("version", "1.0"),
                    description = s.optString("description"),
                    accentColorHex = s.optLong("accentColorHex", 0xFFFA2D48L),
                    backgroundColorHex = s.optLong("backgroundColorHex", 0xFF0A0A0EL),
                    surfaceColorHex = s.optLong("surfaceColorHex", 0xFF1A1A20L),
                    textColorHex = s.optLong("textColorHex", 0xFFFFFFFFL),
                    secondaryTextHex = s.optLong("secondaryTextHex", 0xB3FFFFFFL),
                    useCoverAmbient = s.optBoolean("useCoverAmbient", true),
                    useCanvasArtwork = s.optBoolean("useCanvasArtwork", true),
                    coverShape = s.optString("coverShape", "Rounded"),
                    coverCornerDp = s.optInt("coverCornerDp", 20),
                    showLyricsStrip = s.optBoolean("showLyricsStrip", true),
                    showQualityBadge = s.optBoolean("showQualityBadge", true),
                    showVolumeSlider = s.optBoolean("showVolumeSlider", false),
                    frostedControls = s.optBoolean("frostedControls", true),
                    centerAlignInfo = s.optBoolean("centerAlignInfo", false),
                    navBarStyle = s.optString("navBarStyle", "Floating"),
                    navBarCornerDp = s.optInt("navBarCornerDp", 28),
                    navBarHeightDp = s.optInt("navBarHeightDp", 58),
                    navBarShowLabels = s.optBoolean("navBarShowLabels", true),
                )
            }
            val localPath = o.optString("localPath").takeIf { it.isNotBlank() }
            val savedValues = o.optJSONObject("values")?.let(::jsonToStringMap).orEmpty()
            val manifestDir = localPath?.let { File(it) }?.takeIf { it.isDirectory }
            val manifestFile = manifestDir?.let { dir ->
                File(dir, "manifest.json").takeIf { it.isFile }
                    ?: File(dir, "skin.json").takeIf { it.isFile }
                    ?: File(dir, "pack.json").takeIf { it.isFile }
            }
            val manifestRaw = manifestFile?.let { f -> runCatching { f.readText() }.getOrNull() }
            val manifestJson = manifestRaw?.let { txt -> runCatching { JSONObject(txt) }.getOrNull() }
            val restoredChoices = parseChoices(manifestJson)
            val restoredFields = parseFields(manifestJson)
            val mergedValues = restoredFields.associate { it.id to it.default } + savedValues
            val baseLook = manifestJson?.optJSONObject("look")?.let(::jsonToStringMap).orEmpty()
            val mergedLook = if (restoredFields.isNotEmpty() || baseLook.isNotEmpty()) {
                computeEffectiveLook(baseLook, restoredFields, mergedValues, null)
            } else {
                o.optJSONObject("look")?.let(::jsonToStringMap).orEmpty()
            }
            val richSkin = manifestRaw?.let { rawTxt ->
                SkinParser.parseFromManifestText(
                    moduleId = id,
                    moduleName = o.optString("name", id),
                    manifestText = rawTxt,
                    files = manifestDir,
                    baseUrl = srcLink.takeIf { it.isNotBlank() }?.substringBeforeLast('/'),
                )
            }
            val hasSurface = o.optBoolean("hasSurface", false) ||
                richSkin?.players.orEmpty().any { p -> p.all.any { it is com.darkxvenom.itune.modules.skin.SkinBlock.Surface } }
            ModuleEntry(
                id = id,
                name = o.optString("name", id),
                version = o.optString("version", "1.0"),
                author = o.optString("author").takeIf { it.isNotBlank() },
                description = o.optString("description"),
                adds = adds,
                category = o.optString("category").takeIf { it.isNotBlank() },
                subcategory = o.optString("subcategory").takeIf { it.isNotBlank() },
                flairs = o.optJSONArray("flairs")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
                icon = o.optString("icon").takeIf { it.isNotBlank() },
                banner = o.optString("banner").takeIf { it.isNotBlank() },
                enabled = o.optBoolean("enabled", true),
                origin = origin,
                source = srcLink.takeIf { it.isNotBlank() }?.let { ModuleSourceRef(it, o.optString("sourceLabel").ifBlank { it }) },
                installedAt = o.optLong("installedAt", 0L),
                addedAt = o.optLong("addedAt", 0L),
                choices = restoredChoices,
                fields = restoredFields,
                hasPlayerLayout = o.optBoolean("hasPlayerLayout", false) || richSkin?.players?.isNotEmpty() == true,
                hasSurface = hasSurface,
                localPath = localPath,
                picks = o.optJSONObject("picks")?.let(::jsonToStringMap).orEmpty(),
                values = mergedValues,
                look = mergedLook,
                baseLook = baseLook,
                skin = skin,
                parsedSkin = richSkin,
            )
        }
    }.getOrDefault(emptyList())

    private fun savePacksInternal(list: List<InstalledPackInfo>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject()
                .put("packId", p.packId)
                .put("name", p.name)
                .put("version", p.version)
                .put("iconPath", p.iconPath ?: "")
                .put("official", p.official)
                .put("preinstalled", p.preinstalled)
                .put("providerIds", JSONArray(p.providerIds))
                .put("fingerprint", p.fingerprint))
        }
        prefs?.edit()?.putString(KEY_PACKS, arr.toString())?.apply()
    }

    private fun decodePacks(raw: String): List<InstalledPackInfo> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("packId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            InstalledPackInfo(
                packId = id,
                name = o.optString("name", id),
                version = o.optString("version", "1.0"),
                iconPath = o.optString("iconPath").takeIf { it.isNotBlank() },
                official = o.optBoolean("official", false),
                preinstalled = o.optBoolean("preinstalled", false),
                providerIds = o.optJSONArray("providerIds")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
                fingerprint = o.optString("fingerprint", id),
            )
        }
    }.getOrDefault(emptyList())
}

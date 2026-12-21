// a github project's link turned into the module archive on its newest release

package com.darkxvenom.itune.modules

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException

internal object GitHubReleases {

    /** a project, and the release [tag] when the link named one; null tag means the newest */
    data class Link(val owner: String, val repo: String, val tag: String?)

    /** a release's module asset as github lists it; [stamp] changes whenever the file is uploaded again */
    data class Release(val tag: String, val asset: String, val url: String, val stamp: String)

    sealed interface Found {
        data class Zip(val file: File, val from: String, val release: Release) : Found
        data class Newest(val release: Release) : Found
        data object NoRelease : Found
        data object NoModule : Found
        data object Unreachable : Found
    }

    /** github.com/owner/repo, with /releases, /releases/latest, /releases/tag/v1 or /tree/… after it */
    fun parse(link: String): Link? {
        val trimmed = link.trim().removeSuffix("/")
        val rest = trimmed.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        if (!rest.startsWith("github.com/", ignoreCase = true)) return null
        val parts = rest.substringAfter('/').substringBefore('?').substringBefore('#').split('/').filter { it.isNotEmpty() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        if (!Name.matches(owner) || !Name.matches(repo)) return null
        if (parts.getOrNull(2) in FileViews) return null
        val tag = if (parts.getOrNull(2) == "releases" && parts.getOrNull(3) == "tag") {
            parts.getOrNull(4)?.takeIf { Name.matches(it) && it != "." && it != ".." }
        } else null
        return Link(owner, repo, tag)
    }

    /** the release the link points at and its module asset, without downloading it; blocking */
    fun release(client: OkHttpClient, link: Link): Found {
        val api = "https://api.github.com/repos/${link.owner}/${link.repo}/releases/" + (link.tag?.let { "tags/$it" } ?: "latest")
        val release = try {
            client.newCall(apiRequest(api)).execute().use { response ->
                if (response.code == 404) return Found.NoRelease
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                JSONObject(response.body?.string().orEmpty())
            }
        } catch (_: Exception) {
            return Found.Unreachable
        }
        val asset = pickAsset(release) ?: return Found.NoModule
        val tag = release.optString("tag_name").ifBlank { release.optString("name") }.ifBlank { asset.name }
        return Found.Newest(Release(tag, asset.name, asset.url, asset.stamp))
    }

    /** the release's module file, downloaded into cache; blocking */
    fun download(client: OkHttpClient, cacheDir: File, link: Link): Found {
        val release = when (val found = release(client, link)) {
            is Found.Newest -> found.release
            else -> return found
        }
        val folder = File(cacheDir, "github_modules").apply {
            deleteRecursively()
            mkdirs()
        }
        val target = File(folder, release.asset.replace(Regex("[^A-Za-z0-9._-]"), "-"))
        return try {
            client.newCall(Request.Builder().url(release.url).header("User-Agent", "iTune").build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val stream = response.body?.byteStream() ?: throw IOException("empty body")
                copyCapped(stream, target)
            }
            Found.Zip(target, "github.com/${link.owner}/${link.repo} · ${release.tag}", release)
        } catch (_: Exception) {
            target.delete()
            Found.Unreachable
        }
    }

    private class Asset(val name: String, val url: String, val stamp: String)

    // Accept module archives, packs, JSON manifests, or JS plugins from GitHub releases without any marker lock
    private fun pickAsset(release: JSONObject): Asset? {
        val assets = release.optJSONArray("assets") ?: return null
        val candidates = (0 until assets.length()).mapNotNull { i ->
            val asset = assets.optJSONObject(i) ?: return@mapNotNull null
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            val contentType = asset.optString("content_type").lowercase()
            val lower = name.lowercase()
            val isArchiveExt = lower.endsWith(".zip") || lower.endsWith(".itunepack") || lower.endsWith(".pack") ||
                lower.endsWith("pck") || lower.endsWith(".module") || "zip" in contentType
            val fits = (isArchiveExt || lower.endsWith(".json") || lower.endsWith(".js")) &&
                url.startsWith("https://")
            val stamp = "${asset.optLong("id")}:${asset.optString("updated_at")}:${asset.optLong("size")}"
            if (fits && asset.optLong("size") <= MaxZipBytes) Asset(name, url, stamp) else null
        }
        return candidates.firstOrNull { it.name.contains("module", ignoreCase = true) && it.name.endsWith(".zip", ignoreCase = true) }
            ?: candidates.firstOrNull { it.name.endsWith(".zip", ignoreCase = true) }
            ?: candidates.firstOrNull { it.name.endsWith(".itunepack", ignoreCase = true) || it.name.endsWith(".pack", ignoreCase = true) || it.name.endsWith("pck", ignoreCase = true) }
            ?: candidates.firstOrNull()
    }

    private fun apiRequest(url: String) = Request.Builder()
        .url(url)
        .header("Accept", "application/vnd.github+json")
        .header("User-Agent", "iTune")
        .build()

    private fun copyCapped(input: java.io.InputStream, file: File) {
        var written = 0L
        val buffer = ByteArray(16 * 1024)
        file.outputStream().use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                written += read
                if (written > MaxZipBytes) throw IOException("too big")
                out.write(buffer, 0, read)
            }
        }
    }

    private const val MaxZipBytes = 96L * 1024 * 1024
    private val Name = Regex("[A-Za-z0-9._-]{1,100}")
    private val FileViews = setOf("blob", "raw", "issues", "pulls", "actions", "wiki")
}

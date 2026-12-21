// open module catalog loader, reads JSON catalogs without account or signature checks

package com.darkxvenom.itune.modules

import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.ModuleFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class CatalogModule(
    val name: String,
    val description: String,
    val url: String,
    val adds: Set<ModuleFeature>,
    val author: String?,
    val icon: String? = null,
)

object ModuleCatalog {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun loadFromUrl(url: String): Result<List<FeedModule>> = withContext(Dispatchers.IO) {
        runCatching {
            val text = client.newCall(Request.Builder().url(url).header("User-Agent", "iTune").build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
            val parsed = ModuleFeed.parseCatalogJson(JSONObject(text), sourceUrl = url)
            parsed.modules
        }
    }
}

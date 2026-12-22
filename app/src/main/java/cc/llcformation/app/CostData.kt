package cc.llcformation.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Every state's costs and each state's services. The app carries a full copy, so it opens and works offline, and reads the current
 * figures from llcformation.cc whenever there is a connection.
 */
class CostData(private val context: Context) {
    private fun asset(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }

    fun bundledOverview(): Overview = Feed.overview(asset("states.json"))

    suspend fun bundledServices(code: String): StateServices? = withContext(Dispatchers.IO) {
        runCatching { Feed.services(asset("services/$code.json")) }.getOrNull()
    }

    suspend fun freshOverview(): Overview? = fetch(null)?.let { runCatching { Feed.overview(it) }.getOrNull() }
    suspend fun freshServices(code: String): StateServices? = fetch(code)?.let { runCatching { Feed.services(it) }.getOrNull() }

    private suspend fun fetch(state: String?): String? = withContext(Dispatchers.IO) {
        val address = "${Links.SITE}/api/v1/formation-costs" + state?.let { "?state=" + URLEncoder.encode(it, "UTF-8") }.orEmpty()
        read(address, "application/json")?.decodeToString()
    }

    private fun read(address: String, accept: String): ByteArray? = runCatching {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "LLCformation-Android/1.0 (cc.llcformation.app)")
        connection.setRequestProperty("Accept", accept)
        try {
            if (connection.responseCode == 200) connection.inputStream.use { it.readBytes() } else null
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /** A service's logo: the app's own copy, or the site's for a service added since, kept on the phone once read. */
    suspend fun logo(slug: String): Bitmap? = logos.get(slug) ?: withContext(Dispatchers.IO) {
        val bytes = runCatching { context.assets.open("logos/$slug.png").use { it.readBytes() } }.getOrNull() ?: run {
            val kept = File(context.cacheDir, "logo-$slug.png")
            if (kept.exists()) kept.readBytes()
            else read("${Links.SITE}/brand/providers/$slug.png", "image/png")?.also { runCatching { kept.writeBytes(it) } }
        }
        bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.also { logos.put(slug, it) }
    }

    private companion object {
        val logos = LruCache<String, Bitmap>(60)
    }
}

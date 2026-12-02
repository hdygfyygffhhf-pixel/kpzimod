package com.example.kpzi.coop

import android.content.Context
import android.util.Base64
import com.example.kpzi.domain.model.NexusModDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class RoomModSource(val url: String, val image: String?, val versionVerified: Boolean, val hostProvided: Boolean = false) {
    val site: String get() = when {
        url.contains("nexusmods.com/") -> "Nexus Mods"
        url.contains("moddrop.com/") -> "ModDrop"
        else -> "GitHub"
    }
}

class RoomModSources(
    context: Context,
    private val nexusDetail: suspend (Long) -> NexusModDetail? = { null },
) {
    private val cache = context.getSharedPreferences("kpzi_room_mod_links", Context.MODE_PRIVATE)
    private val parallel = Semaphore(3)
    private val http = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private val json = "application/json".toMediaType()

    suspend fun resolve(mod: RoomMod): RoomModSource? = parallel.withPermit {
        withContext(Dispatchers.IO) {
            val key = MessageDigest.getInstance("SHA-256").digest(mod.json().toString().toByteArray())
                .joinToString("") { "%02x".format(it) }
            val now = System.currentTimeMillis()
            val cached = cache.getString(key, null)?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (cached != null && cached.optLong("expires") > now) {
                return@withContext trustedModUrl(cached.optString("url"))?.let {
                    RoomModSource(it, coverUrl(cached.optString("image")), cached.optBoolean("verified"), cached.optBoolean("host"))
                }
            }

            val fromKeys = mod.updateKeys.firstNotNullOfOrNull(::urlFromUpdateKey)
            val manual = mod.url?.let(::trustedModUrl)?.takeIf { it != fromKeys }
            // The user's source key takes precedence over search results; a host can explicitly
            // supply a different project page. No downloaded files are handled by this lookup.
            val declared = manual ?: fromKeys
            val metadata = if (declared == null || declared.contains("nexusmods.com/")) attempt { smapiMetadata(mod) } else null
            val resolved = declared ?: metadata?.url ?: githubSearch(mod)
            val result = resolved?.let { url ->
                val nexusId = url.takeIf { it.contains("nexusmods.com/") }?.trimEnd('/')?.substringAfterLast('/')?.toLongOrNull()
                val detail = nexusId?.let { attempt { nexusDetail(it) } }
                val drop = if (url.contains("moddrop.com/")) attempt { modDrop(url, mod.version) } else null
                val git = if (url.contains("github.com/")) attempt { githubRelease(url, mod.version) } else null
                val metadataMatch = metadata?.takeIf { it.url.trimEnd('/') == url.trimEnd('/') }?.version
                val versionVerified = when {
                    git != null -> true
                    drop != null -> drop.versionVerified
                    detail != null -> detail.files.any { file -> exactModVersion(file.version, mod.version) } ||
                        exactModVersion(detail.summary.version, mod.version)
                    else -> metadataMatch?.let { exactModVersion(it, mod.version) } == true
                }
                RoomModSource(git ?: drop?.url ?: url, drop?.image ?: coverUrl(detail?.summary?.pictureUrl.orEmpty()), versionVerified, manual != null)
            }

            val editor = cache.edit()
            if (cache.all.size >= 512) {
                cache.all.entries.sortedBy { (_, value) ->
                    runCatching { JSONObject(value as String).optLong("expires") }.getOrDefault(0)
                }.take(32).forEach { editor.remove(it.key) }
            }
            editor.putString(key, JSONObject().put("expires", now + if (result == null) 900_000 else 86_400_000)
                .put("url", result?.url).put("image", result?.image)
                .put("verified", result?.versionVerified).put("host", result?.hostProvided).toString()).apply()
            result
        }
    }

    private data class Metadata(val url: String, val version: String)

    private fun smapiMetadata(mod: RoomMod): Metadata? {
        val query = JSONObject().put("includeExtendedMetadata", true)
            .put("mods", JSONArray().put(JSONObject().put("id", mod.id).put("updateKeys", JSONArray(mod.updateKeys))))
        val req = Request.Builder().url("https://smapi.io/api/v4.0.0/mods").post(query.toString().toRequestBody(json)).build()
        val details = execute(req)?.let { JSONArray(it).optJSONObject(0)?.optJSONObject("metadata") } ?: return null
        val ids = details.optJSONArray("id") ?: return null
        if ((0 until ids.length()).none { ids.optString(it).equals(mod.id, true) }) return null
        val main = details.optJSONObject("main") ?: return null
        val url = trustedModUrl(main.optString("url")) ?: return null
        return Metadata(url, main.optString("version"))
    }

    private fun modDrop(url: String, version: String): RoomModSource? {
        val id = url.trimEnd('/').substringAfterLast('/').substringBefore('-').toLongOrNull() ?: return null
        val query = JSONObject().put("ModIDs", JSONArray().put(id)).put("Mods", true).put("Files", true)
        val req = Request.Builder().url("https://www.moddrop.com/api/mods/data").post(query.toString().toRequestBody(json)).build()
        val result = execute(req)?.let(::JSONObject)?.optJSONObject("mods")?.optJSONObject(id.toString()) ?: return null
        val project = result.optJSONObject("mod") ?: return null
        if (project.optLong("id") != id || project.optString("gameTitle") != "Stardew Valley" ||
            project.optBoolean("isDeleted") || !project.optBoolean("isPublished")) return null
        val canonical = trustedModUrl(project.optString("pageUrl"))?.takeIf { it.contains("moddrop.com/") } ?: url
        val files = result.optJSONArray("files")
        val verified = files != null && (0 until files.length()).any { index ->
            val file = files.optJSONObject(index) ?: return@any false
            !file.optBoolean("isDeleted") && !file.optBoolean("isHidden") && exactModVersion(file.optString("version"), version)
        }
        return RoomModSource(canonical, coverUrl(project.optJSONObject("icons")?.optString("md").orEmpty()), verified)
    }

    private fun githubSearch(mod: RoomMod): String? {
        val name = mod.name.filter { it.isLetterOrDigit() || it in " ._-" }.take(100).trim()
        val author = mod.author.filter { it.isLetterOrDigit() || it in " ._-" }.take(64).trim()
        val id = mod.id.filter { it.isLetterOrDigit() || it in "._-" }.take(128)
        if (name.isEmpty() || id.isEmpty()) return null
        val queries = listOf("\"$id\" in:readme Stardew", "\"$name\" in:name,description Stardew").distinct()
        for (query in queries) {
            val url = "https://api.github.com/search/repositories".toHttpUrl().newBuilder()
                .addQueryParameter("q", query).addQueryParameter("per_page", "3").build()
            val products = github(Request.Builder().url(url))?.optJSONArray("items") ?: continue
            for (i in 0 until products.length()) {
                val item = products.optJSONObject(i) ?: continue
                val repo = item.optString("full_name")
                val page = trustedModUrl("https://github.com/$repo/releases") ?: continue
                // Never link a name-only match. Confirm the UniqueID in the repository's manifest.
                val contents = github(Request.Builder().url("https://api.github.com/repos/$repo/contents/manifest.json")) ?: continue
                if (contents.optLong("size") !in 1..65_536 || contents.optString("encoding") != "base64") continue
                val manifest = JSONObject(String(Base64.decode(contents.getString("content"), Base64.DEFAULT), Charsets.UTF_8))
                if (manifest.optString("UniqueID").equals(mod.id, true) &&
                    (author.isEmpty() || manifest.optString("Author").equals(author, true)) &&
                    manifest.optString("Name").equals(mod.name, true)) return page
            }
        }
        return null
    }

    private fun githubRelease(url: String, version: String): String? {
        if (!roomVersionPattern.matches(version)) return null
        val parts = url.removePrefix("https://github.com/").split('/')
        val repo = parts.take(2).joinToString("/")
        val tagInUrl = parts.getOrNull(4)
        for (tag in listOfNotNull(tagInUrl, "v$version", version).distinct()) {
            if (!exactModVersion(tag.removePrefix("v"), version)) continue
            val release = github(Request.Builder().url("https://api.github.com/repos/$repo/releases/tags/$tag")) ?: continue
            if (release.optBoolean("draft") || !exactModVersion(release.optString("tag_name").removePrefix("v"), version)) continue
            trustedModUrl(release.optString("html_url"))?.let { if (it.startsWith("https://github.com/$repo/releases/tag/")) return it }
        }
        return null
    }

    private fun github(builder: Request.Builder): JSONObject? = execute(
        builder.header("Accept", "application/vnd.github+json").header("User-Agent", "KPZI-Mod-Manager").build(),
    )?.let(::JSONObject)

    private fun execute(request: Request): String? = http.newCall(request).execute().use { res ->
        if (res.code == 404) return null
        if (!res.isSuccessful) throw IOException("Source lookup HTTP ${res.code}")
        res.body?.boundedText()
    }

    private fun ResponseBody.boundedText(): String? {
        val io = source()
        if (io.request(1_048_577)) return null
        return io.readUtf8()
    }

    private suspend fun <T> attempt(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun coverUrl(value: String): String? {
        val url = runCatching { value.toHttpUrl() }.getOrNull() ?: return null
        return value.takeIf { url.isHttps && url.port == 443 && url.username.isEmpty() && url.password.isEmpty() &&
            (url.host == "staticdelivery.nexusmods.com" || url.host == "images.nexusmods.com" ||
                (url.host == "moddropstorage.blob.core.windows.net" && url.encodedPath.startsWith("/modicons/"))) }
    }
}

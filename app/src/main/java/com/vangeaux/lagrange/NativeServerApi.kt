package com.vangeaux.lagrange

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

internal typealias NativeServerRequest = suspend (String, String, String?) -> String

internal enum class NativeRequestMedium(val wire: String) {
    EBOOK("ebook"), AUDIOBOOK("audiobook")
}

internal data class NativeRequestCandidate(
    val title: String,
    val authors: List<String> = emptyList(),
    val provider: String? = null,
    val providerId: String? = null,
    val isbn10: String? = null,
    val isbn13: String? = null,
    val subtitle: String? = null,
    val seriesName: String? = null,
    val seriesIndex: Int? = null,
    val publishedYear: Int? = null
)

internal data class NativeRequestAvailability(
    val owned: Boolean,
    val alreadySubscribed: Boolean
) {
    val canRequest: Boolean get() = !owned && !alreadySubscribed
}

private fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }

private fun JSONObject.intOrNull(key: String): Int? =
    if (isNull(key)) null else optInt(key, -1).takeIf { it >= 0 }

internal fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

internal fun parseNativeMetadataCandidates(stream: String): List<NativeRequestCandidate> =
    stream.lineSequence()
        .filter { it.startsWith("data:") }
        .mapNotNull { line ->
            val obj = try { JSONObject(line.removePrefix("data:").trim()) } catch (_: org.json.JSONException) { return@mapNotNull null }
            val provider = obj.stringOrNull("provider") ?: return@mapNotNull null
            val providerId = obj.stringOrNull("providerId") ?: return@mapNotNull null
            val title = obj.stringOrNull("displayTitle") ?: obj.stringOrNull("title") ?: return@mapNotNull null
            val authors = obj.optJSONArray("authors")?.let { values ->
                (0 until values.length()).mapNotNull { index ->
                    if (values.isNull(index)) null else values.optString(index).takeIf { it.isNotBlank() }
                }
            }.orEmpty()
            NativeRequestCandidate(
                title, authors, provider, providerId, obj.stringOrNull("isbn10"),
                obj.stringOrNull("isbn13"), obj.stringOrNull("subtitle"),
                obj.stringOrNull("seriesName"),
                obj.stringOrNull("seriesIndex")?.toDoubleOrNull()?.toInt()?.takeIf { it >= 0 },
                obj.intOrNull("publishedYear")
            )
        }.distinctBy { it.provider to it.providerId }.take(100).toList()

internal fun nativeMetadataSearchPath(title: String, author: String, isbn: String, media: Set<NativeRequestMedium>): String {
    require(media.isNotEmpty())
    require(listOf(title, author, isbn).any { it.isNotBlank() })
    val query = buildList {
        if (title.isNotBlank()) add("title" to title.trim())
        if (author.isNotBlank()) add("author" to author.trim())
        if (isbn.isNotBlank()) add("isbn" to isbn.trim())
        if (media.size == 1) add("mediaKind" to media.first().wire)
        else add("mediaKinds" to NativeRequestMedium.entries.filter { it in media }.joinToString(",") { it.wire })
        add("resultsPerProvider" to "5")
    }.joinToString("&") { (key, value) -> key + "=" + URLEncoder.encode(value, "UTF-8") }
    return "/api/v1/metadata-fetch/stream?" + query
}

internal fun nativeAvailabilityPayload(candidate: NativeRequestCandidate, media: List<NativeRequestMedium>): JSONObject =
    JSONObject().put("items", JSONArray().apply {
        media.forEach { medium ->
            put(JSONObject().apply {
                put("title", candidate.title)
                candidate.authors.firstOrNull()?.let { put("author", it) }
                candidate.isbn13?.let { put("isbn13", it) }
                candidate.provider?.let { put("providerKey", it) }
                candidate.providerId?.let { put("providerId", it) }
                put("mediaKind", medium.wire)
            })
        }
    })

internal fun nativeRequestPayload(candidate: NativeRequestCandidate, media: Set<NativeRequestMedium>): JSONObject {
    require(media.isNotEmpty())
    require(candidate.title.isNotBlank())
    return JSONObject().apply {
        put("title", candidate.title)
        put("authors", JSONArray(candidate.authors))
        candidate.provider?.let { put("providerKey", it) }
        candidate.providerId?.let { put("providerId", it) }
        candidate.isbn10?.let { put("isbn10", it) }
        candidate.isbn13?.let { put("isbn13", it) }
        candidate.subtitle?.let { put("subtitle", it) }
        candidate.seriesName?.let { put("seriesName", it) }
        candidate.seriesIndex?.let { put("seriesIndex", it) }
        candidate.publishedYear?.let { put("publishedYear", it) }
        if (media.size == 1) put("mediaKind", media.first().wire)
        else {
            put("ebook", JSONObject())
            put("audiobook", JSONObject())
        }
    }
}

internal enum class NativeTool(
    val statusPath: String,
    val startPath: String
) {
    VERIFICATION("/api/v1/maintenance/content-verification/background/status", "/api/v1/maintenance/content-verification/background/run"),
    CHAPTERS("/api/v1/chapter-health/lookups/state", "/api/v1/chapter-health/lookups"),
    INTEGRITY("/api/v1/maintenance/library-integrity/scan-status", "/api/v1/maintenance/library-integrity/scan-now")
}

internal fun nativeToolIsRunning(tool: NativeTool, status: JSONObject): Boolean =
    when (tool) {
        NativeTool.CHAPTERS -> status.optInt("queued") > 0 || status.optJSONObject("processing") != null
        else -> status.optString("status") in setOf("running", "waiting_for_provider")
    }

internal class NativeServerApi(private val request: NativeServerRequest) {
    suspend fun search(title: String, author: String, isbn: String, media: Set<NativeRequestMedium>): List<NativeRequestCandidate> =
        parseNativeMetadataCandidates(request(nativeMetadataSearchPath(title, author, isbn, media), "GET", null))

    suspend fun availability(candidate: NativeRequestCandidate, media: List<NativeRequestMedium>): Map<NativeRequestMedium, NativeRequestAvailability> {
        val response = JSONArray(request("/api/v1/book-requests/availability", "POST", nativeAvailabilityPayload(candidate, media).toString()))
        check(response.length() == media.size)
        return media.mapIndexed { index, medium ->
            val item = response.getJSONObject(index)
            medium to NativeRequestAvailability(!item.isNull("ownedBookId"), item.optBoolean("alreadySubscribed"))
        }.toMap()
    }

    suspend fun submit(candidate: NativeRequestCandidate, media: Set<NativeRequestMedium>) {
        val path = if (media.size == 1) "/api/v1/book-requests" else "/api/v1/book-requests/pairs"
        request(path, "POST", nativeRequestPayload(candidate, media).toString())
    }

    suspend fun status(tool: NativeTool): JSONObject {
        val raw = request(tool.statusPath, "GET", null)
        return if (raw.trim() == "null") JSONObject() else JSONObject(raw)
    }

    suspend fun start(tool: NativeTool) {
        val payload = if (tool == NativeTool.CHAPTERS) JSONObject().put("allEligible", true) else JSONObject()
        request(tool.startPath, "POST", payload.toString())
    }

    suspend fun reviewPage(page: Int): JSONObject =
        JSONObject(request("/api/v1/maintenance/content-verification?page=$page&pageSize=20&filter=needs_review", "GET", null))

    suspend fun review(fileId: Int, status: String) {
        require(fileId > 0)
        require(status in setOf("confirmed_mismatch", "false_positive", "needs_recheck"))
        request("/api/v1/maintenance/content-verification/$fileId/review", "PATCH",
            JSONObject().put("reviewStatus", status).toString())
    }
}

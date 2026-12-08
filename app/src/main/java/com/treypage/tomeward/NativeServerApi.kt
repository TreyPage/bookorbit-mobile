package com.treypage.tomeward

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.take
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

internal typealias NativeServerRequest = suspend (String, String, String?) -> String
internal typealias NativeServerStream = (String) -> Flow<String>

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
    val publishedYear: Int? = null,
    val coverUrl: String? = null,
    val language: String? = null,
    val targetBookId: Int? = null
)

internal fun nativeCandidateFromBook(detail: BookDetailInfo, supportsTargetBook: Boolean): NativeRequestCandidate =
    NativeRequestCandidate(
        title = detail.book.title,
        authors = listOfNotNull(detail.book.author),
        isbn10 = detail.isbn10,
        isbn13 = detail.isbn13,
        subtitle = detail.subtitle,
        seriesName = detail.book.seriesName,
        seriesIndex = detail.book.seriesIndex?.toInt()?.takeIf { it >= 0 },
        coverUrl = detail.book.coverUrl,
        targetBookId = detail.book.id.toIntOrNull()?.takeIf { supportsTargetBook && it > 0 }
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
                obj.intOrNull("publishedYear"), obj.stringOrNull("coverUrl"), obj.stringOrNull("language")
            )
        }.distinctBy { it.provider to it.providerId }.take(100).toList()

internal data class NativeRequestGroup(val key: String, val editions: List<NativeRequestCandidate>) {
    val candidate: NativeRequestCandidate get() = editions.first()
}

private fun nativeWorkToken(value: String): String = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
    .lowercase(java.util.Locale.ROOT).trim().replace(Regex("\\s+"), " ")

internal fun groupNativeRequests(candidates: List<NativeRequestCandidate>): List<NativeRequestGroup> =
    candidates.groupBy { candidate ->
        // Retain edition qualifiers in titles (including dramatized adaptations and numbered parts).
        // Unknown authors cannot safely establish work identity.
        val author = candidate.authors.firstOrNull()?.let(::nativeWorkToken)
        if (author.isNullOrEmpty()) "record:${candidate.provider}:${candidate.providerId}:${candidate.title}"
        else "${nativeWorkToken(candidate.title)}|$author"
    }.map { (key, editions) ->
        NativeRequestGroup(key, editions.sortedByDescending {
            (if (it.coverUrl != null) 4 else 0) + (if (it.isbn13 != null) 2 else 0) + (if (it.publishedYear != null) 1 else 0)
        })
    }

internal fun nativeMetadataSearchPath(title: String, author: String, isbn: String, media: Set<NativeRequestMedium>, boundedSearch: Boolean = true): String {
    require(media.isNotEmpty())
    require(listOf(title, author, isbn).any { it.isNotBlank() })
    val query = buildList {
        if (title.isNotBlank()) add("title" to title.trim())
        if (author.isNotBlank()) add("author" to author.trim())
        if (isbn.isNotBlank()) add("isbn" to isbn.trim())
        if (media.size == 1) add("mediaKind" to media.first().wire)
        else add("mediaKinds" to NativeRequestMedium.entries.filter { it in media }.joinToString(",") { it.wire })
        if (boundedSearch) add("resultsPerProvider" to "5")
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

internal fun nativeRequestPayload(candidate: NativeRequestCandidate, media: Set<NativeRequestMedium>, language: String? = null): JSONObject {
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
        language?.trim()?.takeIf { it.isNotEmpty() }?.let { put("language", it) }
        candidate.coverUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { put("coverUrl", it) }
        if (media.size == 1) {
            put("mediaKind", media.first().wire)
            candidate.targetBookId?.let { put("targetBookId", it) }
        } else {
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

internal val nativeMetadataIssues = listOf("all", "missingTitle", "missingAuthor", "missingDescription", "missingSeriesPosition", "identityConflict", "staleVerification")

internal fun nativeChapterPoints(input: String): List<Long>? {
    val parts = input.split(",").map { it.trim() }
    if (parts.size !in 1..4 || parts.any { !Regex("[0-9]+(?:\\.[0-9]{1,3})?").matches(it) }) return null
    return parts.map { part ->
        val seconds = part.toDoubleOrNull() ?: return null
        if (!seconds.isFinite() || seconds > 9007199254740.0) return null
        kotlin.math.round(seconds * 1000).toLong()
    }.distinct()
}

internal fun nativeCanSuggest(entry: JSONObject): Boolean =
    !entry.optBoolean("stale", true) &&
        entry.optString("status") in setOf("match", "mismatch") &&
        entry.optString("reviewStatus") !in setOf("false_positive", "needs_recheck") &&
        entry.optDouble("confidence", 0.0) >= 0.85 &&
        !entry.stringOrNull("detectedTitle").isNullOrBlank() &&
        !entry.stringOrNull("detectedAuthor").isNullOrBlank()

internal data class NativeChapterBook(val id: Int, val title: String, val authors: String, val library: String)

internal fun parseNativeChapterBooks(raw: String): List<NativeChapterBook> =
    JSONArray(raw).objects().mapNotNull { row ->
        val id = row.optInt("id")
        val formats = row.optJSONArray("formats") ?: return@mapNotNull null
        val audio = (0 until formats.length()).any {
            formats.optString(it).lowercase(java.util.Locale.ROOT) in setOf("m4b", "m4a", "mp3", "opus", "ogg", "flac")
        }
        if (id <= 0 || !audio) return@mapNotNull null
        val authors = row.optJSONArray("authors")
        NativeChapterBook(id, row.stringOrNull("title").orEmpty(),
            authors?.let { names -> (0 until names.length()).mapNotNull { index ->
                if (names.isNull(index)) null else names.optString(index).takeIf { it.isNotBlank() }
            }.joinToString(", ") }.orEmpty(), row.stringOrNull("libraryName").orEmpty())
    }.distinctBy { it.id }

internal class NativeServerApi(private val stream: NativeServerStream? = null, private val request: NativeServerRequest) {
    suspend fun search(title: String, author: String, isbn: String, media: Set<NativeRequestMedium>, boundedSearch: Boolean = true): List<NativeRequestCandidate> =
        parseNativeMetadataCandidates(request(nativeMetadataSearchPath(title, author, isbn, media, boundedSearch), "GET", null))

    fun searchProgress(title: String, author: String, isbn: String, media: Set<NativeRequestMedium>, boundedSearch: Boolean): Flow<NativeRequestCandidate> = flow {
        val source = stream
        if (source == null) {
            search(title, author, isbn, media, boundedSearch).forEach { emit(it) }
        } else {
            val seen = mutableSetOf<Pair<String?, String?>>()
            source(nativeMetadataSearchPath(title, author, isbn, media, boundedSearch)).collect { line ->
                val candidate = parseNativeMetadataCandidates(line).firstOrNull()
                if (candidate != null && seen.add(candidate.provider to candidate.providerId)) emit(candidate)
            }
        }
    }.take(100)

    suspend fun capabilities(): NativeServerCapabilities {
        val account = JSONObject(request("/api/v1/auth/me", "GET", null))
        val info = try {
            JSONObject(request("/api/v1/app-info", "GET", null))
        } catch (failure: HttpRequestException) {
            if (failure.code != 404 && failure.code != 403) throw failure
            JSONObject()
        }
        return NativeServerCapabilities.parse(info, account)
    }

    suspend fun availability(candidate: NativeRequestCandidate, media: List<NativeRequestMedium>): Map<NativeRequestMedium, NativeRequestAvailability> {
        val response = JSONArray(request("/api/v1/book-requests/availability", "POST", nativeAvailabilityPayload(candidate, media).toString()))
        check(response.length() == media.size)
        return media.mapIndexed { index, medium ->
            val item = response.getJSONObject(index)
            medium to NativeRequestAvailability(!item.isNull("ownedBookId"), item.optBoolean("alreadySubscribed"))
        }.toMap()
    }

    suspend fun submit(candidate: NativeRequestCandidate, media: Set<NativeRequestMedium>, language: String? = null) {
        val path = if (media.size == 1) "/api/v1/book-requests" else "/api/v1/book-requests/pairs"
        request(path, "POST", nativeRequestPayload(candidate, media, language).toString())
    }

    suspend fun groupAvailability(groups: List<NativeRequestGroup>, media: List<NativeRequestMedium>): Map<String, Map<NativeRequestMedium, NativeRequestAvailability>> {
        if (media.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, Map<NativeRequestMedium, NativeRequestAvailability>>()
        // The server caps each batch at 50 candidate/medium pairs.
        groups.chunked(50 / media.size).forEach { batch ->
            val items = JSONArray()
            batch.forEach { group ->
                val entries = nativeAvailabilityPayload(group.candidate, media).getJSONArray("items")
                for (i in 0 until entries.length()) items.put(entries.getJSONObject(i))
            }
            val response = JSONArray(request("/api/v1/book-requests/availability", "POST", JSONObject().put("items", items).toString()))
            check(response.length() == items.length())
            batch.forEachIndexed { index, group ->
                result[group.key] = media.mapIndexed { offset, medium ->
                    val entry = response.getJSONObject(index * media.size + offset)
                    medium to NativeRequestAvailability(!entry.isNull("ownedBookId"), entry.optBoolean("alreadySubscribed"))
                }.toMap()
            }
        }
        return result
    }

    suspend fun defaultDestinations(): JSONObject =
        JSONObject(request("/api/v1/book-requests/default-destinations", "GET", null))

    suspend fun status(tool: NativeTool): JSONObject {
        val raw = request(tool.statusPath, "GET", null)
        return if (raw.trim() == "null") JSONObject() else JSONObject(raw)
    }

    suspend fun start(tool: NativeTool) {
        val payload = if (tool == NativeTool.CHAPTERS) JSONObject().put("allEligible", true) else JSONObject()
        request(tool.startPath, "POST", payload.toString())
    }

    suspend fun metadataHealth(page: Int, issue: String): JSONObject {
        require(page > 0 && issue in nativeMetadataIssues)
        return JSONObject(request("/api/v1/maintenance/metadata-health?page=$page&pageSize=20&issue=$issue", "GET", null))
    }

    suspend fun metadataEvidence(bookId: Int): JSONArray {
        require(bookId > 0)
        return JSONArray(request("/api/v1/maintenance/metadata-health/$bookId/evidence", "GET", null))
    }

    suspend fun metadataSuggestions(bookId: Int, fileId: Int): JSONObject {
        require(bookId > 0 && fileId > 0)
        return JSONObject(request("/api/v1/maintenance/metadata-health/$bookId/suggestions?fileId=$fileId", "GET", null))
    }

    suspend fun searchChapterBooks(query: String): List<NativeChapterBook> {
        val value = query.trim()
        require(value.isNotEmpty() && value.length <= 500)
        return parseNativeChapterBooks(request("/api/v1/books/search?q=" + URLEncoder.encode(value, "UTF-8") + "&limit=20", "GET", null))
    }

    suspend fun chapterAssist(bookId: Int, points: List<Long>, discover: Boolean): JSONObject {
        require(bookId > 0 && points.size in 1..4 && points.all { it >= 0 })
        val base = "/api/v1/books/$bookId/chapters"
        val revision = JSONObject(request(base, "GET", null)).getString("revision")
        val body = JSONObject().put("baseRevision", revision).put("points", JSONArray(points)).put("discover", discover)
        return JSONObject(request("$base/assist", "POST", body.toString()))
    }

    suspend fun reviewPage(page: Int, allFiles: Boolean = false): JSONObject =
        JSONObject(request("/api/v1/maintenance/content-verification?page=$page&pageSize=20&filter=${if (allFiles) "all" else "needs_review"}", "GET", null))

    suspend fun verificationProviders(): JSONObject =
        JSONObject(request("/api/v1/maintenance/content-verification/background/providers", "GET", null))

    suspend fun verificationSchedule(): JSONObject =
        JSONObject(request("/api/v1/maintenance/content-verification/background/settings", "GET", null))

    suspend fun verificationControl(action: String) {
        require(action in setOf("pause", "resume", "cancel", "retry"))
        request("/api/v1/maintenance/content-verification/background/$action", "POST", "{}")
    }

    suspend fun verifyFile(fileId: Int) {
        require(fileId > 0)
        request("/api/v1/maintenance/content-verification/$fileId/verify", "POST", "{}")
    }

    suspend fun verificationHistory(fileId: Int): JSONArray {
        require(fileId > 0)
        return JSONArray(request("/api/v1/maintenance/content-verification/$fileId/history", "GET", null))
    }

    suspend fun chapterReviewPage(page: Int): JSONObject =
        JSONObject(request("/api/v1/chapter-health/books?category=needs_review&page=$page&pageSize=20", "GET", null))

    suspend fun cancelQueuedChapters() {
        request("/api/v1/chapter-health/lookups/queued", "DELETE", null)
    }

    suspend fun clearFinishedChapters() {
        request("/api/v1/chapter-health/lookups/finished", "DELETE", null)
    }

    suspend fun dismissChapterReview(bookId: Int) {
        require(bookId > 0)
        request("/api/v1/chapter-health/lookups/$bookId", "DELETE", null)
    }

    suspend fun review(fileId: Int, status: String) {
        require(fileId > 0)
        require(status in setOf("confirmed_mismatch", "false_positive", "needs_recheck"))
        request("/api/v1/maintenance/content-verification/$fileId/review", "PATCH",
            JSONObject().put("reviewStatus", status).toString())
    }
}

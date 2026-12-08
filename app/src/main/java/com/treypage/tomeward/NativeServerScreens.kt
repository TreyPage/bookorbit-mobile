package com.treypage.tomeward

import androidx.activity.compose.BackHandler
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

@Composable
private fun NativeServerPageContainer(title: String, onClose: () -> Unit, onBack: () -> Unit,
    embedded: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (embedded) {
        BackHandler(onBack = onBack)
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    } else NativeServerDialog(title, onClose, onBack, content)
}

@Composable
internal fun NativeServerDialog(title: String, onClose: () -> Unit, onBack: () -> Unit = onClose,
    content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onClose) { Text(stringResource(R.string.common_close)) }
                }
                content()
            }
        }
    }
}

internal fun NativeRequestMedium.labelRes(): Int = when (this) {
    NativeRequestMedium.EBOOK -> R.string.native_request_ebook
    NativeRequestMedium.AUDIOBOOK -> R.string.native_request_audiobook
}

private fun NativeTool.labelRes(): Int = when (this) {
    NativeTool.VERIFICATION -> R.string.native_tool_verification
    NativeTool.CHAPTERS -> R.string.native_tool_chapters
    NativeTool.INTEGRITY -> R.string.native_tool_integrity
}

private fun Throwable.rethrowCancellation() {
    if (this is CancellationException) throw this
}

@Composable
internal fun NativeRequestsDialog(api: NativeServerApi, onClose: () -> Unit, imageLoader: (suspend (String) -> ByteArray?)? = null, capabilities: NativeServerCapabilities? = null, initialRequest: Pair<NativeRequestCandidate, NativeRequestMedium>? = null, embedded: Boolean = false) {
    val scope = rememberCoroutineScope()
    val resultsListState = rememberLazyListState()
    var title by remember { mutableStateOf(initialRequest?.first?.title.orEmpty()) }
    var author by remember { mutableStateOf(initialRequest?.first?.authors?.firstOrNull().orEmpty()) }
    var isbn by remember { mutableStateOf(initialRequest?.first?.isbn13.orEmpty()) }
    var media by remember { mutableStateOf(initialRequest?.let { setOf(it.second) } ?: if (capabilities?.pairRequests == false) setOf(NativeRequestMedium.EBOOK) else setOf(NativeRequestMedium.EBOOK, NativeRequestMedium.AUDIOBOOK)) }
    var candidates by remember { mutableStateOf<List<NativeRequestCandidate>>(emptyList()) }
    val groups = remember(candidates) { groupNativeRequests(candidates) }
    var groupAvailability by remember { mutableStateOf<Map<String, Map<NativeRequestMedium, NativeRequestAvailability>>>(emptyMap()) }
    var destinations by remember { mutableStateOf<JSONObject?>(null) }
    var language by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<NativeRequestGroup?>(null) }
    var searchComplete by remember { mutableStateOf(false) }
    var availabilityRevision by remember { mutableIntStateOf(0) }
    var searchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var seriesBatch by remember { mutableStateOf<List<NativeRequestGroup>?>(null) }
    LaunchedEffect(api, groups, media, searchComplete, availabilityRevision) {
        groupAvailability = emptyMap()
        if (searchComplete && groups.isNotEmpty() && media.isNotEmpty()) {
            try {
                groupAvailability = api.groupAvailability(groups, NativeRequestMedium.entries.filter { it in media })
            } catch (failure: Exception) { failure.rethrowCancellation() }
        }
    }
    LaunchedEffect(api) {
        try { destinations = api.defaultDestinations() }
        catch (failure: Exception) { failure.rethrowCancellation() }
    }
    var selected by remember { mutableStateOf<NativeRequestCandidate?>(null) }
    var availability by remember { mutableStateOf<Map<NativeRequestMedium, NativeRequestAvailability>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf<Set<NativeRequestMedium>>(emptySet()) }
    fun clearSelection() {
        selected = null
        selectedGroup = null
        availability = emptyMap()
        submitted = emptySet()
        error = false
    }
    fun choose(candidate: NativeRequestCandidate) {
        selected = candidate
        availability = emptyMap()
        submitted = emptySet()
        error = false
        busy = true
        scope.launch {
            try {
                availability = api.availability(candidate, NativeRequestMedium.entries.filter { it in media })
            } catch (failure: Exception) {
                failure.rethrowCancellation()
                error = true
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(initialRequest) {
        initialRequest?.let { choose(it.first) }
    }
    seriesBatch?.let { batch ->
        NativeSeriesRequestsDialog(api, batch, media, language, onClose = {
            seriesBatch = null
            availabilityRevision++
            selected?.let { choose(it) }
        })
        return
    }
    val back: () -> Unit = { if (selected != null) { if (!busy) clearSelection() } else onClose() }
    NativeServerPageContainer(stringResource(R.string.native_requests_title), onClose, back, embedded) {
        if (selected == null) {
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton(onClick = { searchJob?.cancel() }) { Text(stringResource(R.string.common_cancel)) }
            }
            if (candidates.isNotEmpty()) {
                TextButton(onClick = { scope.launch { resultsListState.scrollToItem(0) } }) {
                    Text(stringResource(R.string.native_request_edit_search))
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("native-request-results"),
                state = resultsListState,
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "search-form") {
                    OutlinedTextField(title, { title = it.take(500); clearSelection(); candidates = emptyList(); searched = false },
                        Modifier.fillMaxWidth().testTag("native-request-title"), enabled = !busy, singleLine = true,
                        label = { Text(stringResource(R.string.native_request_title)) })
                    OutlinedTextField(author, { author = it.take(255); clearSelection(); candidates = emptyList(); searched = false },
                        Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                        label = { Text(stringResource(R.string.native_request_author)) })
                    OutlinedTextField(isbn, { isbn = it.take(30); clearSelection(); candidates = emptyList(); searched = false },
                        Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                        label = { Text(stringResource(R.string.native_request_isbn)) })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NativeRequestMedium.entries.forEach { medium ->
                            Checkbox(checked = medium in media, enabled = !busy, onCheckedChange = { checked ->
                                media = if (checked && capabilities?.pairRequests == false) setOf(medium) else if (checked) media + medium else media - medium
                                clearSelection()
                                candidates = emptyList()
                                searched = false
                            })
                            Text(stringResource(medium.labelRes()))
                        }
                    }
                    Button(
                        modifier = Modifier.testTag("native-request-search"),
                        enabled = !busy && media.isNotEmpty() && listOf(title, author, isbn).any { it.isNotBlank() },
                        onClick = {
                            clearSelection()
                            busy = true
                            searched = false
                            searchComplete = false
                            candidates = emptyList()
                            searchJob = scope.launch {
                                try {
                                    api.searchProgress(title, author, isbn, media, capabilities?.boundedSearch != false).collect { result ->
                                        val first = candidates.isEmpty()
                                        candidates = candidates + result
                                        if (first) resultsListState.scrollToItem(1)
                                    }
                                    searched = true
                                } catch (failure: CancellationException) {
                                    throw failure
                                } catch (failure: Exception) {
                                    failure.rethrowCancellation()
                                    error = true
                                } finally { searchComplete = true; busy = false }
                            }
                        }
                    ) { Text(stringResource(R.string.native_request_search)) }
                    TextButton(enabled = !busy && media.isNotEmpty() && title.isNotBlank(), onClick = {
                        val normalizedIsbn = isbn.replace("-", "").replace(" ", "")
                        choose(NativeRequestCandidate(title.trim(), listOf(author.trim()).filter { it.isNotEmpty() },
                            isbn10 = normalizedIsbn.takeIf { it.length == 10 },
                            isbn13 = normalizedIsbn.takeIf { it.length == 13 }))
                    }) { Text(stringResource(R.string.native_request_manual)) }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error) {
                        Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
                    }
                    if (searched && candidates.isEmpty()) Text(stringResource(R.string.native_request_no_results))
                }
                items(groups, key = { it.key }) { group ->
                    val candidate = group.candidate
                    Card(Modifier.fillMaxWidth().testTag("native-request-result-${candidate.provider}-${candidate.providerId}")
                        .clickable(enabled = !busy) { selectedGroup = group; choose(candidate) }) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            NativeRequestCover(candidate.coverUrl, imageLoader)
                            Column(Modifier.weight(1f)) {
                                Text(candidate.title, style = MaterialTheme.typography.titleMedium)
                                if (candidate.authors.isNotEmpty()) Text(candidate.authors.joinToString())
                                candidate.seriesName?.let { Text(listOfNotNull(it, candidate.seriesIndex?.toString()).joinToString(" · ")) }
                                Text(group.editions.mapNotNull { it.provider }.distinct().joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall)
                                media.forEach { medium ->
                                    groupAvailability[group.key]?.get(medium)?.let { result ->
                                        val status = if (result.owned) R.string.native_request_owned else if (result.alreadySubscribed) R.string.native_request_existing else R.string.native_request_available
                                        Text(stringResource(R.string.native_request_availability, stringResource(medium.labelRes()), stringResource(status)),
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val candidate = requireNotNull(selected)
            TextButton(enabled = !busy, onClick = { clearSelection() },
                modifier = Modifier.testTag("native-request-back-results")) {
                Text(stringResource(R.string.native_request_back_results))
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("native-request-detail"),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error) {
                        Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
                        TextButton(enabled = !busy, onClick = { choose(candidate) }) { Text(stringResource(R.string.common_retry)) }
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(candidate.title, style = MaterialTheme.typography.titleMedium)
                            if (candidate.authors.isNotEmpty()) Text(candidate.authors.joinToString())
                            NativeRequestCover(candidate.coverUrl, imageLoader)
                            val seriesMatches = matchingNativeSeries(candidate, groups)
                            if (seriesMatches.size > 1) {
                                TextButton(enabled = !busy, onClick = { seriesBatch = seriesMatches }) {
                                    Text(stringResource(R.string.native_series_request_title))
                                }
                            }
                            selectedGroup?.takeIf { it.editions.size > 1 }?.let { group ->
                                Text(stringResource(R.string.native_request_editions), style = MaterialTheme.typography.titleSmall)
                                group.editions.forEach { edition ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = edition == candidate, enabled = !busy && submitted.isEmpty(),
                                            onClick = { choose(edition) })
                                        Text(listOfNotNull(edition.provider, edition.isbn13 ?: edition.isbn10,
                                            edition.language, edition.publishedYear?.toString()).joinToString(" · "))
                                    }
                                }
                            }
                            OutlinedTextField(language, { language = it.take(20) }, Modifier.fillMaxWidth(),
                                enabled = !busy && submitted.isEmpty(), singleLine = true,
                                label = { Text(stringResource(R.string.native_request_language)) })
                            media.forEach { medium ->
                                destinations?.optJSONObject(medium.wire)?.let { destination ->
                                    if (!destination.isNull("libraryName")) {
                                        Text(stringResource(R.string.native_request_destination, stringResource(medium.labelRes()), destination.optString("libraryName")))
                                    }
                                }
                                val result = availability[medium]
                                val stateRes = when {
                                    medium in submitted -> R.string.native_request_sent
                                    result == null -> R.string.native_request_check_required
                                    result.owned -> R.string.native_request_owned
                                    result.alreadySubscribed -> R.string.native_request_existing
                                    else -> R.string.native_request_available
                                }
                                Text(stringResource(R.string.native_request_availability, stringResource(medium.labelRes()), stringResource(stateRes)))
                            }
                            val allowed = media.filter { availability[it]?.canRequest == true }.toSet()
                            Button(modifier = Modifier.testTag("native-request-submit"),
                                enabled = !busy && submitted.isEmpty() && allowed.isNotEmpty() && availability.keys.containsAll(media), onClick = {
                                busy = true
                                error = false
                                scope.launch {
                                    try {
                                        // Check again immediately before the mutation. The server remains authoritative.
                                        val latest = api.availability(candidate, NativeRequestMedium.entries.filter { it in allowed })
                                        availability = availability + latest
                                        val remaining = allowed.filter { latest[it]?.canRequest == true }.toSet()
                                        if (remaining.isNotEmpty()) {
                                            api.submit(candidate, remaining, language)
                                            submitted = remaining
                                        }
                                        availabilityRevision++
                                    } catch (failure: Exception) {
                                        failure.rethrowCancellation()
                                        // A failed response does not prove the server rejected the request.
                                        // Require a fresh availability check before another submission.
                                        availability = emptyMap()
                                        availabilityRevision++
                                        error = true
                                    } finally { busy = false }
                                }
                            }) { Text(stringResource(R.string.native_request_submit)) }
                            if (submitted.isNotEmpty()) Text(stringResource(R.string.native_request_success))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NativeRequestCover(url: String?, loader: (suspend (String) -> ByteArray?)?) {
    val bitmap by produceState<Bitmap?>(null, url, loader) {
        if (url != null && loader != null && url.startsWith("https://", ignoreCase = true)) {
            try {
                val bytes = loader(url)
                value = withContext(Dispatchers.Default) { bytes?.let { decodeCoverBitmap(it, 112, 168) } }
            } catch (failure: Exception) { failure.rethrowCancellation() }
        }
    }
    Box(Modifier.size(56.dp, 84.dp), contentAlignment = Alignment.Center) {
        bitmap?.let {
            Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}

@Composable
private fun NativeToolStatus(tool: NativeTool, state: JSONObject) {
    val status = when {
        tool == NativeTool.CHAPTERS && nativeToolIsRunning(tool, state) -> "running"
        tool == NativeTool.CHAPTERS -> "idle"
        else -> state.optString("status", "idle")
    }
    val label = when {
        tool == NativeTool.VERIFICATION && state.optBoolean("paused") -> R.string.native_status_paused
        status == "running" -> R.string.native_status_running
        status == "waiting_for_provider" -> R.string.native_status_waiting
        status == "completed" -> R.string.native_status_completed
        status == "failed" -> R.string.native_status_failed
        else -> R.string.native_status_idle
    }
    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    val total = state.optInt("total")
    if (tool == NativeTool.VERIFICATION && total > 0) {
        val processed = state.optInt("processed")
        LinearProgressIndicator(progress = (processed.toFloat() / total).coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.native_verify_progress, processed, total))
    } else if (nativeToolIsRunning(tool, state)) LinearProgressIndicator(Modifier.fillMaxWidth())
    when (tool) {
        NativeTool.VERIFICATION -> {
            Text(stringResource(R.string.native_verify_counts, state.optInt("processed"), state.optInt("matches"),
                state.optInt("mismatches"), state.optInt("inconclusive"), state.optInt("errors")))
            if (state.has("queued")) Text(stringResource(R.string.native_verify_queue, state.optInt("queued"),
                state.optInt("processing"), state.optInt("pending")))
            if (!state.isNull("lastRunAt")) Text(stringResource(R.string.native_tool_last_run, state.optString("lastRunAt")))
            if (!state.isNull("lastError")) Text(state.optString("lastError"), color = MaterialTheme.colorScheme.error)
        }
        NativeTool.CHAPTERS -> {
            val finished = state.optJSONObject("finished") ?: JSONObject()
            Text(stringResource(R.string.native_chapter_counts, state.optInt("queued"), finished.optInt("applied"),
                finished.optInt("review"), finished.optInt("not_found"), finished.optInt("failed"), finished.optInt("skipped")))
            state.optJSONObject("processing")?.let { current ->
                if (!current.isNull("title")) Text(current.optString("title"))
            }
        }
        NativeTool.INTEGRITY -> {
            state.optJSONObject("summary")?.let { summary ->
                Text(stringResource(R.string.native_integrity_counts, summary.optInt("duplicateFormatGroups"),
                    summary.optInt("orphanedMetadataFiles", summary.optInt("orphanedFiles")), summary.optInt("emptyBookFolders"), summary.optInt("sidecarEntries")))
            }
            if (!state.isNull("errorMessage")) Text(state.optString("errorMessage"), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun NativeToolsDialog(api: NativeServerApi, onClose: () -> Unit, capabilities: NativeServerCapabilities? = null, embedded: Boolean = false) {
    val tools = capabilities?.tools ?: NativeTool.entries.toList()
    var showMetadataHealth by remember(api) { mutableStateOf(false) }
    var showChapterAssist by remember(api) { mutableStateOf(false) }
    var showReview by remember(api) { mutableStateOf(false) }
    var showChapterReview by remember(api) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    var notifyCompletion by remember { mutableStateOf(false) }
    val unsupported = remember(api) { mutableStateMapOf<NativeTool, Boolean>() }
    val completionKeys = remember(api) { mutableStateMapOf<NativeTool, String>() }
    val states = remember(api) { mutableStateMapOf<NativeTool, JSONObject>() }
    val failures = remember(api) { mutableStateMapOf<NativeTool, Boolean>() }
    val lock = remember { Mutex() }
    var busy by remember { mutableStateOf<NativeTool?>(null) }
    var providerHealth by remember { mutableStateOf<JSONObject?>(null) }
    var schedule by remember { mutableStateOf<JSONObject?>(null) }
    var confirmControl by remember { mutableStateOf<String?>(null) }

    suspend fun refresh(tool: NativeTool) {
        try {
            val previous = states[tool]
            val next = api.status(tool)
            states[tool] = next
            failures[tool] = false
            val completion = nativeToolCompletion(tool, previous, next)
            if (notifyCompletion && completion != null && completionKeys[tool] != completion.key) {
                completionKeys[tool] = completion.key
                postNativeToolNotification(context, tool.labelRes(), completion.failed)
            }
        } catch (failure: Exception) {
            failure.rethrowCancellation()
            if (failure is HttpRequestException && (failure.code == 404 || failure.code == 405)) unsupported[tool] = true
            else failures[tool] = true
        }
    }
    val dashboardVisible = !showMetadataHealth && !showChapterAssist && !showReview && !showChapterReview
    LaunchedEffect(api, lifecycle, tools, capabilities, dashboardVisible, notifyCompletion) {
        if (!dashboardVisible && !notifyCompletion) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                lock.withLock { tools.filter { unsupported[it] != true && (it != NativeTool.VERIFICATION || capabilities?.verificationStatus != false) }.forEach { refresh(it) } }
                val lowResource = AppPreferencesStore(context).read().lowResourceMode
                val running = states.any { (tool, state) -> nativeToolIsRunning(tool, state) }
                delay(nativeToolPollInterval(running, lowResource))
            }
        }
    }
    val toolsListState = rememberLazyListState()
    if (showMetadataHealth) {
        NativeMetadataHealthDialog(api, onClose = { showMetadataHealth = false }, embedded = embedded, canAssist = capabilities?.chapterAssist == true)
        return
    }
    if (showChapterAssist) {
        NativeChapterAssistDialog(api, onClose = { showChapterAssist = false }, embedded = embedded)
        return
    }
    if (showChapterReview) {
        NativeChapterReviewDialog(api, onClose = { showChapterReview = false }, embedded = embedded)
        return
    }
    if (showReview) {
        NativeVerificationReviewDialog(api, onClose = { showReview = false }, canEdit = capabilities?.verificationEdit != false, embedded = embedded)
        return
    }
    NativeServerPageContainer(stringResource(R.string.native_tools_title), onClose, onClose, embedded) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = notifyCompletion, onCheckedChange = { notifyCompletion = it })
            Text(stringResource(R.string.native_tool_notify_visible), modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = toolsListState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (capabilities?.metadataHealth == true) item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.native_metadata_health), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showMetadataHealth = true }) { Text(stringResource(R.string.native_metadata_open)) }
                    }
                }
            }
            if (capabilities?.chapterAssist == true) item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.native_chapter_assist), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showChapterAssist = true }) { Text(stringResource(R.string.native_metadata_open)) }
                    }
                }
            }
            items(tools) { tool ->
                val state = states[tool]
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(tool.labelRes()), style = MaterialTheme.typography.titleMedium)
                        if (unsupported[tool] == true) {
                            Text(stringResource(R.string.native_tool_unsupported), style = MaterialTheme.typography.bodySmall)
                            return@Column
                        }
                        if (state != null) NativeToolStatus(tool, state)
                        if (failures[tool] == true) Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
                        val canReadStatus = tool != NativeTool.VERIFICATION || capabilities?.verificationStatus != false
                        val canStart = tool != NativeTool.VERIFICATION || capabilities?.verificationControls != false
                        if (canReadStatus && state == null && failures[tool] != true) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (canStart) Button(enabled = busy == null && state != null && failures[tool] != true &&
                            nativeToolCanStart(tool, state), onClick = {
                            busy = tool
                            scope.launch {
                                try {
                                    lock.withLock {
                                        api.start(tool)
                                        refresh(tool)
                                    }
                                } catch (failure: Exception) {
                                    failure.rethrowCancellation()
                                    failures[tool] = true
                                } finally { busy = null }
                            }
                        }) { Text(stringResource(R.string.native_tool_run)) }
                        if (canReadStatus) TextButton(enabled = busy == null, onClick = {
                            busy = tool
                            scope.launch {
                                try { lock.withLock { refresh(tool) } }
                                finally { busy = null }
                            }
                        }) { Text(stringResource(R.string.native_tool_refresh)) }
                        if (tool == NativeTool.VERIFICATION) {
                            if (capabilities?.verificationReview != false) TextButton(enabled = busy == null,
                                onClick = { showReview = true }) { Text(stringResource(R.string.native_review_title)) }
                            if (canStart && state?.has("paused") == true) {
                                val action = if (state.optBoolean("paused")) "resume" else "pause"
                                TextButton(enabled = busy == null, onClick = { confirmControl = action }) {
                                    Text(stringResource(if (action == "pause") R.string.native_tool_pause else R.string.native_tool_resume))
                                }
                                if (state.optInt("errors") > 0) TextButton(enabled = busy == null, onClick = { confirmControl = "retry" }) {
                                    Text(stringResource(R.string.native_tool_retry))
                                }
                                if (nativeToolIsRunning(tool, state) || state.optInt("queued") > 0) {
                                    TextButton(enabled = busy == null, onClick = { confirmControl = "cancel" }) {
                                        Text(stringResource(R.string.native_tool_cancel))
                                    }
                                }
                            }
                            if (canReadStatus) TextButton(enabled = busy == null, onClick = {
                                busy = tool
                                scope.launch {
                                    try {
                                        providerHealth = api.verificationProviders()
                                        schedule = api.verificationSchedule()
                                    } catch (failure: Exception) {
                                        failure.rethrowCancellation()
                                        failures[tool] = true
                                    } finally { busy = null }
                                }
                            }) { Text(stringResource(R.string.native_tool_diagnostics)) }
                            providerHealth?.let { health ->
                                listOf("ai" to R.string.native_tool_ai_provider, "transcription" to R.string.native_tool_transcription).forEach { (key, label) ->
                                    health.optJSONObject(key)?.let { provider ->
                                        val statusRes = when {
                                            !provider.optBoolean("configured", true) -> R.string.native_tool_not_configured
                                            provider.isNull("healthy") -> R.string.native_tool_unknown
                                            provider.optBoolean("healthy") -> R.string.native_tool_healthy
                                            else -> R.string.native_status_failed
                                        }
                                        Text(stringResource(R.string.native_request_availability, stringResource(label), stringResource(statusRes)))
                                    }
                                }
                            }
                            schedule?.let {
                                if (it.optBoolean("enabled")) Text(stringResource(R.string.native_tool_schedule,
                                    it.optString("startTime"), it.optString("endTime"), it.optInt("batchSize")))
                                else Text(stringResource(R.string.native_tool_schedule_disabled))
                            }
                        }
                        if (tool == NativeTool.CHAPTERS) {
                            TextButton(enabled = busy == null && state != null,
                                onClick = { showChapterReview = true }) { Text(stringResource(R.string.native_chapter_review)) }
                            if ((state?.optInt("queued") ?: 0) > 0) TextButton(enabled = busy == null,
                                onClick = { confirmControl = "chapter_cancel" }) { Text(stringResource(R.string.native_chapter_cancel_queued)) }
                            if (nativeFinishedChapterCount(state) > 0 && state?.let { !nativeToolIsRunning(tool, it) } == true)
                                TextButton(enabled = busy == null, onClick = { confirmControl = "chapter_clear" }) {
                                    Text(stringResource(R.string.native_chapter_clear_finished))
                                }
                        }
                    }
                }
            }
        }
        confirmControl?.let { action ->
            AlertDialog(onDismissRequest = { confirmControl = null },
                title = { Text(stringResource(R.string.native_tool_confirm)) },
                text = { Text(stringResource(when (action) {
                    "pause" -> R.string.native_tool_pause
                    "resume" -> R.string.native_tool_resume
                    "retry" -> R.string.native_tool_retry
                    "chapter_cancel" -> R.string.native_chapter_cancel_queued
                    "chapter_clear" -> R.string.native_chapter_clear_finished
                    else -> R.string.native_tool_cancel
                })) },
                confirmButton = { TextButton(onClick = {
                    confirmControl = null
                    val tool = if (action.startsWith("chapter_")) NativeTool.CHAPTERS else NativeTool.VERIFICATION
                    busy = tool
                    scope.launch {
                        try {
                            lock.withLock {
                                when (action) {
                                    "chapter_cancel" -> api.cancelQueuedChapters()
                                    "chapter_clear" -> api.clearFinishedChapters()
                                    else -> api.verificationControl(action)
                                }
                                refresh(tool)
                            }
                        } catch (failure: Exception) {
                            failure.rethrowCancellation()
                            failures[tool] = true
                        } finally { busy = null }
                    }
                }) { Text(stringResource(R.string.native_review_confirm)) } },
                dismissButton = { TextButton(onClick = { confirmControl = null }) { Text(stringResource(R.string.common_cancel)) } })
        }
    }
}

@Composable
private fun NativeVerificationReviewDialog(api: NativeServerApi, onClose: () -> Unit, canEdit: Boolean = true, embedded: Boolean = false) {
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(1) }
    var revision by remember { mutableIntStateOf(0) }
    var allFiles by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<org.json.JSONArray?>(null) }
    var verifyPending by remember { mutableStateOf<Int?>(null) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<Int, String>?>(null) }

    LaunchedEffect(api, page, revision, allFiles) {
        busy = true
        error = false
        data = null
        try {
            data = api.reviewPage(page, allFiles)
            if (page > 1 && data?.optJSONArray("items")?.length() == 0) page--
        } catch (failure: Exception) {
            failure.rethrowCancellation()
            error = true
        } finally { busy = false }
    }
    NativeServerPageContainer(stringResource(R.string.native_review_title), onClose, onClose, embedded) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = allFiles, enabled = !busy, onCheckedChange = { allFiles = it; page = 1 })
            Text(stringResource(R.string.native_review_all_files))
        }
        TextButton(enabled = !busy, onClick = { revision++ }) { Text(stringResource(R.string.native_tool_refresh)) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error) {
            Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
            TextButton(enabled = !busy, onClick = { revision++ }) { Text(stringResource(R.string.common_retry)) }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val entries = data?.optJSONArray("items")?.objects().orEmpty()
            if (entries.isEmpty() && !busy && !error) item { Text(stringResource(R.string.native_review_empty)) }
            items(entries) { entry ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (entry.isNull("title")) stringResource(R.string.native_review_unknown) else entry.optString("title"),
                            style = MaterialTheme.typography.titleMedium)
                        if (!entry.isNull("format")) Text(entry.optString("format"))
                        if (!entry.isNull("status")) Text(entry.optString("status").replace('_', ' '))
                        if (entry.optBoolean("stale")) Text(stringResource(R.string.native_review_stale), color = MaterialTheme.colorScheme.error)
                        if (!entry.isNull("verifiedAt")) Text(stringResource(R.string.native_tool_last_run, entry.optString("verifiedAt")))
                        if (!entry.isNull("detectedTitle")) Text(stringResource(R.string.native_review_detected, entry.optString("detectedTitle")))
                        if (!entry.isNull("detectedAuthor")) Text(entry.optString("detectedAuthor"))
                        if (!entry.isNull("explanation")) Text(entry.optString("explanation"))
                        if (!entry.isNull("confidence")) Text(stringResource(R.string.native_review_confidence,
                            (entry.optDouble("confidence").coerceIn(0.0, 1.0) * 100).toInt()))
                        entry.optJSONArray("evidence")?.objects()?.take(4)?.forEach { evidence ->
                            if (!evidence.isNull("label")) Text(evidence.optString("label"), style = MaterialTheme.typography.titleSmall)
                            if (!evidence.isNull("text")) Text(evidence.optString("text").take(800), style = MaterialTheme.typography.bodySmall)
                        }
                        val fileId = entry.optInt("fileId")
                        if (fileId > 0) {
                            if (canEdit) TextButton(enabled = !busy && !error, onClick = { verifyPending = fileId }) { Text(stringResource(R.string.native_review_verify_file)) }
                            TextButton(enabled = !busy, onClick = {
                                busy = true
                                scope.launch {
                                    try { history = api.verificationHistory(fileId) }
                                    catch (failure: Exception) { failure.rethrowCancellation(); error = true }
                                    finally { busy = false }
                                }
                            }) { Text(stringResource(R.string.native_review_history)) }
                            if (canEdit && nativeCanConfirmReview(entry)) TextButton(enabled = !busy && !error, onClick = { pending = fileId to "false_positive" }) {
                                Text(stringResource(R.string.native_review_false_positive))
                            }
                            if (canEdit && nativeCanConfirmReview(entry)) TextButton(enabled = !busy && !error, onClick = { pending = fileId to "confirmed_mismatch" }) {
                                Text(stringResource(R.string.native_review_confirm_mismatch))
                            }
                            if (canEdit && !entry.isNull("status")) TextButton(enabled = !busy && !error, onClick = { pending = fileId to "needs_recheck" }) {
                                Text(stringResource(R.string.native_review_recheck))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = page > 1 && !busy, onClick = { page-- }) { Text(stringResource(R.string.native_review_previous)) }
            Text(stringResource(R.string.native_review_page, page))
            TextButton(enabled = !busy && !error && page < (data?.optInt("totalPages") ?: 0), onClick = { page++ }) {
                Text(stringResource(R.string.native_review_next))
            }
        }
        verifyPending?.let { fileId ->
            AlertDialog(onDismissRequest = { verifyPending = null },
                title = { Text(stringResource(R.string.native_review_verify_file)) },
                confirmButton = { TextButton(onClick = {
                    verifyPending = null
                    busy = true
                    scope.launch {
                        try { api.verifyFile(fileId); revision++ }
                        catch (failure: Exception) { failure.rethrowCancellation(); error = true }
                        finally { busy = false }
                    }
                }) { Text(stringResource(R.string.native_review_confirm)) } },
                dismissButton = { TextButton(onClick = { verifyPending = null }) { Text(stringResource(R.string.common_cancel)) } })
        }
        history?.let { records ->
            AlertDialog(onDismissRequest = { history = null },
                title = { Text(stringResource(R.string.native_review_history)) },
                text = {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(records.objects()) { record ->
                            Text(record.optString("recordedAt"))
                            record.optJSONObject("snapshot")?.let { snapshot ->
                                Text(listOf(snapshot.optString("status"), snapshot.optString("explanation").take(400))
                                    .filter { it.isNotBlank() }.joinToString(" · "))
                            }
                            HorizontalDivider()
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { history = null }) { Text(stringResource(R.string.common_close)) } })
        }
        pending?.let { (fileId, status) ->
            AlertDialog(
                onDismissRequest = { pending = null },
                title = { Text(stringResource(R.string.native_review_confirm_title)) },
                text = { Text(stringResource(when (status) {
                    "false_positive" -> R.string.native_review_false_positive
                    "confirmed_mismatch" -> R.string.native_review_confirm_mismatch
                    else -> R.string.native_review_recheck
                })) },
                confirmButton = {
                    TextButton(onClick = {
                        pending = null
                        busy = true
                        error = false
                        scope.launch {
                            try { api.review(fileId, status); revision++ }
                            catch (failure: Exception) { failure.rethrowCancellation(); error = true }
                            finally { busy = false }
                        }
                    }) { Text(stringResource(R.string.native_review_confirm)) }
                },
                dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.common_cancel)) } }
            )
        }
    }
}


@Composable
private fun NativeChapterReviewDialog(api: NativeServerApi, onClose: () -> Unit, embedded: Boolean = false) {
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(1) }
    var revision by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(api, page, revision) {
        busy = true
        error = false
        data = null
        try {
            data = api.chapterReviewPage(page)
            if (page > 1 && data?.optJSONArray("items")?.length() == 0) page--
        }
        catch (failure: Exception) { failure.rethrowCancellation(); error = true }
        finally { busy = false }
    }
    NativeServerPageContainer(stringResource(R.string.native_chapter_review), onClose, onClose, embedded) {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error) {
            Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
            TextButton(enabled = !busy, onClick = { revision++ }) { Text(stringResource(R.string.common_retry)) }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val entries = data?.optJSONArray("items")?.objects().orEmpty()
            if (entries.isEmpty() && !busy && !error) item { Text(stringResource(R.string.native_review_empty)) }
            items(entries) { book ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(book.optString("title"), style = MaterialTheme.typography.titleMedium)
                        book.optJSONObject("review")?.let { review ->
                            Text(review.optString("reason").replace('_',' '))
                            review.optJSONObject("summary")?.let { summary ->
                                Text(stringResource(R.string.native_chapter_review_count, summary.optInt("chapterCount")))
                            }
                        }
                        TextButton(enabled = !busy && !error && book.optInt("bookId") > 0, onClick = { pending = book.optInt("bookId") }) {
                            Text(stringResource(R.string.native_chapter_dismiss))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(enabled = page > 1 && !busy, onClick = { page-- }) { Text(stringResource(R.string.native_review_previous)) }
            Text(stringResource(R.string.native_review_page, page))
            TextButton(enabled = !busy && !error && page * 20 < (data?.optInt("total") ?: 0), onClick = { page++ }) { Text(stringResource(R.string.native_review_next)) }
        }
        pending?.let { bookId ->
            AlertDialog(onDismissRequest = { pending = null },
                title = { Text(stringResource(R.string.native_chapter_dismiss)) },
                confirmButton = { TextButton(onClick = {
                    pending = null
                    busy = true
                    scope.launch {
                        try { api.dismissChapterReview(bookId); revision++ }
                        catch (failure: Exception) { failure.rethrowCancellation(); error = true }
                        finally { busy = false }
                    }
                }) { Text(stringResource(R.string.native_review_confirm)) } },
                dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.common_cancel)) } })
        }
    }
}


private fun nativeMetadataIssueRes(issue: String): Int = when (issue) {
    "missingTitle" -> R.string.native_metadata_missing_title
    "missingAuthor" -> R.string.native_metadata_missing_author
    "missingDescription" -> R.string.native_metadata_missing_description
    "missingSeriesPosition" -> R.string.native_metadata_missing_series_position
    "identityConflict" -> R.string.native_metadata_identity_conflict
    "staleVerification" -> R.string.native_metadata_stale
    else -> R.string.native_metadata_all
}

@Composable
private fun NativeMetadataHealthDialog(api: NativeServerApi, onClose: () -> Unit, embedded: Boolean = false, canAssist: Boolean = false) {
    val scope = rememberCoroutineScope()
    var issue by remember { mutableStateOf("all") }
    var page by remember { mutableIntStateOf(1) }
    var refresh by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var evidence by remember { mutableStateOf<org.json.JSONArray?>(null) }
    var suggestions by remember { mutableStateOf<JSONObject?>(null) }
    var suggestionFileId by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(true) }
    var detailBusy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    var assistBook by remember { mutableStateOf<NativeChapterBook?>(null) }

    LaunchedEffect(api, page, issue, refresh) {
        busy = true
        data = null
        selected = null
        evidence = null
        suggestions = null
        suggestionFileId = null
        error = false
        try {
            data = api.metadataHealth(page, issue)
            if (page > 1 && data?.optJSONArray("items")?.length() == 0) page--
        }
        catch (failure: Exception) { failure.rethrowCancellation(); error = true }
        finally { busy = false }
    }
    assistBook?.let { book ->
        NativeChapterAssistDialog(api, onClose = { assistBook = null }, embedded = embedded, initialBook = book)
        return
    }
    NativeServerPageContainer(stringResource(R.string.native_metadata_health), onClose, onClose, embedded) {
        Box {
            OutlinedButton(enabled = !busy && !detailBusy, onClick = { expanded = true }) {
                Text(stringResource(nativeMetadataIssueRes(issue)))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                nativeMetadataIssues.forEach { value ->
                    DropdownMenuItem(text = { Text(stringResource(nativeMetadataIssueRes(value))) }, onClick = {
                        issue = value
                        page = 1
                        expanded = false
                    })
                }
            }
        }
        if (busy || detailBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error) Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
        TextButton(enabled = !busy && !detailBusy, onClick = { refresh++ }) { Text(stringResource(R.string.native_tool_refresh)) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val rows = data?.optJSONArray("items")?.objects().orEmpty()
            if (rows.isEmpty() && !busy && !error) item { Text(stringResource(R.string.native_metadata_empty)) }
            items(rows) { row ->
                val bookId = row.optInt("bookId")
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (row.isNull("title")) stringResource(R.string.native_review_unknown) else row.optString("title"),
                            style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.native_metadata_book_id_value, bookId))
                        nativeMetadataIssues.filter { it != "all" && row.optBoolean(it) }.forEach {
                            Text(stringResource(nativeMetadataIssueRes(it)), style = MaterialTheme.typography.bodySmall)
                        }
                        if (bookId > 0) TextButton(enabled = !busy && !detailBusy, onClick = {
                            selected = bookId
                            evidence = null
                            suggestions = null
                            suggestionFileId = null
                            detailBusy = true
                            error = false
                            scope.launch {
                                try { evidence = api.metadataEvidence(bookId) }
                                catch (failure: Exception) { failure.rethrowCancellation(); error = true }
                                finally { detailBusy = false }
                            }
                        }) { Text(stringResource(R.string.native_metadata_evidence)) }
                        if (selected == bookId) {
                            if (evidence?.length() == 0) Text(stringResource(R.string.native_metadata_empty))
                            if (canAssist && evidence?.objects()?.any { entry ->
                                entry.optString("format").lowercase(java.util.Locale.ROOT) in setOf("m4b", "m4a", "mp3", "opus", "ogg", "flac")
                            } == true) TextButton(enabled = !detailBusy && !busy, onClick = {
                                val authors = row.optJSONArray("authors")
                                assistBook = NativeChapterBook(bookId, if (row.isNull("title")) "" else row.optString("title"),
                                    authors?.let { names -> (0 until names.length()).mapNotNull { index ->
                                        if (names.isNull(index)) null else names.optString(index)
                                    }.joinToString(", ") }.orEmpty(), "")
                            }) { Text(stringResource(R.string.native_chapter_assist)) }
                            evidence?.objects()?.forEach { entry ->
                                HorizontalDivider()
                                Text(listOf(entry.optString("format"), entry.optString("status").replace('_', ' ')).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.titleSmall)
                                if (entry.optBoolean("stale")) Text(stringResource(R.string.native_metadata_stale))
                                if (!entry.isNull("detectedTitle")) Text(stringResource(R.string.native_review_detected, entry.optString("detectedTitle")))
                                if (!entry.isNull("detectedAuthor")) Text(entry.optString("detectedAuthor"))
                                val fileId = entry.optInt("fileId")
                                if (fileId > 0 && nativeCanSuggest(entry)) TextButton(enabled = !detailBusy, onClick = {
                                    detailBusy = true
                                    suggestions = null
                                    suggestionFileId = fileId
                                    error = false
                                    scope.launch {
                                        try { suggestions = api.metadataSuggestions(bookId, fileId) }
                                        catch (failure: Exception) { failure.rethrowCancellation(); error = true }
                                        finally { detailBusy = false }
                                    }
                                }) { Text(stringResource(R.string.native_metadata_suggestions)) }
                                if (suggestionFileId == fileId) suggestions?.let { result ->
                                    Text(stringResource(R.string.native_metadata_review_only))
                                    listOf("localMatches" to R.string.native_metadata_matches, "providerCandidates" to R.string.native_metadata_providers,
                                        "seriesSuggestions" to R.string.native_metadata_series).forEach { (key, label) ->
                                        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
                                        val entries = result.optJSONArray(key)?.objects().orEmpty()
                                        if (entries.isEmpty()) Text(stringResource(R.string.native_metadata_empty))
                                        entries.forEach { candidate ->
                                            Text(listOf("title", "name", "provider", "position").mapNotNull { field ->
                                                if (candidate.isNull(field)) null else candidate.optString(field).takeIf { it.isNotBlank() }
                                            }.joinToString(" · "))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = page > 1 && !busy && !detailBusy, onClick = { page-- }) { Text(stringResource(R.string.native_review_previous)) }
            Text(stringResource(R.string.native_review_page, page))
            TextButton(enabled = !busy && !detailBusy && page * 20 < (data?.optInt("total") ?: 0), onClick = { page++ }) {
                Text(stringResource(R.string.native_review_next))
            }
        }
    }
}

@Composable
private fun NativeChapterAssistDialog(api: NativeServerApi, onClose: () -> Unit, embedded: Boolean = false, initialBook: NativeChapterBook? = null) {
    val scope = rememberCoroutineScope()
    var bookId by remember { mutableStateOf(initialBook?.id?.toString().orEmpty()) }
    var selectedBook by remember { mutableStateOf(initialBook) }
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<NativeChapterBook>?>(null) }
    var searchBusy by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var points by remember { mutableStateOf("0") }
    var discover by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<JSONObject?>(null) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    NativeServerPageContainer(stringResource(R.string.native_chapter_assist), onClose, onClose, embedded) {
        Text(stringResource(R.string.native_metadata_review_only))
        selectedBook?.let { book ->
            Text(book.title.ifBlank { stringResource(R.string.native_review_unknown) }, style = MaterialTheme.typography.titleMedium)
            if (book.authors.isNotBlank()) Text(book.authors)
        }
        OutlinedButton(enabled = !busy, onClick = { showPicker = true }) {
            Text(stringResource(R.string.native_chapter_pick_book))
        }
        if (showPicker) {
            AlertDialog(onDismissRequest = { showPicker = false },
                title = { Text(stringResource(R.string.native_chapter_pick_book)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(query, { query = it.take(500); searchResults = null; searchError = false },
                            enabled = !searchBusy, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.native_chapter_search_query)) })
                        Button(enabled = !searchBusy && query.isNotBlank(), onClick = {
                            searchBusy = true
                            searchError = false
                            searchResults = null
                            scope.launch {
                                try { searchResults = api.searchChapterBooks(query) }
                                catch (failure: Exception) { failure.rethrowCancellation(); searchError = true }
                                finally { searchBusy = false }
                            }
                        }) { Text(stringResource(R.string.native_chapter_search)) }
                        if (searchBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (searchError) Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
                        if (searchResults?.isEmpty() == true) Text(stringResource(R.string.native_chapter_no_books))
                        LazyColumn(Modifier.heightIn(max = 240.dp)) {
                            items(searchResults.orEmpty(), key = { it.id }) { book ->
                                Column(Modifier.fillMaxWidth().clickable {
                                    selectedBook = book
                                    bookId = book.id.toString()
                                    results = null
                                    error = false
                                    showPicker = false
                                }.padding(8.dp)) {
                                    Text(book.title.ifBlank { stringResource(R.string.native_review_unknown) })
                                    Text(listOf(book.authors, book.library).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }, confirmButton = { TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.common_close)) } })
        }
        OutlinedTextField(value = bookId, onValueChange = { bookId = it; selectedBook = null; results = null; error = false }, enabled = !busy,
            label = { Text(stringResource(R.string.native_metadata_book_id)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = points, onValueChange = { points = it; results = null }, enabled = !busy,
            label = { Text(stringResource(R.string.native_chapter_points)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = discover, enabled = !busy, onCheckedChange = { discover = it; results = null })
            Text(stringResource(R.string.native_chapter_discover))
        }
        val id = bookId.toIntOrNull()
        val offsets = nativeChapterPoints(points)
        Button(enabled = !busy && id != null && id > 0 && offsets != null, onClick = {
            if (id != null && offsets != null) {
                busy = true
                error = false
                results = null
                job = scope.launch {
                    try { results = api.chapterAssist(id, offsets, discover) }
                    catch (failure: Exception) { failure.rethrowCancellation(); error = true }
                    finally { busy = false }
                }
            }
        }) { Text(stringResource(R.string.native_chapter_preview)) }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            TextButton(onClick = { job?.cancel() }) { Text(stringResource(R.string.common_cancel)) }
        }
        if (error) Text(stringResource(R.string.native_server_error), color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val candidates = results?.optJSONArray("candidates")?.objects().orEmpty()
            if (results != null && candidates.isEmpty()) item { Text(stringResource(R.string.native_metadata_empty)) }
            items(candidates) { candidate ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(if (candidate.isNull("title")) stringResource(R.string.native_chapter_no_heading) else candidate.optString("title"))
                        Text(stringResource(R.string.native_chapter_sample, candidate.optLong("sampleStartMs") / 1000.0,
                            candidate.optLong("sampleEndMs") / 1000.0))
                        if (!candidate.isNull("evidence")) Text(candidate.optString("evidence"))
                    }
                }
            }
        }
    }
}

package com.treypage.tomeward

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

internal const val NATIVE_SERIES_BATCH_LIMIT = 25

internal fun matchingNativeSeries(seed: NativeRequestCandidate, groups: List<NativeRequestGroup>): List<NativeRequestGroup> {
    fun normalized(value: String?): String? = value?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
    val series = normalized(seed.seriesName) ?: return emptyList()
    val author = normalized(seed.authors.firstOrNull()) ?: return emptyList()
    return groups.mapNotNull { group ->
        val editions = group.editions.filter {
            normalized(it.seriesName) == series && normalized(it.authors.firstOrNull()) == author
        }
        editions.takeIf { it.isNotEmpty() }?.let { group.copy(editions = it) }
    }.sortedWith(compareBy<NativeRequestGroup> { it.candidate.seriesIndex ?: Int.MAX_VALUE }.thenBy { it.candidate.title })
}

internal enum class NativeSeriesOutcome { SENT, SKIPPED, FAILED }

internal suspend fun submitNativeSeriesBatch(
    api: NativeServerApi,
    groups: List<NativeRequestGroup>,
    media: Set<NativeRequestMedium>,
    language: String?,
    onResult: (String, NativeSeriesOutcome) -> Unit
) {
    require(groups.size <= NATIVE_SERIES_BATCH_LIMIT && media.isNotEmpty())
    for (group in groups.distinctBy { it.key }) {
        val outcome = try {
            val availability = api.availability(group.candidate, NativeRequestMedium.entries.filter { it in media })
            val missing = media.filter { availability[it]?.canRequest == true }.toSet()
            if (missing.isEmpty()) NativeSeriesOutcome.SKIPPED
            else {
                api.submit(group.candidate, missing, language)
                NativeSeriesOutcome.SENT
            }
        } catch (failure: CancellationException) { throw failure }
        catch (_: Exception) { NativeSeriesOutcome.FAILED }
        onResult(group.key, outcome)
    }
}

@Composable
internal fun NativeSeriesRequestsDialog(
    api: NativeServerApi,
    groups: List<NativeRequestGroup>,
    media: Set<NativeRequestMedium>,
    language: String,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    val outcomes = remember { mutableStateMapOf<String, NativeSeriesOutcome>() }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    NativeServerDialog(stringResource(R.string.native_series_request_title),
        onClose = { if (!busy) onClose() }) {
        Text(stringResource(R.string.native_series_request_hint), style = MaterialTheme.typography.bodySmall)
        val formats = media.map { stringResource(it.labelRes()) }.joinToString()
        Text(stringResource(R.string.native_series_request_formats, formats))
        if (!completed && !busy) {
            Row {
                TextButton(onClick = { selected = groups.take(NATIVE_SERIES_BATCH_LIMIT).map { it.key }.toSet() }) {
                    Text(stringResource(R.string.native_series_request_select_all))
                }
                TextButton(onClick = { selected = emptySet() }) { Text(stringResource(R.string.native_series_request_clear)) }
            }
            Text(stringResource(R.string.native_series_request_limit), style = MaterialTheme.typography.bodySmall)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (outcomes.isNotEmpty()) Text(stringResource(R.string.native_series_request_count,
            outcomes.values.count { it == NativeSeriesOutcome.SENT },
            outcomes.values.count { it == NativeSeriesOutcome.SKIPPED },
            outcomes.values.count { it == NativeSeriesOutcome.FAILED }))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups, key = { it.key }) { group ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = group.key in selected,
                            enabled = !busy && !completed && (group.key in selected || selected.size < NATIVE_SERIES_BATCH_LIMIT),
                            onCheckedChange = { checked -> selected = if (checked) selected + group.key else selected - group.key })
                        Column(Modifier.weight(1f)) {
                            Text(group.candidate.title, style = MaterialTheme.typography.titleMedium)
                            group.candidate.seriesIndex?.let { Text(it.toString(), style = MaterialTheme.typography.bodySmall) }
                            outcomes[group.key]?.let { result ->
                                Text(stringResource(when (result) {
                                    NativeSeriesOutcome.SENT -> R.string.native_series_request_result_sent
                                    NativeSeriesOutcome.SKIPPED -> R.string.native_series_request_result_skipped
                                    NativeSeriesOutcome.FAILED -> R.string.native_series_request_result_failed
                                }), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        Button(enabled = !busy && !completed && selected.isNotEmpty(), onClick = { confirm = true }) {
            Text(stringResource(R.string.native_series_request_submit, selected.size))
        }
        if (confirm) AlertDialog(onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.native_series_request_title)) },
            text = { Text(stringResource(R.string.native_series_request_confirm, selected.size)) },
            confirmButton = { TextButton(onClick = {
                confirm = false
                busy = true
                val chosen = groups.filter { it.key in selected }
                scope.launch {
                    try {
                        submitNativeSeriesBatch(api, chosen, media, language) { key, outcome -> outcomes[key] = outcome }
                        completed = true
                    } finally { busy = false }
                }
            }) { Text(stringResource(R.string.native_review_confirm)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.common_cancel)) } })
    }
}

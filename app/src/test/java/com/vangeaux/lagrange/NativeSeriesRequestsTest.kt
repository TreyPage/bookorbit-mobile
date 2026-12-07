package com.vangeaux.lagrange

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class NativeSeriesRequestsTest {
    private fun candidate(title: String, author: String = "Author", series: String = "Series") =
        NativeRequestCandidate(title, listOf(author), seriesName = series)
    @Test fun onlySameSeriesAndAuthorAreIncluded() {
        val a = candidate("A")
        val b = candidate("B").copy(seriesIndex = 2)
        val groups = groupNativeRequests(listOf(a, b, candidate("C", "Other"), candidate("D", series = "Other")))
        assertEquals(setOf("A", "B"), matchingNativeSeries(a, groups).map { it.candidate.title }.toSet())
        assertTrue(matchingNativeSeries(a.copy(seriesName = null), groups).isEmpty())
    }
    @Test fun batchSkipsOwnedAndReportsFailuresIndividually() = runTest {
        val groups = groupNativeRequests(listOf(candidate("A"), candidate("B"), candidate("C")))
        val api = NativeServerApi { path, _, body ->
            when {
                path.endsWith("/availability") && body!!.contains("\"title\":\"A\"") ->
                    """[{"ownedBookId":1,"alreadySubscribed":false}]"""
                path.endsWith("/availability") -> """[{"ownedBookId":null,"alreadySubscribed":false}]"""
                body!!.contains("\"title\":\"B\"") -> "{}"
                else -> error("network failed")
            }
        }
        val outcomes = linkedMapOf<String, NativeSeriesOutcome>()
        submitNativeSeriesBatch(api, groups, setOf(NativeRequestMedium.EBOOK), null) { key, outcome -> outcomes[key] = outcome }
        assertEquals(listOf(NativeSeriesOutcome.SKIPPED, NativeSeriesOutcome.SENT, NativeSeriesOutcome.FAILED), outcomes.values.toList())
    }
}

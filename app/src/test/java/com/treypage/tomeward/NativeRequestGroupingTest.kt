package com.treypage.tomeward

import org.junit.Assert.*
import org.junit.Test

class NativeRequestGroupingTest {
    @Test fun combinesMatchingWorksButKeepsAdaptationsAndPartsSeparate() {
        val a = NativeRequestCandidate("Dark Age", listOf("Pierce Brown"), "goodreads", "1")
        val b = a.copy(title = "DARK AGE", provider = "hardcover", providerId = "2", isbn13 = "9780000000000")
        val dramatized = a.copy(title = "Dark Age (3 of 3) [Dramatized Adaptation]", providerId = "3")
        val groups = groupNativeRequests(listOf(a,b,dramatized))
        assertEquals(2, groups.size)
        assertEquals(2, groups.first().editions.size)
        assertEquals(b, groups.first().candidate)
        assertEquals(dramatized, groups.last().candidate)
    }
    @Test fun doesNotMergeDifferentAuthors() {
        val a = NativeRequestCandidate("Same Title", listOf("One"), "a","1")
        assertEquals(2, groupNativeRequests(listOf(a,a.copy(authors=listOf("Two"), providerId="2"))).size)
    }
}

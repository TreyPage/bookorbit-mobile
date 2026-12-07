package com.treypage.tomeward.core

import com.treypage.tomeward.BookFileOption
import com.treypage.tomeward.BookSummary
import com.treypage.tomeward.ComicReaderSourcePreference
import com.treypage.tomeward.EpubImageLibrarySourceResult
import com.treypage.tomeward.ReaderState
import com.treypage.tomeward.UserFacingException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicReaderSourcePreferenceContractTest {
    @Test
    fun `default reader module does not substitute automatic source for remote-only request`() = runBlocking {
        val module = DefaultReaderModule()

        val error = runCatching {
            module.buildComicReaderState(
                book = comicBook(),
                localOnly = false,
                sourcePreference = ComicReaderSourcePreference.REMOTE_ONLY
            )
        }.exceptionOrNull()

        assertTrue(error is UserFacingException)
        assertEquals(0, module.buildReaderStateCalls)
    }

    @Test
    fun `default reader module does not substitute automatic source for local-only request`() = runBlocking {
        val module = DefaultReaderModule()

        val error = runCatching {
            module.buildComicReaderState(
                book = comicBook(),
                localOnly = false,
                sourcePreference = ComicReaderSourcePreference.LOCAL_ONLY
            )
        }.exceptionOrNull()

        assertTrue(error is UserFacingException)
        assertEquals(0, module.buildReaderStateCalls)
    }

    private fun comicBook() = BookSummary(
        libraryId = "library",
        id = "comic",
        fileId = null,
        title = "Comic",
        format = "cbz",
        mediaKind = com.treypage.tomeward.MediaKind.COMIC
    )

    private class DefaultReaderModule : ReaderModule {
        var buildReaderStateCalls = 0

        override suspend fun loadReaderProgress(
            book: BookSummary,
            availableFiles: List<BookFileOption>
        ): BookSummary = book

        override suspend fun buildReaderState(book: BookSummary, localOnly: Boolean): ReaderState {
            buildReaderStateCalls++
            return ReaderState(book = book)
        }

        override suspend fun prepareEpubImageLibrarySource(
            book: BookSummary,
            allowRemoteCache: Boolean
        ): EpubImageLibrarySourceResult = error("Unused by this test")

        override suspend fun restoreActiveReaderState(
            session: ActiveReaderSession,
            localOnly: Boolean
        ): ReaderState? = null
    }
}

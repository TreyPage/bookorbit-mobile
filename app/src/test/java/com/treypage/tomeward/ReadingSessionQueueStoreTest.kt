package com.treypage.tomeward

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingSessionQueueStoreTest {
    @Test
    fun `stores distinct sessions for the same file`() = runBlocking {
        val store = ReadingSessionQueueStore(Files.createTempDirectory("reading-session-queue").toFile())

        store.enqueue(payload("session-1", updatedAtMillis = 10L))
        store.enqueue(payload("session-2", updatedAtMillis = 20L))

        assertEquals(listOf("session-1", "session-2"), store.readAll().map { it.sessionId })
    }

    @Test
    fun `acknowledging an older snapshot preserves a newer session`() = runBlocking {
        val filesDir = Files.createTempDirectory("reading-session-ack").toFile()
        val syncingStore = ReadingSessionQueueStore(filesDir)
        val readerStore = ReadingSessionQueueStore(filesDir)

        syncingStore.enqueue(payload("in-flight", updatedAtMillis = 10L))
        readerStore.enqueue(payload("newer", updatedAtMillis = 20L))
        syncingStore.acknowledge(setOf("in-flight"))

        assertEquals(listOf("newer"), readerStore.readAll().map { it.sessionId })
    }

    @Test
    fun `counts and clears only the requested server`() = runBlocking {
        val store = ReadingSessionQueueStore(Files.createTempDirectory("reading-session-server").toFile())
        store.enqueue(payload("one", updatedAtMillis = 10L))
        store.enqueue(payload("two", serverUrl = "https://other.example", updatedAtMillis = 20L))

        assertEquals(1, store.countFor("https://example.test"))
        assertEquals(1, store.countFor("https://other.example"))

        store.clearServer("https://example.test")

        assertEquals(listOf("two"), store.readAll().map { it.sessionId })
    }

    @Test
    fun `malformed session snapshot is preserved by enqueue and acknowledge`() = runBlocking {
        val root = Files.createTempDirectory("session-corruption").toFile()
        try {
            val snapshot = java.io.File(root, "pending_reading_sessions.json")
            val original = "[{"
            snapshot.writeText(original)
            val store = ReadingSessionQueueStore(root)
            org.junit.Assert.assertTrue(runCatching { store.enqueue(payload("new", updatedAtMillis = 10L)) }.isFailure)
            assertEquals(original, snapshot.readText())
            org.junit.Assert.assertTrue(runCatching { store.acknowledge(setOf("old")) }.isFailure)
            assertEquals(original, snapshot.readText())
        } finally { root.deleteRecursively() }
    }

    @Test
    fun `session queue survives store recreation and scoped clearing`() = runBlocking {
        val root = Files.createTempDirectory("session-reopen").toFile()
        try {
            ReadingSessionQueueStore(root).enqueue(payload("first", updatedAtMillis = 10L))
            ReadingSessionQueueStore(root).enqueue(payload("other", serverUrl = "https://other.example", updatedAtMillis = 20L))
            ReadingSessionQueueStore(root).clearServer("https://example.test")
            assertEquals(listOf("other"), ReadingSessionQueueStore(root).readAll().map { it.sessionId })
        } finally { root.deleteRecursively() }
    }

    private fun payload(
        sessionId: String,
        serverUrl: String = "https://example.test",
        updatedAtMillis: Long
    ) = ReadingSessionPayload(
        sessionId = sessionId,
        serverUrl = serverUrl,
        fileId = "file-1",
        startedAtMillis = updatedAtMillis,
        endedAtMillis = updatedAtMillis + 10_000L,
        durationSeconds = 10L,
        progressDelta = 1.0,
        endProgress = 11.0,
        updatedAtMillis = updatedAtMillis
    )
}

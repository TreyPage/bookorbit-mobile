package com.treypage.tomeward

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineQueueCorruptionTest {
    @Test
    fun `malformed annotation queue cannot be overwritten by normal mutations`() = runBlocking {
        val root = Files.createTempDirectory("annotation-corruption").toFile()
        try {
            val snapshot = File(root, "pending_annotation_mutations.json")
            val original = "[{"
            snapshot.writeText(original)
            val store = AnnotationMutationQueueStore(root)
            val mutation = AnnotationMutationPayload("local:new", op = AnnotationMutationOp.CREATE)
            assertTrue(runCatching { store.enqueue(mutation) }.isFailure)
            assertEquals(original, snapshot.readText())
            assertTrue(runCatching { store.acknowledge(setOf("old")) }.isFailure)
            assertEquals(original, snapshot.readText())
        } finally { root.deleteRecursively() }
    }

    @Test
    fun `malformed annotation mapping cannot be overwritten by a new mapping`() = runBlocking {
        val root = Files.createTempDirectory("mapping-corruption").toFile()
        try {
            val snapshot = File(root, "annotation_local_id_mappings.json")
            val original = "{"
            snapshot.writeText(original)
            val store = AnnotationLocalIdMappingStore(root)
            assertTrue(runCatching { store.remember("local:new", "42") }.isFailure)
            assertEquals(original, snapshot.readText())
        } finally { root.deleteRecursively() }
    }
}

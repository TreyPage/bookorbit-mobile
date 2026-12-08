package com.treypage.tomeward

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DurableTextFileTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun replacesSnapshotWithoutLeavingTemporaryFiles() {
        val target = folder.newFile("queue.json")
        target.writeText("old")
        target.writeDurableText("new")
        assertEquals("new", target.readText())
        assertEquals(listOf("queue.json"), folder.root.list()!!.toList())
    }

    @Test fun createsMissingParentAndPreservesUnicode() {
        val target = folder.root.resolve("nested/queue.json")
        target.writeDurableText("読書")
        assertEquals("読書", target.readText())
    }
}

package com.treypage.tomeward

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Same-directory atomic replacement. Never truncate the last committed snapshot. */
internal fun File.writeDurableText(content: String) {
    val parent = absoluteFile.parentFile ?: error("Missing parent directory")
    check(parent.isDirectory || parent.mkdirs()) { "Cannot create storage directory" }
    val staged = File.createTempFile(".${name}.", ".tmp", parent)
    try {
        FileOutputStream(staged).use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        // Fail closed on filesystems without atomic replacement.
        Files.move(staged.toPath(), absoluteFile.toPath(),
            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally {
        staged.delete()
    }
}

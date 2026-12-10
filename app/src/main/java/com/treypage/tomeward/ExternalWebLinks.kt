package com.treypage.tomeward

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

internal fun openExternalWebLink(context: Context, url: String) {
    val uri = Uri.parse(url)
    if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) {
        Toast.makeText(context, R.string.settings_external_link_failed, Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        val copied = runCatching {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
                ?: error("Clipboard unavailable")
            clipboard.setPrimaryClip(ClipData.newPlainText(url, url))
        }.isSuccess
        Toast.makeText(context, if (copied) R.string.settings_external_link_unavailable else R.string.settings_external_link_failed,
            Toast.LENGTH_LONG).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, R.string.settings_external_link_failed, Toast.LENGTH_SHORT).show()
    }
}

package com.treypage.tomeward

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.json.JSONObject

internal data class NativeToolCompletion(val key: String, val failed: Boolean)

internal fun nativeFinishedChapterCount(state: JSONObject?): Int =
    state?.optJSONObject("finished")?.let { finished ->
        listOf("applied", "review", "not_found", "failed", "skipped").sumOf { finished.optInt(it) }
    } ?: 0

internal fun nativeCanConfirmReview(entry: JSONObject): Boolean =
    !entry.optBoolean("stale") && entry.optString("status") in setOf("mismatch", "inconclusive")

internal fun nativeToolCanStart(tool: NativeTool, state: JSONObject): Boolean =
    !state.optBoolean("paused") &&
        (!nativeToolIsRunning(tool, state) ||
            (tool == NativeTool.VERIFICATION && state.optString("status") == "waiting_for_provider"))

/** Report only observed transitions, not initial idle states or paused/blocked jobs. */
internal fun nativeToolCompletion(tool: NativeTool, previous: JSONObject?, current: JSONObject): NativeToolCompletion? {
    if (previous == null) return null
    return when (tool) {
        NativeTool.VERIFICATION -> {
            if (previous.optString("status") != "running" || current.optString("status") != "idle" ||
                current.optBoolean("paused") || current.optInt("processing") > 0 ||
                current.optInt("processed") <= previous.optInt("processed")) null
            else NativeToolCompletion("verification:${current.optString("lastRunAt")}:${current.optInt("processed")}",
                current.optInt("errors") > previous.optInt("errors"))
        }
        NativeTool.CHAPTERS -> {
            if (!nativeToolIsRunning(tool, previous) || nativeToolIsRunning(tool, current) ||
                nativeFinishedChapterCount(current) <= nativeFinishedChapterCount(previous)) null
            else NativeToolCompletion("chapters:${current.optJSONObject("finished")}",
                (current.optJSONObject("finished")?.optInt("failed") ?: 0) >
                    (previous.optJSONObject("finished")?.optInt("failed") ?: 0))
        }
        NativeTool.INTEGRITY -> {
            if (previous.optString("status") != "running" || current.optString("status") !in setOf("completed", "failed") ||
                current.isNull("completedAt")) null
            else NativeToolCompletion("integrity:${current.optString("completedAt")}", current.optString("status") == "failed")
        }
    }
}

internal fun postNativeToolNotification(context: Context, toolLabel: Int, failed: Boolean) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    val channelId = "tomeward-native-tools"
    try {
        manager.createNotificationChannel(NotificationChannel(channelId,
            context.getString(R.string.native_tool_notification_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent(context, MainActivity::class.java)
        val id = 71000 + toolLabel
        val pending = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(id, NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle(context.getString(toolLabel))
            .setContentText(context.getString(if (failed) R.string.native_tool_notification_failed else R.string.native_tool_notification_done))
            .setAutoCancel(true).setContentIntent(pending).build())
    } catch (_: SecurityException) {
        // A denied notification permission must not interrupt status polling.
    }
}

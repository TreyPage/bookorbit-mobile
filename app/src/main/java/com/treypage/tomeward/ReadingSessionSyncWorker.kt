package com.treypage.tomeward

import com.treypage.tomeward.provider.*

import android.content.Context
import kotlinx.coroutines.CancellationException
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

internal class ReadingSessionSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        return runCatching {
            when (resolveActiveProviderReadingSessionModule(applicationContext).syncPendingReadingSessions()) {
                SyncAttemptResult.Success,
                SyncAttemptResult.AuthenticationBlocked,
                SyncAttemptResult.Unsupported -> Result.success()
                SyncAttemptResult.TransientFailure -> Result.retry()
            }
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            Result.retry()
        }
    }
}

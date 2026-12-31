package com.zerrio.app.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zerrio.app.MainActivity
import com.zerrio.app.R
import com.zerrio.app.ZerrioApp
import com.zerrio.app.data.epub.EpubParser
import java.util.concurrent.TimeUnit

class LibraryUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as ZerrioApp
        val novelDao = app.database.novelDao()
        val libraryNovels = novelDao.getAllLibraryNovels()
            .filter { it.sourceId != EpubParser.LOCAL_SOURCE_ID }

        var totalNewChapters = 0
        val updatedTitles = mutableListOf<String>()

        for (novel in libraryNovels) {
            val res = app.repository.refreshNovelAndChapters(novel.id)
            val newCount = res.getOrDefault(0)
            if (newCount > 0) {
                totalNewChapters += newCount
                updatedTitles.add(novel.title)
            }
        }

        if (totalNewChapters > 0) {
            showUpdateNotification(applicationContext, totalNewChapters, updatedTitles)
        }
        return Result.success()
    }

    private fun showUpdateNotification(context: Context, totalNew: Int, titles: List<String>) {
        val channelId = CHANNEL_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Library Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when new light novel chapters are found"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summary = if (titles.size == 1) {
            "${titles.first()} ($totalNew new)"
        } else {
            "$totalNew new chapters across ${titles.size} novels"
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Zerrio Library Updated")
            .setContentText(summary)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val WORK_NAME = "zerrio_library_update"
        private const val CHANNEL_ID = "zerrio_updates"
        private const val NOTIFICATION_ID = 1001

        fun schedule(context: Context, intervalHours: Int, wifiOnly: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (intervalHours <= 0) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<LibraryUpdateWorker>(
                intervalHours.toLong(),
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun runNow(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<LibraryUpdateWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueue(req)
        }
    }
}

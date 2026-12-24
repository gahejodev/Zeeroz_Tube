package com.zeeroz.tube

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.os.Build
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Scheduler
import java.io.File
import java.util.concurrent.Executors

@UnstableApi
class ZeerozDownloadService : DownloadService(
    NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    CHANNEL_ID,
    R.string.download_channel_name,
    R.string.download_channel_description
) {
    override fun onCreate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.download_channel_description) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        super.onCreate()
    }

    override fun getDownloadManager(): DownloadManager = ZeerozMediaDownloads.get(this)

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        val active = downloads.count { it.state == Download.STATE_DOWNLOADING }
        val queued = downloads.count { it.state == Download.STATE_QUEUED }
        val message = when {
            active > 0 -> "$active stream download(s) in progress"
            queued > 0 -> "$queued stream download(s) queued"
            else -> "Preparing media download"
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(message)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(message)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build()
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 7106
        private const val CHANNEL_ID = "zeeroz_media_downloads"
    }
}

@UnstableApi
private object ZeerozMediaDownloads {
    @Volatile private var manager: DownloadManager? = null

    @Synchronized
    fun get(context: Context): DownloadManager {
        manager?.let { return it }
        val appContext = context.applicationContext
        val databaseProvider = androidx.media3.database.StandaloneDatabaseProvider(appContext)
        val cacheDirectory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "zeeroz-stream-downloads")
        cacheDirectory.mkdirs()
        val cache = androidx.media3.datasource.cache.SimpleCache(
            cacheDirectory,
            androidx.media3.datasource.cache.NoOpCacheEvictor(),
            databaseProvider
        )
        val dataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Zeeroz Tube/1.0.6")
            .setAllowCrossProtocolRedirects(true)
        return DownloadManager(
            appContext,
            databaseProvider,
            cache,
            dataSourceFactory,
            Executors.newFixedThreadPool(3)
        ).apply {
            maxParallelDownloads = 2
            manager = this
        }
    }
}

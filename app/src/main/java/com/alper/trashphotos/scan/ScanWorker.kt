package com.alper.trashphotos.scan

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.BatteryManager
import android.os.PowerManager
import android.util.Size
import androidx.core.app.NotificationCompat
import androidx.exifinterface.media.ExifInterface
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.alper.trashphotos.MainActivity
import com.alper.trashphotos.R
import com.alper.trashphotos.TrashApp
import com.alper.trashphotos.gallery.GallerySync
import kotlinx.coroutines.delay

/**
 * Taramayı yapan foreground worker.
 * Kurallar: süre limiti, ısı koruması, pil koruması. Her foto sonucu anında DB'ye yazılır,
 * böylece durdurulunca kaldığı yerden devam eder.
 */
class ScanWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    private val dao = (ctx.applicationContext as TrashApp).db.photoDao()
    private val power = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val battery = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private var startedAt = 0L
    private var done = 0
    private var total = 0

    override suspend fun doWork(): Result {
        startedAt = System.currentTimeMillis()
        val limitMs = ScanSettings.timeLimitMinutes(applicationContext) * 60_000L
        setForeground(foregroundInfo("Hazırlanıyor…"))

        // Önce yeni fotoları DB'ye al
        runCatching { GallerySync.sync(applicationContext, dao) }

        total = dao.countAtStage(0)
        done = 0

        while (true) {
            val batch = dao.nextAtStage(0, BATCH)
            if (batch.isEmpty()) return finish(StopReason.FINISHED)

            for (item in batch) {
                if (isStopped) return finish(StopReason.CANCELLED)
                if (System.currentTimeMillis() - startedAt > limitMs) return finish(StopReason.TIME_LIMIT)
                lowBatteryReason()?.let { return finish(it) }
                if (!waitForCoolDown(startedAt + limitMs)) return finish(StopReason.HOT)

                scanQuick(item.mediaId)
                done++
                if (done % 25 == 0) setForeground(foregroundInfo("Hızlı tarama: $done / $total"))
            }
        }
    }

    private suspend fun scanQuick(mediaId: Long) {
        val uri = GallerySync.uriOf(mediaId)
        val cr = applicationContext.contentResolver
        try {
            val raw = cr.loadThumbnail(uri, Size(THUMB, THUMB), null)
            val bmp = if (raw.config == Bitmap.Config.HARDWARE) {
                raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
            } else raw
            val m = ImageMetrics.analyze(bmp)
            bmp.recycle()
            val exif = runCatching {
                cr.openInputStream(uri)?.use { s ->
                    val e = ExifInterface(s)
                    !e.getAttribute(ExifInterface.TAG_MAKE).isNullOrBlank() ||
                        !e.getAttribute(ExifInterface.TAG_MODEL).isNullOrBlank()
                }
            }.getOrNull()
            dao.updateQuick(mediaId, m.dHash, m.blurVar, m.brightness, m.colorStd, exif)
        } catch (e: Exception) {
            // Bozuk/okunamayan dosya: tekrar denemeyelim
            dao.updateQuick(mediaId, null, null, null, null, null)
        }
    }

    private fun lowBatteryReason(): StopReason? {
        val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return if (level in 0 until MIN_BATTERY && !battery.isCharging) StopReason.LOW_BATTERY else null
    }

    /** Isınma varsa soğuyana kadar bekler. Çok sıcaksa veya süre biterse false. */
    private suspend fun waitForCoolDown(deadline: Long): Boolean {
        while (true) {
            val t = power.currentThermalStatus
            if (t >= PowerManager.THERMAL_STATUS_SEVERE) return false
            if (t < PowerManager.THERMAL_STATUS_MODERATE) return true
            if (isStopped || System.currentTimeMillis() > deadline) return false
            setForeground(foregroundInfo("Telefon ısındı, soğuması bekleniyor…"))
            delay(20_000)
        }
    }

    private fun finish(reason: StopReason): Result {
        ScanSettings.setLastStop(applicationContext, reason, done)
        return Result.success(workDataOf("reason" to reason.name, "done" to done))
    }

    private fun foregroundInfo(text: String): ForegroundInfo {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Tarama", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val open = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val n = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("TrashPhotos taranıyor")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setProgress(total.coerceAtLeast(1), done, total == 0)
            .addAction(0, "Durdur", stop)
            .build()
        return ForegroundInfo(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        const val WORK_NAME = "scan"
        private const val CHANNEL = "scan"
        private const val NOTIF_ID = 42
        private const val BATCH = 100
        private const val THUMB = 320
        private const val MIN_BATTERY = 20

        fun start(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<ScanWorker>().build(),
            )
        }

        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}


package com.alper.trashphotos.scan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * İki aşamalı foreground tarama worker'ı:
 * 1) Aşama 1 (scanStage 0 -> 1): thumbnail üzerinde dHash, blur, parlaklık, EXIF (~15 ms/foto)
 * 2) Aşama 2 (scanStage 1 -> 2): 720px üzerinde ML Kit OCR, Yüz, Yemek, QR (~150-300 ms/foto)
 *
 * Kurallar: süre limiti, ısı koruması, %20 pil koruması. Her sonuç anında DB'ye yazılır.
 */
class ScanWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    private val app = ctx.applicationContext as TrashApp
    private val dao = app.db.photoDao()
    private val power = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val battery = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private val notifications = ctx.getSystemService(NotificationManager::class.java)

    private var startedAt = 0L
    private var lastNotifiedAt = 0L
    private var done = 0
    private var total = 0

    override suspend fun doWork(): Result {
        startedAt = System.currentTimeMillis()
        val limitMs = ScanSettings.timeLimitMinutes(applicationContext) * 60_000L
        setForeground(foregroundInfo("Hazırlanıyor…"))
        return try {
            scan(limitMs)
        } finally {
            // İptal anında yazılmış son bildirim ekranda takılı kalmasın.
            notifications.cancel(NOTIF_ID)
        }
    }

    private suspend fun scan(limitMs: Long): Result {
        runCatching { GallerySync.sync(applicationContext, dao, app.stats) }

        // ---------- Aşama 1: Hızlı tarama ----------
        val quickTotal = dao.countAtStage(0)
        if (quickTotal > 0) {
            total = quickTotal
            done = 0
            updateNotification("Hızlı tarama: 0 / $quickTotal", force = true)
            loop@ while (true) {
                val batch = dao.nextAtStage(0, BATCH)
                if (batch.isEmpty()) break@loop
                for (item in batch) {
                    checkLimits(limitMs)?.let { return finish(it) }
                    scanQuick(item.mediaId)
                    done++
                    updateNotification("Hızlı tarama: $done / $quickTotal")
                }
            }
        }

        // ---------- Aşama 2: Derin ML tarama (en yeni fotodan başlar) ----------
        val mlTotal = dao.countAtStage(1)
        if (mlTotal > 0) {
            total = mlTotal
            done = 0
            updateNotification("Derin tarama (yazı/yüz/yemek): 0 / $mlTotal", force = true)
            MlAnalyzer(applicationContext).use { analyzer ->
                loop@ while (true) {
                    val batch = dao.nextAtStage(1, BATCH)
                    if (batch.isEmpty()) break@loop
                    for (item in batch) {
                        checkLimits(limitMs)?.let { return finish(it) }
                        scanMl(analyzer, item.mediaId)
                        done = (done + 1).coerceAtMost(mlTotal) // yeniden denemeler toplamı aşmasın
                        updateNotification("Derin tarama (yazı/yüz/yemek): $done / $mlTotal")
                    }
                }
            }
        }

        return finish(StopReason.FINISHED)
    }

    private suspend fun checkLimits(limitMs: Long): StopReason? {
        if (isStopped) return StopReason.CANCELLED
        if (System.currentTimeMillis() - startedAt > limitMs) return StopReason.TIME_LIMIT
        lowBatteryReason()?.let { return it }
        if (!waitForCoolDown(startedAt + limitMs)) {
            return if (isStopped) StopReason.CANCELLED else StopReason.HOT
        }
        return null
    }

    private suspend fun scanQuick(mediaId: Long) {
        val uri = GallerySync.uriOf(mediaId)
        val cr = applicationContext.contentResolver
        try {
            val raw = cr.loadThumbnail(uri, Size(THUMB, THUMB), null)
            val bmp = if (raw.config == Bitmap.Config.HARDWARE) {
                raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
            } else {
                raw
            }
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
        } catch (_: Exception) {
            // Bozuk/okunamayan dosya: tekrar denemeyelim
            dao.updateQuick(mediaId, null, null, null, null, null)
        }
    }

    private suspend fun scanMl(analyzer: MlAnalyzer, mediaId: Long) {
        val uri = GallerySync.uriOf(mediaId)
        val res = try {
            // Tarama durdurulsa da eldeki foto bitirilir: ML Kit çalışırken resmi ve modeli serbest bırakmak yerel çökmeye yol açar.
            withContext(NonCancellable) { analyzer.analyze(uri) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutOfMemoryError) {
            Log.w("ScanWorker", "Derin taramada bellek yetmedi: $mediaId", e)
            MlResult()
        } catch (e: Exception) {
            Log.w("ScanWorker", "Derin tarama başarısız: $mediaId", e)
            MlResult()
        }
        dao.updateMl(
            mediaId, res.charCount, res.faceCount, res.foodScore, res.labels, res.hasBarcode, res.textSnippet,
            res.isComplete, MAX_ML_ATTEMPTS,
        )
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
            updateNotification("Telefon ısındı, soğuması bekleniyor…", force = true)
            delay(20_000)
        }
    }

    private fun finish(reason: StopReason): Result {
        ScanSettings.setLastStop(applicationContext, reason, done)
        return Result.success(workDataOf("reason" to reason.name, "done" to done))
    }

    /**
     * Yalnız bildirimin yazısını yeniler. Her seferinde setForeground çağırmak servisi yeniden başlatır;
     * tarama tam o sırada biterse Android uygulamayı "startForeground çağrılmadı" diye kapatır.
     */
    private fun updateNotification(text: String, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (isStopped || (!force && now - lastNotifiedAt < NOTIFY_INTERVAL_MS)) return
        lastNotifiedAt = now
        notifications.notify(NOTIF_ID, notification(text))
    }

    private fun foregroundInfo(text: String) =
        ForegroundInfo(NOTIF_ID, notification(text), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

    private fun notification(text: String): Notification {
        if (notifications.getNotificationChannel(CHANNEL) == null) {
            notifications.createNotificationChannel(
                NotificationChannel(CHANNEL, "Tarama", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val open = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        return NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("TrashPhotos taranıyor")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setProgress(total.coerceAtLeast(1), done, total == 0)
            .addAction(0, "Durdur", stop)
            .build()
    }

    companion object {
        const val WORK_NAME = "scan"
        private const val CHANNEL = "scan"
        private const val NOTIF_ID = 42
        private const val BATCH = 100
        private const val NOTIFY_INTERVAL_MS = 1_000L
        private const val MAX_ML_ATTEMPTS = 3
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

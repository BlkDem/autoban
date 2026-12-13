package com.blkdem.autoban.live

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Диагностика: какие уведомления видны, пока звонит телефон, и что в них. Нужна, чтобы найти,
 * где звонилка конкретной прошивки держит имя звонящего (у Honor логи приложений зашифрованы).
 * Файл — в папке приложения (Android/data/com.blkdem.autoban/files), читается по USB:
 * `adb shell cat /sdcard/Android/data/com.blkdem.autoban/files/call-notifications.log`.
 * Пишется только во время звонка, размер ограничен.
 */
object NotificationTrace {
    private const val TAG = "Autoban"
    private const val FILE = "call-notifications.log"
    private const val MAX_BYTES = 256 * 1024L

    fun write(context: Context, sbn: StatusBarNotification, texts: List<String>) {
        runCatching {
            val dir = context.getExternalFilesDir(null) ?: return
            val f = File(dir, FILE)
            if (f.length() > MAX_BYTES) f.writeText("")
            val n = sbn.notification
            val extras = n.extras.keySet().sorted().mapNotNull { k ->
                @Suppress("DEPRECATION")
                val v = n.extras.get(k)
                if (v is CharSequence || v is Array<*> && v.isArrayOf<CharSequence>()) {
                    k + "=" + if (v is Array<*>) v.joinToString(" | ") else v
                } else null
            }
            val time = SimpleDateFormat("dd.MM HH:mm:ss.SSS", Locale.ROOT).format(Date())
            f.appendText(
                "$time ${sbn.packageName} id=${sbn.id} tag=${sbn.tag} category=${n.category} " +
                    "ongoing=${n.flags and Notification.FLAG_ONGOING_EVENT != 0} fullscreen=${n.fullScreenIntent != null}\n" +
                    "  extras: $extras\n  ticker: ${n.tickerText}\n  texts: $texts\n",
            )
        }.onFailure { Log.w(TAG, "notification trace: $it") }
    }
}

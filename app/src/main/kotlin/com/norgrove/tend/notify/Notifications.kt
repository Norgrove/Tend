package com.norgrove.tend.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.norgrove.tend.MainActivity
import com.norgrove.tend.R
import java.time.LocalDate

/**
 * One channel for nudges: no sound, one soft vibration. Quiet hours (22:30–7:00) are kept by
 * the scheduler, so nothing buzzes overnight on the phone or the watch.
 */
object Notifications {
    const val NUDGES = "nudges"
    const val SENNIGHT = "sennight"
    const val SENNIGHT_ID = 900
    const val EXTRA_OPEN = "open"

    fun createChannels(context: Context) {
        val channel = NotificationChannel(NUDGES, "Nudges", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A gentle reminder at an anchor's cue time"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 60)
            setShowBadge(false)
        }
        val sennight = NotificationChannel(SENNIGHT, "Sennight", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Sunday's look back and plan ahead"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 60)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(channel, sennight))
    }

    /** Sunday at 17:00. Tapping it opens Sennight. */
    fun postSennight(context: Context, title: String, text: String) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, SENNIGHT_ID,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN, SENNIGHT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, SENNIGHT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(SENNIGHT_ID, n)
    }

    fun canPost(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun idFor(anchorId: Long) = 1000 + anchorId.toInt()

    fun postNudge(context: Context, anchorId: Long, date: LocalDate, title: String, text: String) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val done = PendingIntent.getBroadcast(
            context, idFor(anchorId),
            NudgeActionReceiver.doneIntent(context, anchorId, date),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, NUDGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(false)
            .setCategory(Notification.CATEGORY_REMINDER)
            .addAction(0, "Done", done)
            .build()
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(idFor(anchorId), n)
    }

    fun cancel(context: Context, anchorId: Long) = NotificationManagerCompat.from(context).cancel(idFor(anchorId))
}

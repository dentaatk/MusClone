package com.ruangakun.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ruangakun.app.data.Account

object Notifications {
    private const val CHANNEL = "reply_done"

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Jawaban selesai", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun replyDone(context: Context, account: Account) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED && android.os.Build.VERSION.SDK_INT >= 33
        ) return
        val open = PendingIntent.getActivity(
            context,
            account.id.hashCode(),
            MainActivity.openIntent(context, account.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(account.name)
            .setContentText("Muse selesai menjawab")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(account.id, 1, notification)
    }

    fun cancel(context: Context, accountId: String) =
        NotificationManagerCompat.from(context).cancel(accountId, 1)
}

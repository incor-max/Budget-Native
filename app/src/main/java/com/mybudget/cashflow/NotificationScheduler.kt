package com.mybudget.cashflow

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val app = context.applicationContext as? Application
            if (app != null) {
                val notifications = BudgetRepository(app).loadNotifications()
                NotificationScheduler.rescheduleAll(context, notifications)
            }
            return
        }

        val notifId = intent.getStringExtra(NotificationScheduler.EXTRA_NOTIF_ID) ?: return
        val title = intent.getStringExtra(NotificationScheduler.EXTRA_TITLE) ?: "Напоминание о платеже"
        val body = intent.getStringExtra(NotificationScheduler.EXTRA_BODY) ?: "Проверьте запланированный платёж"
        val requestCode = intent.getIntExtra(NotificationScheduler.EXTRA_REQUEST_CODE, notifId.hashCode())

        showSystemNotification(context, requestCode, title, body)

        val app = context.applicationContext as? Application
        if (app != null) {
            val notifications = BudgetRepository(app).loadNotifications()
            val item = notifications.firstOrNull { it.id == notifId }
            if (item != null && item.enabled) {
                // Before rescheduling upon receiver trigger, recalculate the fresh actual sum if it's an article notification
                val freshItem = if (item.mode == "article" && !item.category.isNullOrBlank()) {
                    val db = BudgetRepository(app).loadDatabase()
                    val calendar = Calendar.getInstance()
                    val year = calendar.get(Calendar.YEAR)
                    val month = calendar.get(Calendar.MONTH)
                    val key = "%d-%02d".format(year, month + 1)
                    val monthData = db[key]
                    if (monthData != null) {
                        val actualSum = monthData.operations
                            .filter { it.category == item.category }
                            .sumOf { it.amount }
                        item.copy(amount = actualSum)
                    } else {
                        item
                    }
                } else {
                    item
                }
                NotificationScheduler.scheduleNotification(context, freshItem)
            }
        }
    }

    private fun showSystemNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NotificationScheduler.CHANNEL_ID,
                NotificationScheduler.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Напоминания о запланированных платежах CashFlow"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.app_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        notificationManager.notify(notificationId, notification)
    }
}

object NotificationScheduler {
    private val notifDecimalSymbols = DecimalFormatSymbols(Locale("ru", "RU")).apply {
        groupingSeparator = ' '
    }
    private val notifDecimalFormatter = DecimalFormat("#,##0.##", notifDecimalSymbols)
    const val CHANNEL_ID = "cashflow_payment_reminders"
    const val CHANNEL_NAME = "Напоминания о платежах"

    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_REQUEST_CODE = "extra_request_code"

    private val knownAdvanceDays = listOf(0, 1, 2, 3, 7)

    fun scheduleNotification(context: Context, item: NotificationItem) {
        cancelNotification(context, item)
        if (!item.enabled) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val activeAdvanceDays = if (item.advanceDays.isEmpty()) listOf(0) else item.advanceDays.distinct()

        for (advDays in activeAdvanceDays) {
            val triggerAtMillis = computeNextTriggerMillis(item.day, item.time, advDays)
            val reqCode = buildRequestCode(item.id, advDays)
            val pendingIntent = createPendingIntent(context, item, advDays, reqCode)

            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
        }
    }

    fun cancelNotification(context: Context, item: NotificationItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val allDays = (item.advanceDays + knownAdvanceDays).distinct()

        for (advDays in allDays) {
            val reqCode = buildRequestCode(item.id, advDays)
            val intent = Intent(context, NotificationReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    fun rescheduleAll(context: Context, notifications: List<NotificationItem>) {
        for (item in notifications) {
            if (item.enabled) {
                scheduleNotification(context, item)
            } else {
                cancelNotification(context, item)
            }
        }
    }

    private fun scheduleExactOrFallback(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (alarmManager.canScheduleExactAlarms()) {
                    try {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    } catch (_: SecurityException) {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    }
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } catch (_: SecurityException) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            }
            else -> {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }
    }

    private fun createPendingIntent(
        context: Context,
        item: NotificationItem,
        advDays: Int,
        requestCode: Int
    ): PendingIntent {
        val baseName = item.name?.takeIf { it.isNotBlank() }
            ?: item.category?.takeIf { it.isNotBlank() }
            ?: "Платёж"

        val formattedAmount = if (item.amount != null) {
            notifDecimalFormatter.format(item.amount)
        } else {
            "0"
        }

        val title = "$baseName — ${formattedAmount} ₽"

        val body = if (advDays == 0) {
            "Оплата запланирована на сегодня"
        } else {
            "Оплата запланирована на ${item.day}-е число"
        }

        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra(EXTRA_NOTIF_ID, item.id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_REQUEST_CODE, requestCode)
        }

        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildRequestCode(id: String, advDays: Int): Int {
        return id.hashCode() * 31 + advDays
    }

    private fun computeNextTriggerMillis(dayOfMonth: Int, timeStr: String, advDays: Int): Long {
        val now = Calendar.getInstance()
        val parts = timeStr.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 10
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        var year = now.get(Calendar.YEAR)
        var month = now.get(Calendar.MONTH)

        for (offset in 0..3) {
            val candidate = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, maxDay))
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_MONTH, -advDays)
            }

            if (candidate.timeInMillis > now.timeInMillis + 1000L) {
                return candidate.timeInMillis
            }

            month++
            if (month > Calendar.DECEMBER) {
                month = Calendar.JANUARY
                year++
            }
        }

        return now.timeInMillis + 60_000L
    }
}

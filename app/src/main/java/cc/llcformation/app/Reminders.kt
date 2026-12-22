package cc.llcformation.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class Reminder(val at: Long, val deadline: Deadline, val days: Int)

/**
 * Reminders a month before, a week before and on the day, at nine in the morning. One alarm is set at a time, for the nearest: when it
 * rings, everything that came due since the last look is shown and the next is set. One missed while the phone was off is shown when it
 * starts again.
 */
object Reminders {
    private const val CHANNEL = "filings"
    private const val LAST = "lastLook"
    val DAYS_BEFORE = listOf(30, 7, 0)

    fun plan(companies: List<SavedCompany>, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): List<Reminder> =
        Day.deadlines(companies.filter { it.remind }, today).flatMap { deadline ->
            DAYS_BEFORE.map { days -> Reminder(deadline.date.minusDays(days.toLong()).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli(), deadline, days) }
        }.sortedBy { it.at }

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Shows what came due since the last look and sets the alarm for the next one. */
    fun look(context: Context) {
        val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong(LAST, now)
        val planned = plan(CompanyFile.read(context))
        planned.filter { it.at in (last + 1)..now }.forEach { show(context, it) }
        prefs.edit().putLong(LAST, now).apply()

        val alarms = context.getSystemService(AlarmManager::class.java)
        val ring = PendingIntent.getBroadcast(
            context, 1, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.cancel(ring)
        planned.firstOrNull { it.at > now }?.let { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.at, ring) }
    }

    private fun show(context: Context, reminder: Reminder) {
        if (!allowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel), NotificationManager.IMPORTANCE_DEFAULT))
        val filing = context.getString(if (reminder.deadline.kind == DeadlineKind.STATE) R.string.state_filing else R.string.form_5472)
        val words = when (reminder.days) { 30 -> R.string.due_30; 7 -> R.string.due_7; else -> R.string.due_0 }
        val open = PendingIntent.getActivity(
            context, 2, Intent(context, MainActivity::class.java).putExtra("tab", "deadlines").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.brand))
            .setContentTitle(context.getString(words, filing))
            .setContentText(reminder.deadline.company.name)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify("${reminder.deadline.company.id}-${reminder.deadline.kind}".hashCode(), notification)
        } catch (_: SecurityException) {
            // The reader turned notifications off between the check and here: the dates stay in the app.
        }
    }
}

/** Rings at a reminder's time, and after the phone starts or the app is updated, when Android has dropped the alarm. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminders.look(context)
}

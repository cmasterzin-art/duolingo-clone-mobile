package br.app.lingo.feature.engagement

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import br.app.lingo.LingoApplication
import br.app.lingo.MainActivity
import br.app.lingo.R
import br.app.lingo.feature.languages.DailyProgress
import br.app.lingo.feature.nutrition.weekStart
import br.app.lingo.widget.LingoWidgetUpdater
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

fun nextTrigger(now: LocalDateTime, time: LocalTime): LocalDateTime {
    val today = now.toLocalDate().atTime(time)
    return if (today.isAfter(now)) today else today.plusDays(1)
}

data class QuietHours(val start: LocalTime, val end: LocalTime) {
    fun contains(time: LocalTime): Boolean = when {
        start == end -> false
        start < end -> time >= start && time < end
        else -> time >= start || time < end
    }
}

internal fun reminderTrigger(now: LocalDateTime, kind: ReminderKind, time: LocalTime): LocalDateTime {
    val next = nextTrigger(now, time)
    return if (kind == ReminderKind.PLAN) next.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)) else next
}

internal fun reminderNeeded(db: SQLiteDatabase, kind: ReminderKind, now: ZonedDateTime): Boolean {
    val day = now.toLocalDate()
    fun count(sql: String, vararg args: String) = db.rawQuery(sql, args).use { it.moveToFirst(); it.getInt(0) }
    return when (kind) {
        ReminderKind.STUDY -> {
            val start = day.atStartOfDay(now.zone).toInstant().toEpochMilli().toString()
            val end = day.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli().toString()
            !DailyProgress(db).snapshot(day, persist = false).studiedToday &&
                count("SELECT COUNT(*) FROM memory_review WHERE stamp>=? AND stamp<?", start, end) == 0 &&
                count("SELECT COUNT(*) FROM immersion_progress WHERE last_stamp>=? AND last_stamp<?", start, end) == 0
        }
        ReminderKind.MEAL -> count(
            "SELECT COUNT(*) FROM meal_consumption WHERE day=? AND category<>'drink'", day.toString()
        ) == 0
        ReminderKind.REVIEW -> count(
            "SELECT COUNT(*) FROM memory_card WHERE due<=?", now.toInstant().toEpochMilli().toString()
        ) > 0
        ReminderKind.PLAN -> {
            val monday = weekStart(day).plusWeeks(1)
            day.dayOfWeek == DayOfWeek.SUNDAY && count(
                "SELECT COUNT(*) FROM meal_plan WHERE day BETWEEN ? AND ? AND category<>'drink'",
                monday.toString(), monday.plusDays(6).toString()
            ) < 28
        }
    }
}

const val EXTRA_TAB = "lingo_tab"

private val ReminderKind.channel get() = if (this == ReminderKind.MEAL) "meals" else key
internal val ReminderKind.title get() = when (this) {
    ReminderKind.STUDY -> "Estudo"
    ReminderKind.MEAL -> "Refeições"
    ReminderKind.REVIEW -> "Revisões"
    ReminderKind.PLAN -> "Planejamento semanal"
}

private val ReminderKind.destination get() = when (this) {
    ReminderKind.STUDY -> "resume"
    ReminderKind.MEAL, ReminderKind.PLAN -> "meals"
    ReminderKind.REVIEW -> "memory"
}

// Exclude the due date. A delayed worker may still need to fire after today's target time.
internal fun reminderTag(kind: ReminderKind, time: LocalTime, zone: ZoneId) =
    "reminder:${kind.key}:$time:${zone.id}"

internal fun reminderPolicy(continuation: Boolean, matchingPending: Boolean): ExistingWorkPolicy = when {
    continuation -> ExistingWorkPolicy.APPEND_OR_REPLACE
    matchingPending -> ExistingWorkPolicy.KEEP
    else -> ExistingWorkPolicy.REPLACE
}

object Reminders {
    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        ReminderKind.entries.forEach {
            manager.createNotificationChannel(NotificationChannel(it.channel, it.title, NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @androidx.annotation.WorkerThread
    fun schedule(context: Context, kind: ReminderKind, time: LocalTime, continuation: Boolean = false) {
        val now = ZonedDateTime.now()
        val work = WorkManager.getInstance(context)
        val name = "reminder-${kind.key}"
        val tag = reminderTag(kind, time, now.zone)
        val matching = !continuation && work.getWorkInfosForUniqueWork(name).get().any {
            !it.state.isFinished && tag in it.tags
        }
        val due = reminderTrigger(now.toLocalDateTime(), kind, time).atZone(now.zone)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .addTag(tag)
            .setInitialDelay(Duration.between(now, due).coerceAtLeast(Duration.ZERO))
            .setInputData(workDataOf("kind" to kind.name, "day" to due.toLocalDate().toString(), "time" to time.toString()))
            .build()
        work.enqueueUniqueWork(name, reminderPolicy(continuation, matching), request)
    }

    fun snooze(context: Context, kind: ReminderKind) {
        context.getSystemService(NotificationManager::class.java).cancel(100 + kind.ordinal)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(Duration.ofMinutes(30))
            .setInputData(workDataOf("kind" to kind.name, "snooze" to true, "day" to java.time.LocalDate.now().toString()))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("snooze-${kind.key}", ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context, kind: ReminderKind) {
        val work = WorkManager.getInstance(context)
        work.cancelUniqueWork("reminder-${kind.key}")
        work.cancelUniqueWork("snooze-${kind.key}")
        context.getSystemService(NotificationManager::class.java).cancel(100 + kind.ordinal)
    }

    fun apply(context: Context, store: EngagementStore) {
        ReminderKind.entries.forEach { kind ->
            val pref = store.reminder(kind)
            if (pref.on) schedule(context, kind, pref.time) else cancel(context, kind)
        }
    }

    internal fun post(context: Context, kind: ReminderKind) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_TAB, kind.destination)
        val pending = PendingIntent.getActivity(
            context, kind.ordinal, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val delay = PendingIntent.getBroadcast(
            context, kind.ordinal, Intent(context, SnoozeReceiver::class.java).putExtra("kind", kind.name),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = when (kind) {
            ReminderKind.STUDY -> "Que tal uma lição rápida hoje?"
            ReminderKind.MEAL -> "Quer registrar uma refeição de hoje?"
            ReminderKind.REVIEW -> "Há cartões prontos para revisar."
            ReminderKind.PLAN -> "Quer organizar o cardápio da próxima semana?"
        }
        val notification = NotificationCompat.Builder(context, kind.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF3FA00C.toInt())
            .setContentTitle(kind.title)
            .setContentText(text)
            .setContentIntent(pending)
            .addAction(R.drawable.ic_notification, "Adiar 30 min", delay)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(100 + kind.ordinal, notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the post.
        }
    }
}

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = ReminderKind.entries.firstOrNull { it.name == intent.getStringExtra("kind") } ?: return
        Reminders.snooze(context, kind)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val kind = ReminderKind.entries.firstOrNull { it.name == inputData.getString("kind") }
            ?: return Result.success()
        val db = (applicationContext as LingoApplication).storage.writableDatabase
        val store = EngagementStore(db)
        val pref = store.reminder(kind)
        if (!pref.on) return Result.success()
        val now = ZonedDateTime.now()
        val snoozed = inputData.getBoolean("snooze", false)
        val scheduledDay = inputData.getString("day")
        val scheduledTime = inputData.getString("time")
        val currentDay = scheduledDay == null || scheduledDay == now.toLocalDate().toString()
        val currentTime = snoozed || (scheduledTime == null || scheduledTime == pref.time.toString()) &&
            now.toLocalTime() >= pref.time
        if (currentDay && currentTime && !store.quietHours().contains(now.toLocalTime()) &&
            reminderNeeded(db, kind, now)) {
            Reminders.post(applicationContext, kind)
        }
        if (!snoozed) Reminders.schedule(applicationContext, kind, pref.time, continuation = true)
        LingoWidgetUpdater.refresh(applicationContext)
        return Result.success()
    }
}

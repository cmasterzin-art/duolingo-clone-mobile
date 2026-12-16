package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.ZoneId

/** Count only foreground work submitted for grading. Discard long idle stretches. */
internal class StudyTimer {
    private var started: Long? = null
    private var elapsed = 0L

    fun resume() {
        if (started == null) started = SystemClock.elapsedRealtime()
    }

    fun pause() {
        val start = started ?: return
        val duration = SystemClock.elapsedRealtime() - start
        if (duration in 1..120_000L) elapsed += duration
        started = null
    }

    fun seconds(): Int {
        pause()
        return (elapsed / 1000).coerceAtMost(120).toInt()
    }
}

@Composable
internal fun rememberStudyTimer(token: String, position: Int, answering: Boolean): StudyTimer {
    val timer = remember(token, position) { StudyTimer() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(timer, lifecycle, answering) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && answering) timer.resume()
            if (event == Lifecycle.Event.ON_PAUSE) timer.pause()
        }
        lifecycle.addObserver(observer)
        onDispose {
            timer.pause()
            lifecycle.removeObserver(observer)
        }
    }
    return timer
}

internal fun recordStudyTime(db: SQLiteDatabase, course: String, seconds: Int, now: Long) {
    if (seconds <= 0) return
    val date = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    db.execSQL("INSERT OR IGNORE INTO study_time(course,local_day,seconds) VALUES(?,?,0)", arrayOf(course, date))
    db.execSQL("UPDATE study_time SET seconds=seconds+? WHERE course=? AND local_day=?", arrayOf(seconds, course, date))
}

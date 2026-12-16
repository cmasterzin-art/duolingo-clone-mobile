package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Serial dispatch preserves the order of typed edits, pause events and independent favourite toggles.
internal val immersionIo = Dispatchers.IO.limitedParallelism(1)

/** A requested write must finish even if the destination leaves composition while IO is queued. */
internal fun CoroutineScope.saveImmersion(
    write: () -> Unit,
    onFailure: () -> Unit,
    onSaved: () -> Unit
) {
    launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            withContext(NonCancellable + immersionIo) { write() }
            if (isActive) onSaved()
        } catch (_: SQLiteException) {
            if (isActive) onFailure()
        }
    }
}

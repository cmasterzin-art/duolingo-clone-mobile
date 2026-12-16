package br.app.lingo.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Changing the keys clears stale data. A refresh keeps the last result until the new one arrives. */
@Composable
internal fun <T> dbQuery(
    vararg keys: Any?, revision: Int = 0, dispatcher: CoroutineDispatcher = Dispatchers.IO, query: () -> T
): T? = key(keys.toList()) {
    val state = remember { mutableStateOf<T?>(null) }
    LaunchedEffect(revision) {
        val loaded = withContext(dispatcher) { query() }
        withContext(Dispatchers.Main) { state.value = loaded }
    }
    state.value
}

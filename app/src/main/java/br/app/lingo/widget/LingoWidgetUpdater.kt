package br.app.lingo.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

object LingoWidgetUpdater {
    internal val revision = MutableStateFlow(0L)

    suspend fun refresh(context: Context) {
        revision.update { it + 1 }
        listOf(LingoWidget(), LanguagesWidget(), MealsWidget()).forEach { widget ->
            runCatching { widget.updateAll(context.applicationContext) }
        }
    }
}

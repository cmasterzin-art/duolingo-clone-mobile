package br.app.lingo

import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.Composable
import br.app.lingo.feature.languages.ImmersionScreen

@Composable
fun StudyLibraryScreen(db: SQLiteDatabase, onBack: () -> Unit) {
    ImmersionScreen(db = db, onBack = onBack)
}

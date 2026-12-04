package br.app.lingo

import android.app.Application
import br.app.lingo.core.LingoDb

class LingoApplication : Application() {
    val storage by lazy { LingoDb(this) }
}

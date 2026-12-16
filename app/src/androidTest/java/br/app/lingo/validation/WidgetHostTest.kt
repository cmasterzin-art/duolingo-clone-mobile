package br.app.lingo.validation

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.widget.LanguagesWidgetReceiver
import br.app.lingo.widget.LingoWidgetReceiver
import br.app.lingo.widget.MealsWidgetReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class WidgetHostTest {
    private fun textIn(view: View): String = when (view) {
        is TextView -> view.text.toString()
        is ViewGroup -> (0 until view.childCount).joinToString(" ") { textIn(view.getChildAt(it)) }
        else -> ""
    }

    @Test fun registeredWidgetsAndOptionalRealHostCapture() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = AppWidgetManager.getInstance(context)
        val providers = manager.installedProviders.filter { it.provider.packageName == context.packageName }
            .associateBy { it.provider.className }
        val names = listOf(LingoWidgetReceiver::class.java.name, LanguagesWidgetReceiver::class.java.name,
            MealsWidgetReceiver::class.java.name)
        assertEquals(names.toSet(), providers.keys)
        if (InstrumentationRegistry.getArguments().getString("captureWidgets") != "true") return

        // The optional capture requires a temporary binding grant on a dedicated AVD.
        val captures = File(context.cacheDir, "widgets-1.4.1.png")
        val views = mutableListOf<AppWidgetHostView>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            val host = AppWidgetHost(context, 141)
            try {
                scenario.onActivity { activity ->
                    val scale = activity.resources.displayMetrics.density
                    fun dp(value: Int) = (value * scale).roundToInt()
                    val layout = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setBackgroundColor(Color.rgb(226, 238, 246))
                        setPadding(dp(16), dp(12), dp(16), dp(12))
                    }
                    activity.setContentView(layout)
                    host.startListening()
                    names.forEach { className ->
                        val provider = providers.getValue(className)
                        val id = host.allocateAppWidgetId()
                        val options = Bundle().apply {
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 145)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
                        }
                        assertTrue("Grant widget binding on the isolated AVD", manager.bindAppWidgetIdIfAllowed(id, provider.provider, options))
                        val view = host.createView(activity, id, provider)
                        views.add(view)
                        layout.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(144)).apply {
                            bottomMargin = dp(8)
                        })
                    }
                }
                val deadline = SystemClock.elapsedRealtime() + 30_000
                var labels = emptyList<String>()
                do {
                    SystemClock.sleep(300)
                    scenario.onActivity { labels = views.map(::textIn) }
                    if ("Continuar estudos" in labels[0] && "para revisar" in labels[1] &&
                        ("Detalhes ocultos" in labels[2] || "Café" in labels[2])) break
                } while (SystemClock.elapsedRealtime() < deadline)
                instrumentation.waitForIdleSync()
                val image = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                captures.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                image.recycle()
                assertTrue("Widget rendering failed: $labels", "Continuar estudos" in labels[0] &&
                    "para revisar" in labels[1] && ("Detalhes ocultos" in labels[2] || "Café" in labels[2]))
            } finally {
                scenario.onActivity {
                    host.stopListening()
                    host.deleteHost()
                }
            }
        }
    }
}

package dev.aura.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import dev.aura.navigation.Screen
import dev.aura.settings.SettingsPanel
import dev.aura.state.AuraModel
import dev.aura.ui.AuraTheme
import dev.aura.ui.Home

class HomeActivity : ComponentActivity() {
    private val model: AuraModel by viewModels()
    private val controls by lazy { HomeControl(this) }
    private var defaultHome by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        setContent {
            val stage by lifecycle.currentStateAsState()
            val home = model.screen == Screen.Home
            LaunchedEffect(home, stage) {
                if (home) bars.hide(WindowInsetsCompat.Type.systemBars())
                else bars.show(WindowInsetsCompat.Type.systemBars())
            }
            AuraTheme {
                BackHandler(!home) { model.navigate(Screen.Home) }
                if (home) Home(model.mode, model.motion && stage == Lifecycle.State.RESUMED) {
                    model.navigate(Screen.Settings)
                } else SettingsPanel(defaultHome, model.motion, model::setAnimations,
                    model::previewMode, controls) { model.navigate(Screen.Home) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        defaultHome = controls.isDefault()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) model.navigate(Screen.Home)
    }
}

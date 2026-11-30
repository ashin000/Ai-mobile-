package dev.aura.launcher

import dev.aura.assistant.DeviceKeys
import dev.aura.assistant.KeyPanel
import dev.aura.assistant.QuestionPanel
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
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
    private val keys by lazy { DeviceKeys(this) }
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
            CompositionLocalProvider(dev.aura.animation.LocalRing provides model.ring) { AuraTheme {
                var keyReturn by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(Screen.Question) }
                val back = { model.navigate(if (model.screen == Screen.Keys) keyReturn else Screen.Home) }
                val openKeys = { keyReturn = model.screen; model.navigate(Screen.Keys) }
                BackHandler(!home, onBack = back)
                Surface(color = Color.Black, contentColor = Color.White) {
                    when (model.screen) {
                        Screen.Home -> Home(model.mode, model.motion && stage == Lifecycle.State.RESUMED,
                            { model.navigate(Screen.Question) }, { model.navigate(Screen.Settings) })
                        Screen.Question -> QuestionPanel(keys, model.motion, openKeys, back)
                        Screen.Keys -> KeyPanel(keys, back)
                        Screen.Settings -> SettingsPanel(defaultHome, model.motion, model::setAnimations,
                            model::updateRing, model::previewMode, controls, openKeys, back)
                    }
                }
            } }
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

package dev.aura.state

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.aura.navigation.Screen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class CoreMode { Idle, Listening, Processing, Speaking, Error }

class AuraModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("appearance", 0)
    var ring by mutableStateOf(dev.aura.animation.Ring(
        dev.aura.animation.RingColor.entries.firstOrNull { it.name == prefs.getString("ringColor", "") } ?: dev.aura.animation.RingColor.Ice,
        prefs.getFloat("ringScale", 1f), prefs.getFloat("ringSpeed", 1f)))
        private set
    fun updateRing(value: dev.aura.animation.Ring) {
        ring = value
        prefs.edit().putString("ringColor", value.color.name).putFloat("ringScale", value.scale)
            .putFloat("ringSpeed", value.speed).apply()
    }
    var motion by mutableStateOf(prefs.getBoolean("motion", true))
        private set
    var screen by mutableStateOf(saved.get<Screen>("screen") ?: Screen.Home)
        private set
    var mode by mutableStateOf(CoreMode.Idle)
        private set
    private var preview: Job? = null

    fun navigate(to: Screen) {
        screen = to
        saved["screen"] = to
    }

    fun setAnimations(enabled: Boolean) {
        motion = enabled
        prefs.edit().putBoolean("motion", enabled).apply()
    }

    fun previewMode(value: CoreMode) {
        preview?.cancel()
        mode = value
        navigate(Screen.Home)
        preview = viewModelScope.launch {
            delay(if (value == CoreMode.Error) 750L else 4500L)
            mode = CoreMode.Idle
        }
    }
}

package dev.aura.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.aura.animation.AuraCore
import dev.aura.state.CoreMode

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Home(mode: CoreMode, animate: Boolean, ask: () -> Unit, settings: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AuraCore(mode, animate, Modifier.clip(CircleShape).combinedClickable(
            role = Role.Button, onClickLabel = "Ask AURA", onLongClickLabel = "Open settings",
            onLongClick = settings, onClick = ask
        ).semantics { contentDescription = "AURA core, " + mode.name })
    }
}

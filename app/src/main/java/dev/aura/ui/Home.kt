package dev.aura.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.aura.animation.AuraCore
import dev.aura.animation.LocalRing
import dev.aura.state.CoreMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

private data class Shortcut(val component: ComponentName, val label: String)

private fun launchableApps(context: Context): List<Shortcut> {
    val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(main, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .map { Shortcut(ComponentName(it.activityInfo.packageName, it.activityInfo.name), it.loadLabel(context.packageManager).toString()) }
        .distinctBy { it.component }.sortedBy { it.label.lowercase() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Home(mode: CoreMode, animate: Boolean, ask: () -> Unit, settings: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("orbit_apps", Context.MODE_PRIVATE) }
    val slots = remember(prefs) { mutableStateListOf<String>().apply {
        repeat(5) { prefs.getString("app$it", null)?.let(::add) }
    } }
    var expanded by remember { mutableStateOf(false) }
    var editing by remember { mutableIntStateOf(-1) }
    var apps by remember { mutableStateOf(emptyList<Shortcut>()) }
    var loaded by remember { mutableStateOf(false) }
    val tint = LocalRing.current.color.tint
    fun save() {
        prefs.edit().apply { repeat(5) { putString("app$it", slots.getOrNull(it)) } }.apply()
        editing = -1
    }
    LaunchedEffect(expanded, editing) {
        if (expanded) {
            apps = withContext(Dispatchers.IO) { launchableApps(context) }
            loaded = true
        }
    }
    BackHandler(expanded && editing < 0) { expanded = false }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val radius = minOf(126.dp, minOf(maxWidth, maxHeight) / 2 - 36.dp).coerceAtLeast(0.dp)
        AuraCore(mode, animate, Modifier.clip(CircleShape).combinedClickable(
            role = Role.Button, onClickLabel = if (expanded) "Ask AURA" else "Show favorite apps", onLongClickLabel = "Open settings",
            onLongClick = settings, onClick = { if (expanded) ask() else expanded = true }
        ).semantics { contentDescription = "AURA core, " + mode.name })
        if (expanded) {
            repeat(minOf(slots.size + 1, 5)) { i ->
                val id = slots.getOrNull(i)
                val component = id?.let(ComponentName::unflattenFromString)
                val app = apps.find { it.component == component }
                val label = app?.label ?: if (id == null) "Add app" else "Unavailable app"
                val angle = Math.toRadians(-90.0 + 72 * i)
                Box(Modifier.offset(radius * cos(angle).toFloat(), radius * sin(angle).toFloat())
                    .size(56.dp).clip(CircleShape).background(tint.copy(alpha = .09f))
                    .border(1.dp, tint.copy(alpha = .78f), CircleShape)
                    .combinedClickable(role = Role.Button, onLongClickLabel = "Edit favorite", onLongClick = { editing = i },
                        onClick = {
                            if (app == null) editing = i else {
                                try {
                                    context.startActivity(Intent.makeMainActivity(app.component))
                                    expanded = false
                                } catch (_: RuntimeException) {
                                    Toast.makeText(context, "App unavailable. Choose a replacement.", Toast.LENGTH_SHORT).show()
                                    editing = i
                                }
                            }
                        }).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                    val icon = remember(app) { app?.let { runCatching {
                        context.packageManager.getActivityIcon(it.component).toBitmap(72, 72).asImageBitmap()
                    }.getOrNull() } }
                    if (icon != null) Image(icon, null, Modifier.size(32.dp))
                    else Text(if (id == null) "+" else label.take(1), color = tint, style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
    }
    if (editing >= 0) AlertDialog(onDismissRequest = { editing = -1 },
        title = { Text(if (editing == slots.size) "Add a favorite" else "Edit favorite") },
        text = {
            val options = apps.filter { it.component.flattenToString() !in slots }
            if (!loaded) Text("Loading apps…")
            else if (options.isEmpty()) Text("No other launchable apps available.")
            else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(options, key = { it.component.flattenToString() }) { app ->
                    TextButton(onClick = {
                        val id = app.component.flattenToString()
                        if (editing == slots.size) slots.add(id) else slots[editing] = id
                        save()
                    }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Choose app " + app.label }) { Text(app.label) }
                }
            }
        },
        dismissButton = { if (editing in slots.indices) TextButton(onClick = { slots.removeAt(editing); save() }) { Text("Remove") } },
        confirmButton = { TextButton(onClick = { editing = -1 }) { Text("Close") } })
}

package dev.aura

import android.content.Intent
import android.content.pm.PackageManager
import android.content.ComponentName
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream
import java.util.regex.Pattern
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a disposable English-language AOSP emulator with a stock home app. */
@RunWith(AndroidJUnit4::class)
class HomeWorkflowTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val pm = inst.targetContext.packageManager
    private fun shell(command: String) = device.executeShellCommand(command).trim()
    private fun resolvedHome() = shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME").lineSequence().last()
    private fun tap(text: String) = requireNotNull(device.wait(Until.findObject(By.text(text)), 12000)) { "Missing: $text" }.click()

    @Test fun orbitStartsEmptyAndStopsAtFive() {
        val prefs = inst.targetContext.getSharedPreferences("orbit_apps", 0)
        prefs.edit().clear().commit()
        shell("am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n dev.aura/.launcher.HomeActivity")
        val core = By.descStartsWith("AURA core")
        try {
            requireNotNull(device.wait(Until.findObject(core), 10000)).click()
            val add = By.desc("Add app")
            repeat(5) {
                requireNotNull(device.wait(Until.findObject(add), 10000)).click()
                val option = requireNotNull(device.wait(Until.findObject(By.descStartsWith("Choose app ")), 10000))
                option.click()
                assertTrue(device.wait(Until.gone(By.text("Add a favorite")), 5000))
            }
            assertEquals(5, prefs.all.size)
            assertFalse(device.hasObject(add))
            val pinned = requireNotNull(ComponentName.unflattenFromString(prefs.getString("app0", "")!!))
            val label = pm.getActivityInfo(pinned, 0).loadLabel(pm).toString()
            requireNotNull(device.wait(Until.findObject(By.desc(label)), 5000)).longClick()
            tap("Remove")
            assertTrue(device.wait(Until.hasObject(add), 5000))
            assertEquals(4, prefs.all.size)
            device.pressBack()
        } finally {
            prefs.edit().clear().commit()
            device.pressHome()
        }
    }

    @Test fun cancelDisableThenRestoreStockHome() {
        val current = ComponentName.unflattenFromString(resolvedHome())
        val stock = if (current != null && current.packageName !in setOf("android", "dev.aura")) {
            current
        } else {
            // A clean AOSP image can resolve HOME to ResolverActivity after installing a second launcher.
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val info = pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
                .first { it.activityInfo.packageName == "com.android.launcher3" }.activityInfo
            ComponentName(info.packageName, info.name).also {
                shell("cmd package set-home-activity " + it.flattenToString())
            }
        }
        val label = pm.getApplicationLabel(pm.getApplicationInfo(stock.packageName, 0)).toString()
        try {
            shell("am start -W -n dev.aura/.launcher.HomeActivity")
            requireNotNull(device.wait(Until.findObject(By.descStartsWith("AURA core")), 15000)).longClick()
            tap("Set AURA as default")
            tap("Project AURA")
            val confirm = requireNotNull(device.wait(Until.findObject(By.text(Pattern.compile("(?i)set as default|ok|allow|always"))), 8000)) {
                "Missing Android home role confirmation"
            }
            confirm.click()
            assertTrue(device.wait(Until.gone(By.text(Pattern.compile("(?i)set as default|ok|allow|always"))), 8000))
            assertTrue(resolvedHome().startsWith("dev.aura/"))
            device.pressHome()
            requireNotNull(device.wait(Until.findObject(By.descStartsWith("AURA core")), 15000)).longClick()
            tap("Disable AURA Launcher")
            tap("Cancel")
            assertTrue(resolvedHome().startsWith("dev.aura/"))
            tap("Disable AURA Launcher")
            tap("Choose home app")
            tap(label)
            device.pressHome()
            assertTrue(device.wait(Until.hasObject(By.pkg(stock.packageName).depth(0)), 15000))
            assertEquals(stock.packageName, ComponentName.unflattenFromString(resolvedHome())?.packageName)
        } catch (failure: Throwable) {
            val hierarchy = ByteArrayOutputStream()
            device.dumpWindowHierarchy(hierarchy)
            val labels = Regex("""(?:text|content-desc|resource-id)="([^"]+)"""")
                .findAll(hierarchy.toString("UTF-8")).map { it.groupValues[1] }.distinct().joinToString()
            throw AssertionError("Screen: $labels", failure)
        } finally {
            shell("cmd package set-home-activity " + stock.flattenToString())
            device.pressHome()
        }
    }
}

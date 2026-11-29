package dev.aura

import android.content.ComponentName
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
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

    @Test fun cancelDisableThenRestoreStockHome() {
        val original = resolvedHome()
        val stock = requireNotNull(ComponentName.unflattenFromString(original))
        check(stock.packageName != "android" && stock.packageName != "dev.aura") { "Start the emulator with its stock launcher selected" }
        val label = pm.getApplicationLabel(pm.getApplicationInfo(stock.packageName, 0)).toString()
        try {
            shell("am start -W -n dev.aura/.launcher.HomeActivity")
            requireNotNull(device.wait(Until.findObject(By.descStartsWith("AURA core")), 15000)).click()
            tap("Set AURA as default")
            tap("Project AURA")
            val confirm = requireNotNull(device.wait(Until.findObject(By.text(java.util.regex.Pattern.compile("(?i)set as default|ok|allow|always"))), 8000)) {
                "Missing Android home role confirmation"
            }
            confirm.click()
            assertTrue(device.wait(Until.gone(By.text(java.util.regex.Pattern.compile("(?i)set as default|ok|allow|always"))), 8000))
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
        } finally {
            shell("cmd package set-home-activity " + stock.flattenToString())
            device.pressHome()
        }
    }
}

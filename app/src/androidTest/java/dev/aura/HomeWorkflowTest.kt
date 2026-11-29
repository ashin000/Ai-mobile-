package dev.aura

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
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
    private val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    private fun shell(command: String) = device.executeShellCommand(command).trim()
    private fun resolvedHome() = shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME").lineSequence().last()
    private fun tap(text: String) = requireNotNull(device.wait(Until.findObject(By.text(text)), 12000)) { "Missing: $text" }.click()

    @Test fun cancelDisableThenRestoreStockHome() {
        val original = resolvedHome()
        val stock = requireNotNull(ComponentName.unflattenFromString(original))
        check(stock.packageName != "android" && stock.packageName != "dev.aura") { "Start the emulator with its stock launcher selected" }
        val label = pm.getApplicationLabel(pm.getApplicationInfo(stock.packageName, 0)).toString()
        val settingsPackage = requireNotNull(pm.resolveActivity(Intent(Settings.ACTION_HOME_SETTINGS), PackageManager.MATCH_DEFAULT_ONLY)).activityInfo.packageName
        try {
            shell("cmd package set-home-activity dev.aura/.launcher.HomeActivity")
            assertTrue(resolvedHome().startsWith("dev.aura/"))
            device.pressHome()
            requireNotNull(device.wait(Until.findObject(By.descStartsWith("AURA core")), 15000)).longClick()
            tap("Disable AURA Launcher")
            tap("Cancel")
            assertTrue(resolvedHome().startsWith("dev.aura/"))
            tap("Disable AURA Launcher")
            tap("Choose home app")
            assertTrue(device.wait(Until.hasObject(By.pkg(settingsPackage).depth(0)), 12000))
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

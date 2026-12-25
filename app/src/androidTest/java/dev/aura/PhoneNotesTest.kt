package dev.aura

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.aura.assistant.DeviceKeys
import dev.aura.assistant.PhoneNotes
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhoneNotesTest {
    @Test fun phoneNotebookSurvivesReopenAndForgetsById() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val isolated = "test-aura-phone-notes-" + System.nanoTime()
        val context = object : ContextWrapper(base) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                base.getSharedPreferences(isolated, mode)
        }
        fun ask(command: String) = PhoneNotes.respond(DeviceKeys(context), command).display
        try {
            assertTrue(ask("remember தமிழ் lab").contains("1"))
            assertTrue(ask("recall தமிழ்").contains("தமிழ் lab"))
            assertFalse(base.getSharedPreferences(isolated, 0).all.values.any { it.toString().contains("தமிழ்") })
            assertTrue(ask("forget 1").contains("Removed"))
            assertFalse(ask("memory").contains("lab"))
        } finally {
            base.deleteSharedPreferences(isolated)
        }
    }
}

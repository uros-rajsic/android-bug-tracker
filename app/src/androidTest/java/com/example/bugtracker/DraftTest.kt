package com.example.bugtracker

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DraftTest {
 @Test fun draftRestoresInNewViewModel() = runBlocking {
 val instrumentation = InstrumentationRegistry.getInstrumentation()
 val app = instrumentation.targetContext.applicationContext as Application
 val prefs = app.getSharedPreferences("draft", 0)
 prefs.edit().clear().commit()
 lateinit var first: TrackerViewModel
 instrumentation.runOnMainSync { first = TrackerViewModel(app) }
 val issue = Issue(title = "Unfinished", description = "Keep me", priority = "High")
 instrumentation.runOnMainSync { first.update(issue) }
 repeat(100) {
 if (prefs.getString("issue", null)?.contains("Unfinished") != true) delay(20)
 }
 lateinit var restored: TrackerViewModel
 instrumentation.runOnMainSync { restored = TrackerViewModel(app) }
 assertEquals(issue, restored.draft.value)
 prefs.edit().clear().commit()
 Unit
 }
}

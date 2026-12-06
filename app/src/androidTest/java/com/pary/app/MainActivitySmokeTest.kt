package com.pary.app

import android.Manifest
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies a real Android launch and the onboarding-to-workspace navigation flow. */
@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @get:Rule
    val notificationPermission = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun mainActivityStartsAndCanEnterTheMainWorkspace() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetContext = instrumentation.targetContext
        // Exercise the first-launch path on every run, even if the emulator image is reused.
        targetContext.getSharedPreferences("pary_onboard", Context.MODE_PRIVATE).edit().clear().commit()
        targetContext.getSharedPreferences("pary", Context.MODE_PRIVATE).edit().clear().commit()
        val device = UiDevice.getInstance(instrumentation)

        ActivityScenario.launch(MainActivity::class.java).use {
            assertTrue(
                "Onboarding screen did not appear",
                device.wait(Until.hasObject(By.text("Pary")), 30_000),
            )
            val skip = device.wait(Until.findObject(By.text("Пропустить")), 10_000)
            checkNotNull(skip) { "Onboarding skip action was not visible" }.click()
            assertTrue(
                "Main workspace did not appear after onboarding",
                device.wait(Until.hasObject(By.text("Главная")), 30_000),
            )
        }
    }
}

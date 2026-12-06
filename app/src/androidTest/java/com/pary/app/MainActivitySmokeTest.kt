package com.pary.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies that MainActivity launches and attaches its first-frame content on a clean install. */
@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @get:Rule
    val notificationPermission = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun mainActivityLaunchesAndAttachesContent() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetContext = instrumentation.targetContext
        targetContext.getSharedPreferences("pary_onboard", Context.MODE_PRIVATE).edit().clear().commit()
        targetContext.getSharedPreferences("pary", Context.MODE_PRIVATE).edit().clear().commit()

        val intent = Intent(targetContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        val activity = instrumentation.startActivitySync(intent)
        assertFalse("MainActivity finished during startup", activity.isFinishing)
        instrumentation.runOnMainSync {
            assertTrue("Activity content was not attached", activity.window.decorView.isAttachedToWindow)
            val content = activity.findViewById<ViewGroup>(android.R.id.content)
            assertTrue("Activity content container is empty", content.childCount > 0)
            activity.finish()
        }
    }
}

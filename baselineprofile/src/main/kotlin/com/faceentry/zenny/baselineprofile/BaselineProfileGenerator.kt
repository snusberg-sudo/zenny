package com.faceentry.zenny.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Startup, signing in and the four tabs, on the release build with sample data. The texts are the English strings
 * (welcome_blocks_title, login_email, login_password, login_action_btn, tab_*, action_add_transaction): run it on a
 * device set to English.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.faceentry.zenny", includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        signInIfAsked()
        for (tab in listOf("Activity", "Stats", "Settings", "Home")) {
            device.findObject(By.text(tab)).click()
            device.waitForIdle()
        }
        device.findObject(By.desc("Add transaction")).click()
        device.waitForIdle()
        device.pressBack()
        device.waitForIdle()
    }
}

/**
 * The token outlives a run, so only the first iteration is asked. The welcome shows once on a fresh install, or the form
 * comes in after the logo, so this waits for whichever shows first. Sample data takes any password but "wrongpass".
 */
private fun MacrobenchmarkScope.signInIfAsked() {
    val tabs = By.text("Activity")
    val form = By.desc("Email")
    val welcome = By.text("Every yen is a block")
    val deadline = System.currentTimeMillis() + 15_000
    while (
        !device.hasObject(tabs) &&
        !device.hasObject(form) &&
        !device.hasObject(welcome) &&
        System.currentTimeMillis() < deadline
    ) Thread.sleep(200)
    if (device.hasObject(welcome)) {
        device.findObject(By.text("Sign in"))?.click()
        check(device.wait(Until.hasObject(form), 10_000)) { "The sign-in form never appeared" }
    }
    device.findObject(form)?.let {
        // Typed like a person: setText doesn't reach the Compose field's editable node. Keys sent before the field has
        // focus are lost, and the password needs 8 characters, so it waits and leaves room to spare.
        typeInto(form, "me@example.com")
        typeInto(By.desc("Password"), "samplepassword")
        device.executeShellCommand("input keyevent KEYCODE_ESCAPE") // the keyboard would cover Sign in
        device.wait(Until.findObject(By.text("Sign in")), 2_000).click()
    }
    check(device.wait(Until.hasObject(tabs), 15_000)) { "The tabs never appeared" }
}

private fun MacrobenchmarkScope.typeInto(field: BySelector, text: String) {
    device.findObject(field).click()
    device.wait(Until.hasObject(By.copy(field).focused(true)), 2_000)
    Thread.sleep(300) // the keyboard connects a moment after focus
    device.executeShellCommand("input text $text")
}

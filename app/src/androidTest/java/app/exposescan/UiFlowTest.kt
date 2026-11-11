package app.exposescan

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/** Compose UI flows on a real device. Needs the fx.* fixtures installed (scripts/install-fixtures.sh) and the screen unlocked with the app in front. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class UiFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun scanIfNeeded() {
        rule.waitForIdle()
        if (rule.onAllNodesWithText("apps scanned", substring = true).fetchSemanticsNodes().isEmpty()) {
            rule.onNodeWithTag("scan").performClick()
            rule.waitUntil(timeoutMillis = 300_000) { rule.onAllNodesWithText("apps scanned", substring = true).fetchSemanticsNodes().isNotEmpty() }
        }
    }
    private fun openList() { scanIfNeeded(); rule.onNodeWithTag("allApps").performScrollTo().performClick(); rule.waitForIdle() }

    @Test fun a_scanShowsSummary() { scanIfNeeded(); rule.onAllNodesWithText("known tracker SDK", substring = true).onFirst().assertExists(); rule.onAllNodesWithText("Very high exposure", substring = true).onFirst().assertExists() }

    @Test fun b_searchFindsFixtureAndDetailShowsFreeTier() {
        openList()
        rule.onNodeWithTag("search").performTextInput("Fixture Risky")
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("row:fx.risky").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("count").assertTextContains("1 apps")
        rule.onNodeWithTag("row:fx.risky").performClick()
        rule.onNodeWithText("Why this score").assertExists()
        rule.onNodeWithTag("unlock").performScrollTo().assertExists()          // free tier gates the full breakdown
        rule.onNodeWithText("No known tracker SDK found.").assertExists() // fixture risky has no tracker SDK
    }

    @Test fun c_trackerFilterNarrowsList() {
        openList()
        val before = rule.onNodeWithTag("count").fetchSemanticsNode().config.toString()
        rule.onNodeWithText("Has trackers").performClick(); rule.waitForIdle()
        val after = rule.onNodeWithTag("count").fetchSemanticsNode().config.toString()
        Assert.assertNotEquals(before, after)
    }

    @Test fun d_paywallDisabledWithoutBilling() {
        openList(); rule.onNodeWithTag("search").performTextInput("Fixture Risky"); rule.waitForIdle()
        rule.onNodeWithTag("row:fx.risky").performClick(); rule.onNodeWithTag("unlock").performScrollTo().performClick()
        rule.onNodeWithText("One-time unlock").assertExists(); rule.onNodeWithTag("buy").assertIsNotEnabled()
    }

    @Test fun e_limitsScreenProvesNoInternet() {
        scanIfNeeded(); rule.onNodeWithText("See the proof", substring = true).performClick()
        rule.onNodeWithTag("proof").assertTextContains("not declared", substring = true)
    }

    @Test fun f_proUnlockShowsNamedTrackersForFixture() {
        scanIfNeeded(); rule.onNodeWithContentDescription("Settings").performClick(); rule.onNodeWithTag("devPro").performClick()
        rule.onNodeWithContentDescription("Back").performClick(); rule.onNodeWithTag("allApps").performScrollTo().performClick()
        rule.onNodeWithTag("search").performTextInput("Fixture Ads"); rule.waitUntil(5_000) { rule.onAllNodesWithTag("row:fx.ads").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("row:fx.ads").performClick()
        rule.onNodeWithText("Google AdMob (Google)", substring = true).performScrollTo().assertExists()
        rule.onNodeWithText("Contains code from this SDK", substring = true).assertExists()
    }

    @Test fun g_fixButtonsOpenAndroidSettings() {
        scanIfNeeded(); rule.onNodeWithContentDescription("Settings").performClick()
        if (rule.onAllNodesWithTag("devPro").fetchSemanticsNodes().isNotEmpty()) rule.onNodeWithTag("devPro").performClick()
        rule.onNodeWithContentDescription("Back").performClick(); rule.onNodeWithTag("allApps").performScrollTo().performClick()
        rule.onNodeWithTag("search").performTextInput("Fixture Risky"); rule.waitUntil(5_000) { rule.onAllNodesWithTag("row:fx.risky").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("row:fx.risky").performClick()
        rule.onNodeWithText("What you can do").performScrollTo().assertExists()
        rule.onNodeWithTag("fix0").performScrollTo().performClick()           // "Review permissions" -> system app-details page
        val dev = androidx.test.uiautomator.UiDevice.getInstance(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation())
        val ok = dev.wait(androidx.test.uiautomator.Until.hasObject(androidx.test.uiautomator.By.pkg("com.android.settings").depth(0)), 8_000) ||
            (dev.currentPackageName != "app.exposescan.debug")
        val pkg = dev.currentPackageName; dev.pressBack()
        Assert.assertTrue("expected the system settings app in front, got $pkg", ok)
    }

    /** Destructive on purpose but only for two benign fixture apps (fx.*); reinstall with scripts/install-fixtures.sh. Name sorts last so it runs after the others. */
    @Test fun z_fixListRemovesSelectedFixtureApps() {
        scanIfNeeded(); rule.onNodeWithTag("fixList").performScrollTo().performClick()
        val targets = listOf("fx.sdkstripe", "fx.sdkunityads")
        targets.forEach { rule.onNodeWithTag("pick:$it").performScrollTo().performClick() }
        rule.onNodeWithTag("removeSel").performClick(); rule.onNodeWithTag("confirmGo").performClick()
        val dev = androidx.test.uiautomator.UiDevice.getInstance(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation())
        repeat(targets.size) {
            val btn = dev.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(java.util.regex.Pattern.compile("(?i)ok|uninstall|delete"))), 10_000)
            Assert.assertNotNull("Android's uninstall dialog did not appear", btn); btn.click(); Thread.sleep(2_500)
        }
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("summary").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("summary").assertTextContains("Removed 2 of 2")
        val pm = rule.activity.packageManager
        targets.forEach { try { pm.getPackageInfo(it, 0); Assert.fail("$it still installed") } catch (_: android.content.pm.PackageManager.NameNotFoundException) {} }
        rule.onAllNodesWithTag("pick:fx.sdkstripe").assertCountEquals(0)  // list no longer offers removed apps
    }
}

package com.aybrkaknc.sticky

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Looper
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.aybrkaknc.sticky.preferences.ThemePreferences
import com.aybrkaknc.sticky.stickers.StickerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PACK_NAME = "Demo pack"
private const val AMBER = 0xFFFFB872.toInt()
private const val SMILE = "😀"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h712dp-normal-notlong-notround-any-560dpi-keyshidden-nonav")
class Screenshots {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private var atomic = 1
        get() = field++

    @Before
    fun prepare() = with(composeTestRule) {
        onNodeWithText(homeTitle).assertIsDisplayed()
    }.let { }

    private val homeTitle get() = composeTestRule.activity.getString(R.string.app_label).lowercase()

    @Test
    @Config(qualifiers = "+en")
    fun testTakeScreenshotsEnglish() = takeAll("en-US")

    @Test
    @Config(qualifiers = "+tr")
    fun testTakeScreenshotsTurkish() = takeAll("tr-TR")

    private fun takeAll(tag: String) {
        ThemePreferences.theme = ThemePreferences.Theme.LIGHT
        takeEmpty("light", tag)
        ThemePreferences.theme = ThemePreferences.Theme.DARK
        takeEmpty("dark", tag)

        seedPack()

        ThemePreferences.theme = ThemePreferences.Theme.LIGHT
        takeWithPack("light", tag)
        ThemePreferences.theme = ThemePreferences.Theme.DARK
        takeWithPack("dark", tag)

        atomic = 1
    }

    @OptIn(ExperimentalTestApi::class)
    private fun takeEmpty(prefix: String, tag: String) = with(composeTestRule) {
        createScreenshot("${prefix}_home", tag)

        onNodeWithText(activity.getString(R.string.tab_gif)).performClick()
        mainClock.advanceTimeBy(2_000)
        createScreenshot("${prefix}_home_gif", tag)
        onNodeWithText(activity.getString(R.string.tab_sticker)).performClick()
        mainClock.advanceTimeBy(2_000)

        onNodeWithText(activity.getString(R.string.tab_packs)).performClick()
        mainClock.advanceTimeBy(2_000)
        waitUntilAtLeastOneExists(hasTestTag("homeFab"), timeoutMillis = 5_000)
        onNodeWithTag("homeFab").performClick()
        mainClock.advanceTimeBy(2_000)
        waitUntilAtLeastOneExists(hasText(activity.getString(R.string.save)), timeoutMillis = 5_000)
        createScreenshot("${prefix}_new_pack", tag)

        activity.onBackPressedDispatcher.onBackPressed()
        mainClock.advanceTimeBy(2_000)
        waitUntilAtLeastOneExists(hasText(homeTitle), timeoutMillis = 5_000)
        onNodeWithText(activity.getString(R.string.tab_sticker)).performClick()
        mainClock.advanceTimeBy(2_000)
        onNodeWithContentDescription(activity.getString(R.string.settings)).performClick()
        mainClock.advanceTimeBy(2_000)
        createScreenshot("${prefix}_settings", tag)

        onNodeWithText(activity.getString(R.string.theme)).performClick()
        mainClock.advanceTimeBy(2_000)
        createPopupScreenshot("${prefix}_settings_theme_dialog", tag)
        activity.onBackPressedDispatcher.onBackPressed()
        mainClock.advanceTimeBy(2_000)

        activity.onBackPressedDispatcher.onBackPressed()
        mainClock.advanceTimeBy(2_000)
    }

    @OptIn(ExperimentalTestApi::class)
    private fun takeWithPack(prefix: String, tag: String) = with(composeTestRule) {
        onNodeWithText(activity.getString(R.string.tab_packs)).performClick()
        mainClock.advanceTimeBy(2_000)
        waitUntilAtLeastOneExists(hasText(PACK_NAME.uppercase()), timeoutMillis = 5_000)
        createScreenshot("${prefix}_home_pack", tag)

        onNodeWithText(PACK_NAME.uppercase()).performTouchInput { longClick() }
        mainClock.advanceTimeBy(2_000)
        createPopupScreenshot("${prefix}_home_pack_menu", tag)

        onNodeWithText(activity.getString(R.string.delete)).performClick()
        mainClock.advanceTimeBy(2_000)
        createPopupScreenshot("${prefix}_delete_dialog", tag)
        onNodeWithText(activity.getString(R.string.cancel)).performClick()
        mainClock.advanceTimeBy(2_000)

        onNodeWithText(PACK_NAME.uppercase()).performClick()
        mainClock.advanceTimeBy(2_000)
        waitUntilAtLeastOneExists(hasText(PACK_NAME.uppercase()), timeoutMillis = 5_000)
        createScreenshot("${prefix}_pack", tag)

        activity.onBackPressedDispatcher.onBackPressed()
        mainClock.advanceTimeBy(2_000)
    }

    private fun seedPack() = with(composeTestRule.activity) {
        if (StickerRepository.packs.value.isNotEmpty()) return@with
        // Glide delivers on the main looper, so blocking this thread would deadlock; idle it instead.
        val seeding = CoroutineScope(Dispatchers.IO).async {
            val pack = checkNotNull(StickerRepository.insertPack(PACK_NAME, "Sticky", swatch(AMBER)))
            val pictures = listOf(AMBER, 0xFF6A3C00.toInt(), 0xFF8B5000.toInt(), 0xFFEBE0D9.toInt()).mapNotNull {
                StickerRepository.insertSticker(swatch(it), listOf(SMILE))?.id
            }
            StickerRepository.addToPack(pack.id, pictures)
        }
        while (!seeding.isCompleted) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        runBlocking { seeding.await() }
    }

    private fun swatch(color: Int) = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply {
        Canvas(this).drawCircle(128f, 128f, 110f, Paint().apply { this.color = color; isAntiAlias = true })
    }

    private fun createPopupScreenshot(name: String, tag: String) = composeTestRule.onAllNodes(isRoot()).onLast()
        .captureRoboImage("../docs/screenshots/$tag/$atomic-$name.png")

    private fun createScreenshot(name: String, tag: String) = composeTestRule.onRoot()
        .captureRoboImage("../docs/screenshots/$tag/$atomic-$name.png")
}

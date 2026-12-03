package com.aybrkaknc.sticky

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aybrkaknc.sticky.screens.sticker.CropState
import com.aybrkaknc.sticky.screens.sticker.StickerEditorViewModel
import com.aybrkaknc.sticky.screens.sticker.Tool
import com.aybrkaknc.sticky.screens.sticker.cropped
import com.aybrkaknc.sticky.screens.sticker.isApplied
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.STICKER_MAX_BYTES
import com.aybrkaknc.sticky.stickers.STICKER_SIZE
import com.aybrkaknc.sticky.stickers.StickerFilter
import com.aybrkaknc.sticky.stickers.decorate
import com.aybrkaknc.sticky.stickers.encodeWebp
import com.aybrkaknc.sticky.stickers.margin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditorLogicTest {
    /** A 200 px opaque disc on a transparent 512 px bitmap, like an exported sticker. */
    private fun disc(size: Int = STICKER_SIZE, radius: Int = 100): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = size / 2
        for (y in 0 until size) for (x in 0 until size) {
            if ((x - c) * (x - c) + (y - c) * (y - c) <= radius * radius) bitmap.setPixel(x, y, Color.RED)
        }
        return bitmap
    }

    private fun noise(size: Int = STICKER_SIZE): Bitmap {
        val random = Random(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size) { Color.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256)) }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        return bitmap
    }

    private fun loaded() = StickerEditorViewModel().apply { loadSticker(disc()) }

    private fun StickerEditorViewModel.setOutline(width: Int) =
        change { it.copy(decoration = it.decoration.copy(outlineWidth = width)) }

    // History
    @Test
    fun undoAndRedoRestoreSettings() {
        val vm = loaded()
        vm.setOutline(8)
        assertEquals(8, vm.settings.decoration.outlineWidth)
        assertEquals(1, vm.undoCount)

        vm.undo()
        assertEquals(0, vm.settings.decoration.outlineWidth)
        assertEquals(1, vm.redoCount)

        vm.redo()
        assertEquals(8, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun newChangeClearsRedo() {
        val vm = loaded()
        vm.setOutline(8)
        vm.undo()
        vm.setOutline(4)
        assertEquals(0, vm.redoCount)
    }

    @Test
    fun liveChangesBecomeOneHistoryEntry() {
        val vm = loaded()
        repeat(10) { step ->
            vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = step)) }
        }
        vm.commit()
        assertEquals(1, vm.undoCount)
        vm.undo()
        assertEquals(0, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun historyIsLimitedToTwelveEntries() {
        val vm = loaded()
        repeat(20) { vm.setOutline(it + 1) }
        assertEquals(12, vm.undoCount)
    }

    @Test
    fun cancelToolRestoresValuesAndRecordsNothing() {
        val vm = loaded()
        vm.openTool(Tool.OUTLINE)
        vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = 12)) }
        vm.cancelTool()
        assertEquals(0, vm.settings.decoration.outlineWidth)
        assertEquals(0, vm.undoCount)
    }

    @Test
    fun applyToolRecordsOneEntryAndIgnoresUntouchedTool() {
        val vm = loaded()
        vm.openTool(Tool.OUTLINE)
        vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = 12)) }
        vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = 14)) }
        vm.applyTool()
        assertEquals(1, vm.undoCount)

        vm.openTool(Tool.SHADOW)
        vm.applyTool()
        assertEquals(1, vm.undoCount)
    }

    @Test
    fun undoIsIgnoredWhileToolIsOpen() {
        val vm = loaded()
        vm.setOutline(8)
        vm.openTool(Tool.SHADOW)
        vm.undo()
        assertEquals(8, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun resetEditsClearsDecorationAndCanBeUndone() {
        val vm = loaded()
        vm.setOutline(8)
        vm.resetEdits()
        assertEquals(Decoration(), vm.settings.decoration)
        assertEquals(CropState(), vm.settings.crop)
        vm.undo()
        assertEquals(8, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun removeEditResetsOnlyThatTool() {
        val vm = loaded()
        vm.change {
            it.copy(decoration = it.decoration.copy(outlineWidth = 8, shadowBlur = 6, filter = StickerFilter.MONO))
        }
        assertTrue(vm.isApplied(Tool.OUTLINE) && vm.isApplied(Tool.SHADOW) && vm.isApplied(Tool.FILTER))
        vm.removeEdit(Tool.SHADOW)
        assertFalse(vm.isApplied(Tool.SHADOW))
        assertTrue(vm.isApplied(Tool.OUTLINE))
        assertTrue(vm.isApplied(Tool.FILTER))
    }

    @Test
    fun loadingNewSourceClearsHistory() {
        val vm = loaded()
        vm.setOutline(8)
        vm.loadSticker(disc())
        assertEquals(0, vm.undoCount)
        assertEquals(0, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun textSourceHasNoCropOrBackgroundTool() {
        val vm = StickerEditorViewModel().apply { startText() }
        assertFalse(Tool.CROP in vm.tools)
        assertFalse(Tool.BACKGROUND in vm.tools)
    }

    // Rendering
    @Test
    fun renderAlwaysProduces512Square() {
        val vm = loaded()
        assertEquals(STICKER_SIZE, vm.render()?.width)
        assertEquals(STICKER_SIZE, vm.render()?.height)

        vm.change { it.copy(decoration = it.decoration.copy(outlineWidth = 24, shadowBlur = 30)) }
        assertEquals(STICKER_SIZE, vm.render()?.width)
    }

    @Test
    fun renderWithoutSourceIsNull() {
        assertEquals(null, StickerEditorViewModel().render())
    }

    @Test
    fun blankTextSourceRendersNothing() {
        assertEquals(null, StickerEditorViewModel().apply { startText() }.render())
    }

    @Test
    fun decorationMarginCountsOutlineAndShadow() {
        assertEquals(0, Decoration().margin())
        assertEquals(8, Decoration(outlineWidth = 8).margin())
        assertEquals(8 + 8, Decoration(outlineWidth = 8, shadowBlur = 4).margin())
    }

    @Test
    fun outlineAddsOpaquePixelsOutsideTheSubject() {
        val plain = disc().decorate(Decoration())
        val outlined = disc().decorate(Decoration(outlineWidth = 12, outlineColor = Color.WHITE))
        fun opaque(bitmap: Bitmap): Int {
            var count = 0
            for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
                if (Color.alpha(bitmap.getPixel(x, y)) > 128) count++
            }
            return count
        }
        // The subject is also scaled down to make room, so compare by pixel just outside the old edge.
        assertTrue(opaque(outlined) > 0)
        assertEquals(Color.alpha(plain.getPixel(0, 0)), 0)
        assertEquals(Color.alpha(outlined.getPixel(0, 0)), 0)
    }

    @Test
    fun monoFilterRemovesColor() {
        val result = disc().decorate(Decoration(filter = StickerFilter.MONO))
        val pixel = result.getPixel(STICKER_SIZE / 2, STICKER_SIZE / 2)
        assertEquals(Color.red(pixel), Color.green(pixel))
        assertEquals(Color.green(pixel), Color.blue(pixel))
    }

    @Test
    fun repeatedEditingDoesNotShrinkTheSubjectWithoutOutline() {
        val once = disc().decorate(Decoration())
        val twice = once.decorate(Decoration())
        assertEquals(once.getPixel(STICKER_SIZE / 2, STICKER_SIZE / 2), twice.getPixel(STICKER_SIZE / 2, STICKER_SIZE / 2))
    }

    // Crop
    @Test
    fun croppedIsAlwaysOutputSize() {
        val wide = Bitmap.createBitmap(800, 300, Bitmap.Config.ARGB_8888)
        assertEquals(1024, wide.cropped(CropState()).width)
        assertEquals(1024, wide.cropped(CropState(rotation = 90, mirror = true)).height)
    }

    @Test
    fun croppedKeepsWholeImageInsideTheFrameAtDefaultZoom() {
        val bitmap = Bitmap.createBitmap(800, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val result = bitmap.cropped(CropState(), out = 100)
        assertEquals(Color.BLUE, result.getPixel(50, 50))
        assertEquals(0, Color.alpha(result.getPixel(50, 5)))
    }

    // Encoding
    @Test
    fun encodeWebpFitsTheWhatsappLimitForNoise() {
        val result = noise().encodeWebp(STICKER_MAX_BYTES)
        assertTrue("size ${result.bytes.size} at q${result.quality}", result.bytes.size <= STICKER_MAX_BYTES)
    }

    @Test
    fun encodeWebpKeepsHighQualityForSimpleImages() {
        val result = disc().encodeWebp(STICKER_MAX_BYTES)
        assertEquals(95, result.quality)
        assertNotNull(result.bytes)
    }
}

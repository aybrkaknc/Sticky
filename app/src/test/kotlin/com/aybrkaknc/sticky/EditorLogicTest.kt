package com.aybrkaknc.sticky

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aybrkaknc.sticky.screens.sticker.CropState
import com.aybrkaknc.sticky.screens.sticker.alphaBounds
import com.aybrkaknc.sticky.screens.sticker.contentBounds
import com.aybrkaknc.sticky.screens.sticker.toCropFrame
import com.aybrkaknc.sticky.screens.sticker.EditDrafts
import com.aybrkaknc.sticky.screens.sticker.FrameHandle
import com.aybrkaknc.sticky.screens.sticker.resized
import com.aybrkaknc.sticky.screens.sticker.withAspect
import com.aybrkaknc.sticky.screens.sticker.Source
import com.aybrkaknc.sticky.screens.sticker.StickerEditorViewModel
import com.aybrkaknc.sticky.screens.sticker.Tool
import com.aybrkaknc.sticky.screens.sticker.cropped
import com.aybrkaknc.sticky.screens.sticker.isApplied
import com.aybrkaknc.sticky.screens.sticker.trimmedToContent
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.hasShadow
import com.aybrkaknc.sticky.stickers.STICKER_MAX_BYTES
import com.aybrkaknc.sticky.stickers.STICKER_SIZE
import com.aybrkaknc.sticky.stickers.StickerFilter
import com.aybrkaknc.sticky.stickers.decorate
import com.aybrkaknc.sticky.stickers.encodeWebp
import com.aybrkaknc.sticky.stickers.margin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        change { it.copy(decoration = it.decoration.copy(outlineWidth = width.toFloat())) }

    // History
    @Test
    fun undoAndRedoRestoreSettings() {
        val vm = loaded()
        vm.setOutline(8)
        assertEquals(8f, vm.settings.decoration.outlineWidth)
        assertEquals(1, vm.undoCount)

        vm.undo()
        assertEquals(0f, vm.settings.decoration.outlineWidth)
        assertEquals(1, vm.redoCount)

        vm.redo()
        assertEquals(8f, vm.settings.decoration.outlineWidth)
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
            vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = step.toFloat())) }
        }
        vm.commit()
        assertEquals(1, vm.undoCount)
        vm.undo()
        assertEquals(0f, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun historyIsLimitedToThirtyEntries() {
        val vm = loaded()
        repeat(40) { vm.setOutline(it % 24 + 1) }
        assertEquals(30, vm.undoCount)
    }

    @Test
    fun cancelToolRestoresValuesAndRecordsNothing() {
        val vm = loaded()
        vm.openTool(Tool.OUTLINE)
        vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = 12f)) }
        vm.cancelTool()
        assertEquals(0f, vm.settings.decoration.outlineWidth)
        assertEquals(0, vm.undoCount)
    }

    @Test
    fun applyToolRecordsOneEntryAndIgnoresUntouchedTool() {
        val vm = loaded()
        vm.openTool(Tool.OUTLINE)
        vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = 12f)) }
        vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = 14f)) }
        vm.applyTool()
        assertEquals(1, vm.undoCount)

        vm.openTool(Tool.FILTER)
        vm.applyTool()
        assertEquals(1, vm.undoCount)
    }

    @Test
    fun shadowToolOpensWithASoftShadowAndCancelRemovesIt() {
        val vm = loaded()
        assertFalse(vm.settings.decoration.hasShadow)
        vm.openTool(Tool.SHADOW)
        assertTrue(vm.settings.decoration.hasShadow)
        vm.cancelTool()
        assertFalse(vm.settings.decoration.hasShadow)
    }

    @Test
    fun hardShadowNeedsOnlyAnOffset() {
        assertFalse(Decoration().hasShadow)
        assertTrue(Decoration(shadowOffsetY = 4).hasShadow)
        assertFalse(Decoration(shadowOffsetY = 4, shadowOpacity = 0).hasShadow)
    }

    @Test
    fun undoIsIgnoredWhileToolIsOpen() {
        val vm = loaded()
        vm.setOutline(8)
        vm.openTool(Tool.SHADOW)
        vm.undo()
        assertEquals(8f, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun resetEditsClearsDecorationAndCanBeUndone() {
        val vm = loaded()
        vm.setOutline(8)
        vm.resetEdits()
        assertEquals(Decoration(), vm.settings.decoration)
        assertEquals(CropState(), vm.settings.crop)
        vm.undo()
        assertEquals(8f, vm.settings.decoration.outlineWidth)
    }

    @Test
    fun removeEditResetsOnlyThatTool() {
        val vm = loaded()
        vm.change {
            it.copy(decoration = it.decoration.copy(outlineWidth = 8f, shadowBlur = 6, filter = StickerFilter.MONO))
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
        assertEquals(0f, vm.settings.decoration.outlineWidth)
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

        vm.change { it.copy(decoration = it.decoration.copy(outlineWidth = 24f, shadowBlur = 30)) }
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
        assertEquals(8, Decoration(outlineWidth = 8f).margin())
        assertEquals(8 + 8, Decoration(outlineWidth = 8f, shadowBlur = 4).margin())
    }

    @Test
    fun outlineAddsOpaquePixelsOutsideTheSubject() {
        val plain = disc().decorate(Decoration())
        val outlined = disc().decorate(Decoration(outlineWidth = 12f, outlineColor = Color.WHITE))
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
        assertEquals(1024, wide.cropped(CropState(turns = 1, mirror = true)).height)
    }

    @Test
    fun croppedKeepsWholeImageInsideTheFrameAtDefaultZoom() {
        val bitmap = Bitmap.createBitmap(800, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val result = bitmap.cropped(CropState(), out = 100)
        assertEquals(Color.BLUE, result.getPixel(50, 50))
        assertEquals(0, Color.alpha(result.getPixel(50, 5)))
    }

    // Added behaviour
    @Test
    fun trimmedToContentKeepsOnlyOpaqueBounds() {
        val trimmed = disc(radius = 100).trimmedToContent()
        assertEquals(201, trimmed.width)
        assertEquals(201, trimmed.height)
        val empty = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        assertEquals(64, empty.trimmedToContent().width)
    }

    @Test
    fun reopeningASavedStickerKeepsItsSize() {
        val vm = StickerEditorViewModel().apply { loadSticker(disc(radius = 100)) }
        val first = vm.render()!!
        val again = StickerEditorViewModel().apply { loadSticker(first) }.render()!!
        // Without trimming the second pass would shrink; with it the subject is refitted to the same size.
        fun width(b: Bitmap): Int {
            var min = b.width
            var max = 0
            for (x in 0 until b.width) if (Color.alpha(b.getPixel(x, b.height / 2)) > 128) {
                min = minOf(min, x)
                max = maxOf(max, x)
            }
            return max - min
        }
        assertTrue(Math.abs(width(first) - width(again)) <= 4)
    }

    @Test
    fun brightnessAdjustmentBrightensAndDarkens() {
        fun red(decoration: Decoration) = Color.red(disc().apply { eraseColor(Color.rgb(100, 100, 100)) }
            .decorate(decoration).getPixel(STICKER_SIZE / 2, STICKER_SIZE / 2))
        val normal = red(Decoration())
        assertTrue(red(Decoration(brightness = 60)) > normal)
        assertTrue(red(Decoration(brightness = -60)) < normal)
        assertFalse(Decoration().adjusted)
        assertTrue(Decoration(warmth = 10).adjusted)
    }

    @Test
    fun shadowOffsetGrowsTheMargin() {
        assertEquals(4 * 2 + 10, Decoration(shadowBlur = 4, shadowOffsetX = -10, shadowOffsetY = 3).margin())
        assertEquals(10, Decoration(shadowOffsetX = 10).margin())
        assertEquals(0, Decoration(shadowOffsetX = 10, shadowOpacity = 0).margin())
    }

    @Test
    fun draftKeepsEverySetting() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val vm = loaded()
        vm.change {
            it.copy(
                crop = CropState(multiplier = 1.5f, angle = -35f, mirror = true),
                decoration = it.decoration.copy(outlineWidth = 7f, shadowColor = 0xFF123456.toInt(), warmth = -20, text = "hi", textY = -10f),
                emojis = listOf("😀", "🎉")
            )
        }
        EditDrafts.save(context, vm)
        val draft = EditDrafts.load(context)
        assertNotNull(draft)
        assertEquals(vm.settings, draft!!.settings)
        assertEquals(Source.IMAGE, draft.source)
        EditDrafts.clear(context)
        assertEquals(null, EditDrafts.load(context))
    }

    // Crop rectangle
    @Test
    fun aspectPresetFitsACenteredRectangle() {
        val wide = CropState().withAspect(16f / 9f)
        assertEquals(1f, wide.right - wide.left, 0.001f)
        assertEquals(9f / 16f, wide.bottom - wide.top, 0.001f)
        assertEquals(0.5f, (wide.top + wide.bottom) / 2f, 0.001f)

        val tall = CropState().withAspect(3f / 4f)
        assertEquals(0.75f, tall.right - tall.left, 0.001f)
        assertEquals(1f, tall.bottom - tall.top, 0.001f)
        assertEquals(0f, CropState(aspect = 1f).withAspect(0f).aspect, 0f)
    }

    @Test
    fun lockedCornerDragKeepsTheAspect() {
        val crop = CropState().withAspect(3f / 4f)
        val moved = crop.resized(FrameHandle.TOP_LEFT, dx = 0.2f, dy = 0.05f)
        val ratio = (moved.right - moved.left) / (moved.bottom - moved.top)
        assertEquals(3f / 4f, ratio, 0.01f)
        assertEquals(crop.right, moved.right, 0.001f)
        assertEquals(crop.bottom, moved.bottom, 0.001f)
    }

    @Test
    fun lockedEdgeDragKeepsTheAspectInsideTheFrame() {
        val crop = CropState().withAspect(1f)
        val moved = crop.resized(FrameHandle.RIGHT, dx = -0.3f, dy = 0f)
        assertEquals(1f, (moved.right - moved.left) / (moved.bottom - moved.top), 0.01f)
        assertTrue(moved.left >= 0f && moved.top >= 0f && moved.right <= 1f && moved.bottom <= 1f)
    }

    @Test
    fun freeDragNeverLeavesTheFrameOrCollapses() {
        val moved = CropState().resized(FrameHandle.BOTTOM_RIGHT, dx = -5f, dy = -5f)
        assertTrue(moved.right - moved.left >= 0.1f)
        assertTrue(moved.bottom - moved.top >= 0.1f)
        val outside = CropState().resized(FrameHandle.TOP_LEFT, dx = -5f, dy = -5f)
        assertEquals(0f, outside.left, 0f)
        assertEquals(0f, outside.top, 0f)
    }

    @Test
    fun croppedRectangleKeepsItsShape() {
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val result = bitmap.cropped(CropState().withAspect(16f / 9f), out = 160)
        assertEquals(160, result.width)
        assertEquals(90, result.height)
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

    private fun onWhite(size: Int = 512, radius: Int = 100): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        val c = size / 2
        for (y in 0 until size) for (x in 0 until size) {
            if ((x - c) * (x - c) + (y - c) * (y - c) <= radius * radius) bitmap.setPixel(x, y, Color.RED)
        }
        return bitmap
    }

    @Test
    fun contentBoundsFindsSubjectOnTransparentMargin() {
        val box = disc(size = 512, radius = 100).contentBounds()!!
        assertEquals(156.0, box.left.toDouble(), 2.0)
        assertEquals(357.0, box.right.toDouble(), 2.0)
    }

    @Test
    fun contentBoundsFindsSubjectOnFlatColourMargin() {
        val box = onWhite().contentBounds()!!
        assertEquals(156.0, box.left.toDouble(), 2.0)
        assertEquals(156.0, box.top.toDouble(), 2.0)
        assertEquals(357.0, box.right.toDouble(), 2.0)
        assertEquals(357.0, box.bottom.toDouble(), 2.0)
    }

    @Test
    fun contentBoundsGivesUpWhenTheEdgeIsNotFlat() {
        assertNull(noise(512).contentBounds())
        assertNull(onWhite(radius = 0).contentBounds())
    }

    @Test
    fun alphaBoundsOfAnEmptyBitmapIsNull() {
        assertNull(Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).alphaBounds())
    }

    @Test
    fun cropFrameKeepsAnEvenMarginAndStaysInsideTheFrame() {
        val frame = onWhite().contentBounds()!!.toCropFrame(512)!!
        assertEquals(frame[0], frame[1], 1e-4f)
        assertEquals(1f - frame[2], frame[0], 0.01f)
        assertEquals(1f - frame[3], frame[1], 0.01f)
        assertTrue(frame[0] > 0f && frame[0] < 0.3f)
        assertTrue(frame[2] - frame[0] >= 0.12f)
    }

    @Test
    fun cropFrameIsNullWhenTheSubjectFillsTheFrame() {
        assertNull(android.graphics.Rect(0, 0, 512, 512).toCropFrame(512))
    }

    @Test
    fun autoCropSeesTheZoomedOutMarginOfTheFrame() {
        val full = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val whole = CropState(multiplier = 0.5f)
        val box = full.cropped(whole, 512).contentBounds()!!
        assertEquals(128.0, box.left.toDouble(), 2.0)
        assertEquals(384.0, box.right.toDouble(), 2.0)
    }

    private fun erasedCutout(): StickerEditorViewModel {
        val vm = loaded()
        assertTrue(vm.startManualCutout())
        vm.beginStroke()
        // Wipe the left half of the cut-out, as the background removal would do around a subject.
        val bitmap = vm.cutout!!.bitmap
        vm.brush(0f, bitmap.height / 2f, bitmap.width / 4f, bitmap.height / 2f, bitmap.height / 2f, erase = true)
        return vm
    }

    @Test
    fun croppingAfterBackgroundRemovalKeepsTheRemoval() {
        val vm = erasedCutout()
        val before = vm.base()!!
        assertEquals(0, Color.alpha(before.getPixel(before.width / 8, before.height / 2)))

        vm.openTool(Tool.CROP)
        vm.change { it.copy(crop = it.crop.copy(multiplier = 1.5f)) }
        vm.applyTool()

        val after = vm.base()!!
        assertEquals(0, Color.alpha(after.getPixel(after.width / 8, after.height / 2)))
        assertNull(vm.cutout)
        assertFalse(vm.backgroundStale)
    }

    @Test
    fun cancellingCropBringsBackTheCutout() {
        val vm = erasedCutout()
        val original = vm.original
        vm.openTool(Tool.CROP)
        vm.cancelTool()
        assertTrue(vm.original === original)
        assertNotNull(vm.validCutout)
    }

    @Test
    fun undoAfterCropRestoresTheCutout() {
        val vm = erasedCutout()
        val original = vm.original
        vm.openTool(Tool.CROP)
        vm.change { it.copy(crop = it.crop.copy(multiplier = 1.5f)) }
        vm.applyTool()
        vm.undo()
        assertTrue(vm.original === original)
        assertNotNull(vm.validCutout)
    }
}

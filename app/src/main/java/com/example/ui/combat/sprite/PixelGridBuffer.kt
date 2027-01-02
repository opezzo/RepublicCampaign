package com.example.ui.combat.sprite

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs

/**
 * Disciplined 1977 Silver Screen theatrical-poster color palette tuned specifically for
 * HD-2D pixel-art readability against deep midnight-cobalt battlefield lanes.
 */
internal object PixelSpritePalette {
    // Ink & outline anchors
    const val INK: Int = 0xFF04070E.toInt()
    const val SHADOW_INK: Int = 0xFF0B1324.toInt()
    const val CHARCOAL: Int = 0xFF1A2233.toInt()
    const val GUNMETAL_DARK: Int = 0xFF283244.toInt()
    const val GUNMETAL: Int = 0xFF425169.toInt()
    const val GUNMETAL_LIGHT: Int = 0xFF6B7E9B.toInt()

    // Republic Clone armor (warm starlit cream with cool cobalt shading)
    const val ARMOR_HI: Int = 0xFFF7F9FD.toInt()
    const val ARMOR_MID: Int = 0xFFDFE6F2.toInt()
    const val ARMOR_SHADE: Int = 0xFFAAB8CE.toInt()
    const val ARMOR_DEEP: Int = 0xFF6F819E.toInt()

    // Faction & specialized squad trim
    const val COBALT_HI: Int = 0xFF5FB4FF.toInt()
    const val COBALT_MID: Int = 0xFF1D6FC8.toInt()
    const val COBALT_DEEP: Int = 0xFF0E3B75.toInt()

    const val VERMILION_HI: Int = 0xFFE8593A.toInt()
    const val VERMILION_MID: Int = 0xFFBA3A1B.toInt()
    const val VERMILION_DEEP: Int = 0xFF6A1C0E.toInt()

    const val ORANGE_HI: Int = 0xFFF29C44.toInt()
    const val ORANGE_MID: Int = 0xFFD46A1E.toInt()
    const val ORANGE_DEEP: Int = 0xFF7A380F.toInt()

    const val SAGE_HI: Int = 0xFF7AD9BD.toInt()
    const val SAGE_MID: Int = 0xFF3E9C84.toInt()
    const val SAGE_DEEP: Int = 0xFF1E5749.toInt()

    const val GOLD_HI: Int = 0xFFFFE07A.toInt()
    const val GOLD_MID: Int = 0xFFE5A24C.toInt()
    const val GOLD_DEEP: Int = 0xFF8C5A1C.toInt()

    // Jedi robes & skin
    const val ROBE_HI: Int = 0xFF8E6340.toInt()
    const val ROBE_MID: Int = 0xFF613E24.toInt()
    const val ROBE_DEEP: Int = 0xFF362011.toInt()
    const val TUNIC_HI: Int = 0xFFF2E6CE.toInt()
    const val TUNIC_MID: Int = 0xFFD6C29E.toInt()
    const val TUNIC_SHADE: Int = 0xFF9C8562.toInt()
    const val SKIN_HI: Int = 0xFFECC19C.toInt()
    const val SKIN_MID: Int = 0xFFC7946E.toInt()
    const val HAIR_MID: Int = 0xFF7B4928.toInt()

    // Separatist droid & armor tones
    const val B1_HI: Int = 0xFFE0B26C.toInt()
    const val B1_MID: Int = 0xFFB87F3B.toInt()
    const val B1_SHADE: Int = 0xFF75491D.toInt()

    const val B2_HI: Int = 0xFFA4B3C7.toInt()
    const val B2_MID: Int = 0xFF63738A.toInt()
    const val B2_SHADE: Int = 0xFF354052.toInt()

    const val BRONZE_HI: Int = 0xFFD48B45.toInt()
    const val BRONZE_MID: Int = 0xFF915124.toInt()
    const val BRONZE_SHADE: Int = 0xFF4C250F.toInt()

    const val BX_HI: Int = 0xFF5D6A80.toInt()
    const val BX_MID: Int = 0xFF2F3847.toInt()
    const val BX_SHADE: Int = 0xFF151B26.toInt()

    const val AAT_HI: Int = 0xFFE5A24C.toInt()
    const val AAT_MID: Int = 0xFFB86B2B.toInt()
    const val AAT_SHADE: Int = 0xFF6E3912.toInt()

    const val VISOR_GLOW_BLUE: Int = 0xFF7CE0FF.toInt()
    const val VISOR_GLOW_RED: Int = 0xFFFF4A2B.toInt()
    const val HIT_FLASH: Int = 0xFFFFF8DC.toInt()
    const val TRANSPARENT: Int = 0x00000000
}

/**
 * Lightweight ARGB pixel buffer used ONLY during cached sprite-sheet compilation.
 * Produces crisp nearest-neighbor [ImageBitmap] frames with an automatic 1px poster-ink outline.
 */
internal class PixelGridBuffer(val width: Int, val height: Int) {
    private val pixels = IntArray(width * height)

    fun clear() {
        pixels.fill(0)
    }

    fun get(x: Int, y: Int): Int {
        if (x < 0 || x >= width || y < 0 || y >= height) return 0
        return pixels[y * width + x]
    }

    fun px(x: Int, y: Int, color: Int) {
        if (x < 0 || x >= width || y < 0 || y >= height) return
        if ((color ushr 24) == 0) return
        pixels[y * width + x] = color
    }

    fun hLine(x0: Int, x1: Int, y: Int, color: Int) {
        val a = minOf(x0, x1)
        val b = maxOf(x0, x1)
        for (x in a..b) px(x, y, color)
    }

    fun vLine(x: Int, y0: Int, y1: Int, color: Int) {
        val a = minOf(y0, y1)
        val b = maxOf(y0, y1)
        for (y in a..b) px(x, y, color)
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, color: Int) {
        for (yy in y until (y + h)) {
            for (xx in x until (x + w)) {
                px(xx, yy, color)
            }
        }
    }

    fun shadedRect(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        hi: Int,
        mid: Int,
        shade: Int,
    ) {
        for (yy in y until (y + h)) {
            for (xx in x until (x + w)) {
                val c = when {
                    yy == y || xx == x -> hi
                    yy == y + h - 1 || xx == x + w - 1 -> shade
                    else -> mid
                }
                px(xx, yy, c)
            }
        }
    }

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: Int, thickness: Int = 1) {
        var cx = x0
        var cy = y0
        val dx = abs(x1 - x0)
        val dy = abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx - dy
        while (true) {
            if (thickness <= 1) {
                px(cx, cy, color)
            } else {
                px(cx, cy, color)
                px(cx + 1, cy, color)
                px(cx, cy + 1, color)
            }
            if (cx == x1 && cy == y1) break
            val e2 = err * 2
            if (e2 > -dy) {
                err -= dy
                cx += sx
            }
            if (e2 < dx) {
                err += dx
                cy += sy
            }
        }
    }

    fun fillOval(cx: Float, cy: Float, rx: Float, ry: Float, color: Int) {
        val minX = (cx - rx - 1).toInt().coerceAtLeast(0)
        val maxX = (cx + rx + 1).toInt().coerceAtMost(width - 1)
        val minY = (cy - ry - 1).toInt().coerceAtLeast(0)
        val maxY = (cy + ry + 1).toInt().coerceAtMost(height - 1)
        val irx = rx.coerceAtLeast(0.5f)
        val iry = ry.coerceAtLeast(0.5f)
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val nx = (x - cx) / irx
                val ny = (y - cy) / iry
                if (nx * nx + ny * ny <= 1f) {
                    px(x, y, color)
                }
            }
        }
    }

    /**
     * Adds a crisp 1px dark poster-ink outline around all non-transparent pixels so
     * silhouettes pop sharply across all five battlefield lanes on portrait screens.
     */
    fun applyOutline(outlineColor: Int = PixelSpritePalette.INK) {
        val copy = pixels.copyOf()
        for (y in 0 until height) {
            for (x in 0 until width) {
                if ((copy[y * width + x] ushr 24) != 0) continue
                val neighborOpaque =
                    (x > 0 && (copy[y * width + (x - 1)] ushr 24) != 0) ||
                        (x < width - 1 && (copy[y * width + (x + 1)] ushr 24) != 0) ||
                        (y > 0 && (copy[(y - 1) * width + x] ushr 24) != 0) ||
                        (y < height - 1 && (copy[(y + 1) * width + x] ushr 24) != 0)
                if (neighborOpaque) {
                    pixels[y * width + x] = outlineColor
                }
            }
        }
    }

    /**
     * Applies a high-key vintage silver-screen hit flash tint across opaque pixels.
     */
    fun applyTint(tintColor: Int, strength: Float) {
        val t = strength.coerceIn(0f, 1f)
        val tr = (tintColor ushr 16) and 0xFF
        val tg = (tintColor ushr 8) and 0xFF
        val tb = tintColor and 0xFF
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a == 0) continue
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val nr = (r + (tr - r) * t).toInt().coerceIn(0, 255)
            val ng = (g + (tg - g) * t).toInt().coerceIn(0, 255)
            val nb = (b + (tb - b) * t).toInt().coerceIn(0, 255)
            pixels[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
    }

    /**
     * Fades pixels vertically for death collapse dissolution.
     */
    fun applyAlpha(alphaFactor: Float) {
        val f = alphaFactor.coerceIn(0f, 1f)
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a == 0) continue
            val na = (a * f).toInt().coerceIn(0, 255)
            pixels[i] = (na shl 24) or (c and 0x00FFFFFF)
        }
    }

    fun toImageBitmap(): ImageBitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp.asImageBitmap()
    }
}

package com.jaow.stickermanager.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

enum class ResizeMode {
    CONTAIN,
    CROP
}

object ImageConverter {

    const val STICKER_SIZE = 512
    const val TRAY_SIZE = 96
    const val MAX_STICKER_BYTES = 100 * 1024
    const val MAX_TRAY_BYTES = 50 * 1024

    fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun renderSquare(src: Bitmap, size: Int, mode: ResizeMode): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val sw = src.width.toFloat().coerceAtLeast(1f)
        val sh = src.height.toFloat().coerceAtLeast(1f)

        if (mode == ResizeMode.CONTAIN) {
            val scale = min(size / sw, size / sh)
            val dw = sw * scale
            val dh = sh * scale
            val left = (size - dw) / 2f
            val top = (size - dh) / 2f
            canvas.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), paint)
        } else {
            val scale = max(size / sw, size / sh)
            val cropW = (size / scale).toInt().coerceAtLeast(1)
            val cropH = (size / scale).toInt().coerceAtLeast(1)
            val sx = ((src.width - cropW) / 2).coerceAtLeast(0)
            val sy = ((src.height - cropH) / 2).coerceAtLeast(0)
            canvas.drawBitmap(
                src,
                Rect(sx, sy, (sx + cropW).coerceAtMost(src.width), (sy + cropH).coerceAtMost(src.height)),
                Rect(0, 0, size, size),
                paint
            )
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun webpFormat(): Bitmap.CompressFormat {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }

    fun toStickerWebpBytes(context: Context, uri: Uri, mode: ResizeMode = ResizeMode.CONTAIN): ByteArray? {
        val src = decodeBitmap(context, uri) ?: return null
        val square = renderSquare(src, STICKER_SIZE, mode)
        val format = webpFormat()
        val qualities = listOf(92, 82, 72, 62, 50, 40, 30, 20, 12)
        var lastBytes: ByteArray? = null
        for (q in qualities) {
            val baos = ByteArrayOutputStream()
            square.compress(format, q, baos)
            val bytes = baos.toByteArray()
            lastBytes = bytes
            if (bytes.size <= MAX_STICKER_BYTES) {
                return bytes
            }
        }
        return lastBytes
    }

    fun toTrayPngBytes(src: Bitmap): ByteArray {
        val square = renderSquare(src, TRAY_SIZE, ResizeMode.CONTAIN)
        val baos = ByteArrayOutputStream()
        square.compress(Bitmap.CompressFormat.PNG, 100, baos)
        val png = baos.toByteArray()
        if (png.size <= MAX_TRAY_BYTES) return png

        val webpOut = ByteArrayOutputStream()
        square.compress(webpFormat(), 85, webpOut)
        return webpOut.toByteArray()
    }

    fun toPngBytes(context: Context, uri: Uri, size: Int = STICKER_SIZE): ByteArray? {
        val src = decodeBitmap(context, uri) ?: return null
        val square = renderSquare(src, size, ResizeMode.CONTAIN)
        val baos = ByteArrayOutputStream()
        square.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }

    fun createDefaultTrayBytes(label: String): ByteArray {
        val bmp = Bitmap.createBitmap(TRAY_SIZE, TRAY_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF25D366.toInt() }
        canvas.drawRoundRect(RectF(8f, 8f, 88f, 88f), 22f, 22f, bg)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0B141A.toInt()
            textSize = 44f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        val ch = label.trim().take(1).uppercase().ifEmpty { "S" }
        val y = (TRAY_SIZE / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(ch, TRAY_SIZE / 2f, y, textPaint)
        return toTrayPngBytes(bmp)
    }
}

package com.luc4n3x.levyra.ui.share

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend fun writeStoryLoop(bitmap: Bitmap, output: OutputStream) {
    val width = 360
    val height = (width.toFloat() * bitmap.height / bitmap.width).roundToInt().coerceIn(180, 720)
    val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
    val pixels = IntArray(width * height)
    try {
        scaled.getPixels(pixels, 0, width, 0, 0, width, height)
    } finally {
        if (scaled !== bitmap) scaled.recycle()
    }
    encodeStoryLoop(output, pixels, width, height)
}

internal suspend fun encodeStoryLoop(output: OutputStream, pixels: IntArray, width: Int, height: Int) {
    fun word(value: Int) {
        output.write(value)
        output.write(value shr 8)
    }
    output.write("GIF89a".toByteArray())
    word(width)
    word(height)
    output.write(247)
    word(0)
    for (i in 0..255) {
        output.write((i shr 5) * 255 / 7)
        output.write((i shr 2 and 7) * 255 / 7)
        output.write((i and 3) * 85)
    }
    output.write(byteArrayOf(33, -1, 11))
    output.write("NETSCAPE2.0".toByteArray())
    output.write(byteArrayOf(3, 1, 0, 0, 0))
    val strip = height / 10
    val start = height - strip
    repeat(24) { frame ->
        currentCoroutineContext().ensureActive()
        val top = if (frame == 0) 0 else start
        output.write(byteArrayOf(33, -7, 4, 4, 8, 0, 0, 0, 44))
        word(0)
        word(top)
        word(width)
        word(height - top)
        output.write(0)
        output.write(8)
        val packed = ByteArrayOutputStream()
        var pending = 0
        var bits = 0
        fun emit(code: Int) {
            pending = pending or (code shl bits)
            bits += 9
            while (bits >= 8) {
                packed.write(pending)
                pending = pending ushr 8
                bits -= 8
            }
        }
        val phase = frame * PI / 12
        val bars = IntArray(32) { i ->
            (strip * (0.26 + 0.13 * sin(i * 0.57 + phase) + 0.09 * sin(i + 2 * phase))).roundToInt()
        }
        var count = 0
        for (y in top until height) for (x in 0 until width) {
            if (count++ % 200 == 0) emit(256)
            val color = pixels[y * width + x]
            val bar = (x - width / 10) * 40 / width
            val highlight = y >= start && x >= width / 10 && bar in bars.indices &&
                ((x - width / 10) * 40 % width < width * 0.56) &&
                kotlin.math.abs(y - start - strip / 2) < bars[bar]
            emit(if (highlight) 255 else ((color shr 16) and 224) or ((color shr 11) and 28) or ((color shr 6) and 3))
        }
        emit(257)
        if (bits > 0) packed.write(pending)
        val bytes = packed.toByteArray()
        for (offset in bytes.indices step 255) {
            val size = minOf(255, bytes.size - offset)
            output.write(size)
            output.write(bytes, offset, size)
        }
        output.write(0)
    }
    output.write(59)
}

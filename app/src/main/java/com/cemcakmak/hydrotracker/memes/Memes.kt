package com.cemcakmak.hydrotracker.memes

import com.cemcakmak.hydrotracker.R
import androidx.core.content.ContextCompat
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.File

object Memes {
    private const val MAX_SIDE = 900
    private const val PREFS = "memes"

    internal fun userDir(context: Context) = File(context.filesDir, "memes")

    internal fun userFiles(context: Context): List<File> =
        userDir(context).listFiles()?.filter { it.extension == "jpg" }?.sortedBy { it.name }.orEmpty()

    /** Pictures in assets/memes, shown exactly as they are. */
    internal fun builtIn(context: Context): List<String> = context.assets.list("memes").orEmpty().toList()

    private fun keys(context: Context) =
        builtIn(context).map { "a:$it" } + userFiles(context).map { "u:${it.name}" }

    /** The next meme becomes the current one. Blocking: call off the main thread. */
    @Synchronized
    fun nextBitmap(context: Context): Bitmap {
        val keys = keys(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var left = prefs.getString("left", "").orEmpty().split('\n').filter { it in keys }
        if (left.isEmpty()) {
            val last = prefs.getString("last", null)
            left = keys.shuffled()
            // A new round must not open with the meme that closed the previous one.
            if (left.size > 1 && left.first() == last) left = left.drop(1) + left.first()
        }
        val key = left.firstOrNull() ?: return fallback(context)
        prefs.edit {
            putString("left", left.drop(1).joinToString("\n"))
            putString("last", key)
        }
        return load(context, key, MAX_SIDE)
    }

    /** What the latest reminder showed; empty when there was none or it was deleted. */
    fun currentKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last", null)
            ?.takeIf { it in keys(context) }.orEmpty()

    /** The same meme as the latest reminder, so notification, alarm and widget match. Blocking. */
    fun currentBitmap(context: Context, maxSide: Int = MAX_SIDE): Bitmap {
        val key = currentKey(context)
        return if (key.isEmpty()) nextBitmap(context) else load(context, key, maxSide)
    }

    private fun load(context: Context, key: String, maxSide: Int): Bitmap = try {
        val name = key.drop(2)
        decode(
            if (key.startsWith("u:")) File(userDir(context), name).readBytes()
            else context.assets.open("memes/$name").use { it.readBytes() },
            maxSide
        )
    } catch (e: Exception) {
        fallback(context)
    } catch (e: OutOfMemoryError) {
        fallback(context)
    }

    /** Mutable bitmap with the long side at most [maxSide]. */
    private fun decode(bytes: ByteArray, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply {
            inMutable = true
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (inSampleSize * 2) >= maxSide) inSampleSize *= 2
        }
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
        val long = maxOf(bitmap.width, bitmap.height)
        if (long <= maxSide) return bitmap
        return bitmap.scale(
            (bitmap.width * maxSide / long).coerceAtLeast(1),
            (bitmap.height * maxSide / long).coerceAtLeast(1)
        )
    }

    private fun drawCaption(bitmap: Bitmap, top: String, bottom: String) {
        val canvas = Canvas(bitmap)
        drawBlock(canvas, top.uppercase(), atTop = true)
        drawBlock(canvas, bottom.uppercase(), atTop = false)
    }

    private fun drawBlock(canvas: Canvas, text: String, atTop: Boolean) {
        if (text.isBlank()) return
        val width = canvas.width.toFloat()
        val height = canvas.height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            strokeJoin = Paint.Join.ROUND
            textSize = minOf(width / 8f, height / 8f)
        }
        val maxWidth = width * 0.92f
        var lines = wrap(text, paint, maxWidth)
        while ((lines.size > 2 || lines.any { paint.measureText(it) > maxWidth }) && paint.textSize > 10f) {
            paint.textSize *= 0.93f
            lines = wrap(text, paint, maxWidth)
        }
        val lineHeight = paint.textSize * 1.08f
        val margin = height * 0.03f
        var y = if (atTop) margin - paint.ascent() * 0.9f
        else height - margin - paint.descent() - lineHeight * (lines.size - 1)
        for (line in lines) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = paint.textSize * 0.16f
            paint.color = Color.BLACK
            canvas.drawText(line, width / 2, y, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawText(line, width / 2, y, paint)
            y += lineHeight
        }
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        for (word in text.split(' ').filter { it.isNotEmpty() }) {
            val joined = if (lines.isEmpty()) word else "${lines.last()} $word"
            if (lines.isNotEmpty() && paint.measureText(joined) <= maxWidth) lines[lines.lastIndex] = joined
            else lines += word
        }
        return lines
    }

    private fun fallback(context: Context): Bitmap {
        val bitmap = createBitmap(600, 600)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ContextCompat.getColor(context, R.color.ic_launcher_background))
        // The launcher drawing has a wide safety margin: draw it larger than the picture.
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.apply {
            setBounds(-90, -60, 690, 720)
            draw(canvas)
        }
        drawCaption(bitmap, "", "BEBE AWA")
        return bitmap
    }
}

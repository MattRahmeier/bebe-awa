package com.cemcakmak.hydrotracker

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cemcakmak.hydrotracker.memes.Memes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class MemesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun noRepeatUntilAllWereShown() {
        repeat(3) { index ->
            val file = File(Memes.userDir(context).apply { mkdirs() }, "$index.jpg")
            file.outputStream().use {
                Bitmap.createBitmap(1200, 600, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, it)
            }
        }
        val prefs = context.getSharedPreferences("memes", Context.MODE_PRIVATE)
        val expected = Memes.builtIn(context).size + 3
        val shown = List(expected) {
            val bitmap = Memes.nextBitmap(context)
            assertTrue(maxOf(bitmap.width, bitmap.height) <= 900)
            prefs.getString("last", null)
        }
        assertEquals(expected, shown.toSet().size)
    }

    @Test fun withoutPicturesTheKittenIsShown() {
        if (Memes.builtIn(context).isEmpty()) assertEquals(600, Memes.nextBitmap(context).width)
    }

    /** A picture Android cannot read would silently show the kitten instead. */
    @Test fun everyBundledPictureDecodes() {
        for (name in Memes.builtIn(context)) {
            val bytes = context.assets.open("memes/$name").use { it.readBytes() }
            assertTrue(name, android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null)
        }
    }
}

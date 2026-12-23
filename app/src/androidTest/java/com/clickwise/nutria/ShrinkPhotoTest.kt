package com.clickwise.nutria

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ShrinkPhotoTest {
    @Test
    fun shrinksAndRotatesUsingExif() {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val source = File(dir, "test-source.jpg")
        val target = File(dir, "test-target.jpg")
        try {
            // Mitad izquierda roja, derecha azul: girada 90° a la derecha, el rojo queda arriba.
            val bitmap = Bitmap.createBitmap(3264, 2448, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply {
                drawColor(Color.BLUE)
                drawRect(0f, 0f, 1632f, 2448f, Paint().apply { color = Color.RED })
            }
            source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            ExifInterface(source.path).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }

            shrinkPhoto(source, target)

            val result = BitmapFactory.decodeFile(target.path)
            assertEquals(1176, result.width)
            assertEquals(1568, result.height)
            assertTrue(Color.red(result.getPixel(588, 100)) > 200)
            assertTrue(Color.blue(result.getPixel(588, 1460)) > 200)
        } finally {
            source.delete()
            target.delete()
        }
    }
}
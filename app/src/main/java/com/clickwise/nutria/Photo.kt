package com.clickwise.nutria

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import java.io.IOException

/** Lado mayor de la foto que se envía: suficiente para reconocer la comida y muy por debajo de los 7,5 MB de la API. */
private const val MAX_SIDE = 1568

/** Mayor potencia de 2 que reduce la foto al decodificarla sin bajar de [target]; evita cargarla entera en memoria. */
fun sampleSize(side: Int, target: Int = MAX_SIDE): Int {
    var sample = 1
    while (side / (sample * 2) >= target) sample *= 2
    return sample
}

/** Guarda en [target] un JPEG reducido y derecho a partir de la foto de la cámara. */
fun shrinkPhoto(source: File, target: File) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(source.path, bounds)
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(maxOf(bounds.outWidth, bounds.outHeight)) }
    val decoded = BitmapFactory.decodeFile(source.path, options) ?: throw IOException("La foto no se puede leer")

    // BitmapFactory ya gira HEIC/HEIF al decodificar: aplicar además el EXIF la giraría dos veces.
    val rotated = bounds.outMimeType in listOf("image/heic", "image/heif")
    val orientation = if (rotated) 0 else ExifInterface(source.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height))
    val matrix = Matrix().apply { postScale(scale, scale); postRotate(degrees) }
    val photo = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    target.outputStream().use {
        if (!photo.compress(Bitmap.CompressFormat.JPEG, 85, it)) throw IOException("La foto no se puede guardar")
    }
}

/** Foto ya reducida, o null si no hay; con [minSide] la reduce más sin que su lado menor baje de ahí. */
fun loadPhoto(file: File, minSide: Int? = null): Bitmap? {
    if (!file.exists()) return null
    val options = BitmapFactory.Options()
    if (minSide != null) {
        options.inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.path, options)
        options.inSampleSize = sampleSize(minOf(options.outWidth, options.outHeight), minSide)
        options.inJustDecodeBounds = false
    }
    return BitmapFactory.decodeFile(file.path, options)
}

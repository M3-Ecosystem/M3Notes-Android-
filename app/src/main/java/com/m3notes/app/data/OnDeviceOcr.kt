package com.m3notes.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Bundled Latin model, recognition on the device. The source image is never modified. */
object OnDeviceOcr {
    suspend fun recognize(context: Context, uri: Uri): String {
        val image = withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            (resolver.openInputStream(uri) ?: error("Image inaccessible")).use { BitmapFactory.decodeStream(it, null, options) }
            require(options.outWidth in 1..16000 && options.outHeight in 1..16000) { "Image illisible ou trop grande" }
            var sample = 1
            while (options.outWidth / sample > 2400 || options.outHeight / sample > 2400) sample *= 2
            val bitmap = (resolver.openInputStream(uri) ?: error("Image inaccessible")).use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: error("Format d’image non pris en charge")
            val rotation = runCatching {
                (resolver.openInputStream(uri) ?: error("Image inaccessible")).use { input ->
                    when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270
                        else -> 0
                    }
                }
            }.getOrDefault(0)
            InputImage.fromBitmap(bitmap, rotation)
        }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try { recognizer.process(image).await().text } finally { recognizer.close() }
    }
}

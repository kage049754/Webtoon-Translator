package com.claude.webtoontranslator.studio

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.ByteArrayInputStream

internal inline fun createBitmapWithSourceCleanupOnOutOfMemory(
    source: Bitmap,
    create: () -> Bitmap
): Bitmap = try {
    create()
} catch (failure: OutOfMemoryError) {
    if (!source.isRecycled) source.recycle()
    throw failure
}

/**
 * Decodes one user-selected image directly from its picker URI into memory.
 * No source copy, cache file, gallery entry, or persistent URI grant is created.
 */
internal object ImageSessionImporter {
    suspend fun decode(
        context: Context,
        uri: Uri,
        onDecoded: (Bitmap) -> Unit,
        allowGenericMimeType: Boolean = false
    ): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)
        require(
            mimeType == null ||
                mimeType.startsWith("image/") ||
                allowGenericMimeType
        ) {
            "Selected content is not an image"
        }

        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        openInput(resolver, uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        val width = bounds.outWidth
        val height = bounds.outHeight
        require(width > 0 && height > 0) { "Image dimensions could not be read" }

        val orientation = readExifOrientation(resolver, uri)
        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageImportDecodePolicy.inSampleSize(width, height)
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = false
        }

        val bitmap = openInput(resolver, uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: throw IOException("Image could not be decoded")

        val oriented = applyOrientation(bitmap, orientation)
        try {
            currentCoroutineContext().ensureActive()
            // Register ownership before returning across withContext's cancellable
            // dispatcher boundary so the caller can retire an undelivered bitmap.
            onDecoded(oriented)
        } catch (cancelled: CancellationException) {
            if (!oriented.isRecycled) oriented.recycle()
            throw cancelled
        } catch (failure: Exception) {
            if (!oriented.isRecycled) oriented.recycle()
            throw failure
        }
        oriented
    }

    /**
     * Decodes one bounded archive-entry byte array without creating a file or retaining
     * the encoded bytes. The caller owns and should clear the input array after return.
     */
    internal fun decodeEncodedBytes(encoded: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(encoded, 0, encoded.size, bounds)

        val width = bounds.outWidth
        val height = bounds.outHeight
        require(width > 0 && height > 0) { "Archive page dimensions could not be read" }

        val orientation = try {
            ByteArrayInputStream(encoded).use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageImportDecodePolicy.inSampleSize(width, height)
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = false
        }
        val bitmap = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, options)
            ?: throw IOException("Archive page could not be decoded")
        return applyOrientation(bitmap, orientation)
    }

    private fun openInput(resolver: ContentResolver, uri: Uri) =
        resolver.openInputStream(uri) ?: throw IOException("Image could not be opened")

    private fun readExifOrientation(resolver: ContentResolver, uri: Uri): Int =
        try {
            openInput(resolver, uri).use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }

        val oriented = try {
            createBitmapWithSourceCleanupOnOutOfMemory(bitmap) {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
        } catch (_: IllegalArgumentException) {
            bitmap
        }

        if (oriented !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return oriented
    }
}

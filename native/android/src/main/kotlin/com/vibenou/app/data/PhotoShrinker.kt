package com.vibenou.app.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.vibenou.core.me.MyPhoto
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PhotoShrinker(private val resolver: ContentResolver) {
    suspend fun shrink(uri: Uri): MyPhoto? = withContext(Dispatchers.Default) {
        runCatching {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
            val longest = max(size.outWidth, size.outHeight)
            if (longest <= 0) return@runCatching null
            val options = BitmapFactory.Options().apply {
                inSampleSize = Integer.highestOneBit(max(1, longest / CARD_EDGE))
            }
            val turn = resolver.openInputStream(uri)?.use(::turn) ?: Matrix()
            val rough = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@runCatching null
            val scale = min(1f, CARD_EDGE.toFloat() / max(rough.width, rough.height))
            turn.postScale(scale, scale)
            val card = Bitmap.createBitmap(rough, 0, 0, rough.width, rough.height, turn, true)
            val side = min(card.width, card.height)
            val top = ((card.height - side) * 0.3f).roundToInt()
            val square = Bitmap.createBitmap(card, (card.width - side) / 2, top, side, side)
            val small = Bitmap.createScaledBitmap(square, SMALL_EDGE, SMALL_EDGE, true)
            MyPhoto(pack(card, CARD_BYTES), pack(small, SMALL_BYTES))
        }.getOrNull()
    }

    private fun pack(bitmap: Bitmap, limit: Int): ByteArray {
        var quality = 80
        while (true) {
            val bytes = ByteArrayOutputStream().also { bitmap.compress(format, quality, it) }.toByteArray()
            if (bytes.size <= limit || quality <= 30) return bytes
            quality -= 10
        }
    }

    private fun turn(stream: java.io.InputStream) = Matrix().apply {
        val exif = ExifInterface(stream)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                postRotate(90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                postRotate(270f)
                postScale(-1f, 1f)
            }
        }
    }

    private companion object {
        const val CARD_EDGE = 1200
        const val SMALL_EDGE = 168
        const val CARD_BYTES = 160_000
        const val SMALL_BYTES = 12_000

        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }
}

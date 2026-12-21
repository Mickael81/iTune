// Animated GIF/WebP image request builder for Coil 2 using Android 9+ ImageDecoder.

package com.darkxvenom.itune.ui.player.styles

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import androidx.annotation.RequiresApi
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.fetch.SourceResult
import coil.request.ImageRequest
import coil.request.Options
import java.io.File
import java.nio.ByteBuffer

private const val MaxSide = 1080
private val MovingName = Regex("""\.(gif|webp)$""", RegexOption.IGNORE_CASE)

internal fun isMovingPicture(model: Any?): Boolean = when (model) {
    is File -> MovingName.containsMatchIn(model.name)
    is String -> MovingName.containsMatchIn(model.substringBefore('?'))
    else -> false
}

internal fun movingPictureRequest(context: Context, model: Any?): Any? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !isMovingPicture(model)) return model
    return ImageRequest.Builder(context)
        .data(model)
        .decoderFactory(MovingPictureDecoder.Factory)
        .memoryCacheKey("moving:$model")
        .build()
}

@RequiresApi(Build.VERSION_CODES.P)
private class MovingPictureDecoder(private val result: SourceResult) : Decoder {
    override suspend fun decode(): DecodeResult {
        val bytes = result.source.source().readByteArray()
        val drawable = ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            val scale = MaxSide.toFloat() / maxOf(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }
        if (drawable is AnimatedImageDrawable) {
            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        }
        return DecodeResult(drawable = drawable, isSampled = false)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    object Factory : Decoder.Factory {
        override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader): Decoder =
            MovingPictureDecoder(result)
    }
}

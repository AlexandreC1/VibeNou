package com.vibenou.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.people.Picture

private val PhotoRef.focus: BiasAlignment
    get() = when (this) {
        PhotoRef.Window -> BiasAlignment(0f, -0.4f)
        PhotoRef.Braids -> BiasAlignment(0f, -0.9f)
        PhotoRef.Jacket -> BiasAlignment(0f, -0.72f)
        PhotoRef.Moto, PhotoRef.PortSalut -> BiasAlignment(0f, 0.1f)
    }

@Composable
fun Photo(photo: PhotoRef, label: String?, modifier: Modifier) {
    Image(LocalLook.current.photo(photo), label, modifier, photo.focus, ContentScale.Crop)
}

@Composable
fun decoded(bytes: ByteArray?): ImageBitmap? {
    val decode = LocalLook.current.decode
    return remember(bytes) { bytes?.let(decode) }
}

@Composable
fun Portrait(picture: Picture, label: String?, modifier: Modifier) {
    when (picture) {
        is Picture.Sample -> Photo(picture.photo, label, modifier)
        is Picture.Here -> {
            val image = decoded(picture.bytes)
            if (image != null) Image(image, label, modifier, BiasAlignment(0f, -0.4f), ContentScale.Crop)
            else Box(modifier.background(Tone.Soft))
        }
        else -> Box(modifier.background(Tone.Soft))
    }
}

val Picture.isVisible: Boolean get() = this is Picture.Sample || this is Picture.Here || this == Picture.Waiting

@Composable
fun Face(person: Person, side: Dp, modifier: Modifier = Modifier) {
    val copy = LocalCopy.current
    val shape = RoundedCornerShape(8.dp)
    if (person.picture.isVisible) {
        Portrait(person.picture, null, modifier.size(side).clip(shape))
    } else {
        val hidden = person.picture == Picture.Hidden
        val said = Modifier.semantics { contentDescription = if (hidden) copy.photoHidden else copy.noPhoto }
        if (hidden) {
            Envelope(modifier.size(side).clip(shape).then(said), Glyph.Lock, side * 0.36f, 0.54f)
        } else {
            Box(modifier.size(side).background(Tone.Soft, shape).then(said), contentAlignment = Alignment.Center) {
                Icon(Glyph.Person, tint = Tone.Quiet, size = side * 0.4f)
            }
        }
    }
}

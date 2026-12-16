package com.alper.trashphotos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.gallery.GallerySync

/** Tam ekran, iki parmak veya çift dokunuşla (tek el) yakınlaştırılabilir görüntüleyici. */
@Composable
fun PhotoViewer(photo: PhotoEntity, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(photo.mediaId) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (scale > 1.05f) {
                                scale = 1f
                                pan = Offset.Zero
                            } else {
                                scale = 2.6f
                                pan = Offset(
                                    (size.width / 2f - tap.x) * 1.6f,
                                    (size.height / 2f - tap.y) * 1.6f,
                                )
                            }
                        },
                    )
                }
                .pointerInput(photo.mediaId) {
                    detectTransformGestures { _, panChange, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 6f)
                        pan = if (scale == 1f) Offset.Zero else pan + panChange
                    }
                },
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(GallerySync.uriOf(photo.mediaId))
                    .size(2560)
                    .build(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale
                        translationX = pan.x; translationY = pan.y
                    },
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp),
            ) {
                IconButton(onClick = { sharePhoto(context, photo.mediaId) }) {
                    Icon(Icons.Filled.Share, "Paylaş", tint = Color.White)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, "Kapat", tint = Color.White)
                }
            }
        }
    }
}

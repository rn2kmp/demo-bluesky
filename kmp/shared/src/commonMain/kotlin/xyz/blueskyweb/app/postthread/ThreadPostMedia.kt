package xyz.blueskyweb.app.postthread

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage

@Composable
internal fun ThreadPostMedia(
    post: ThreadRow,
    closeLabel: String,
    imageLabel: String,
    altLabel: String,
    onAction: (String, String) -> Unit,
) {
    val style = LocalThreadStyle.current
    val images = post.media.filter { it.kind == "image" }
    var galleryIndex by remember(post.key) { mutableIntStateOf(-1) }
    var playingVideo by remember(post.key) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(top = if (post.media.isEmpty()) 0.dp else if (post.depth == 0) 8.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (images.isNotEmpty()) {
            val shape = RoundedCornerShape(12.dp)
            Column(Modifier.fillMaxWidth().clip(shape), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (images.size == 1) {
                    val image = images.first()
                    ThreadImage(
                        image,
                        imageLabel,
                        altLabel,
                        Modifier.fillMaxWidth().aspectRatio(image.aspectRatio.toFloat().coerceIn(0.75f, 3f)),
                    ) { galleryIndex = 0; onAction("media", post.key) }
                } else {
                    images.chunked(2).forEachIndexed { rowIndex, row ->
                        Row(Modifier.fillMaxWidth().height(if (images.size == 2) 175.dp else 120.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            row.forEachIndexed { columnIndex, image ->
                                ThreadImage(image, imageLabel, altLabel, Modifier.weight(1f).fillMaxSize()) {
                                    galleryIndex = rowIndex * 2 + columnIndex
                                    onAction("media", post.key)
                                }
                            }
                        }
                    }
                }
            }
        }

        post.media.filter { it.kind != "image" }.forEachIndexed { index, media ->
            when (media.kind) {
                "video" -> {
                    val size = Modifier.fillMaxWidth()
                        .aspectRatio(media.aspectRatio.toFloat().coerceIn(0.72f, 2.5f))
                        .clip(RoundedCornerShape(8.dp)).background(Color.Black)
                    if (playingVideo) {
                        ThreadVideo(media.source, size)
                    } else {
                        Box(
                            size.clickable(role = Role.Button) {
                                playingVideo = true
                                onAction("media", post.key)
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = media.thumbnail,
                                contentDescription = media.description.ifEmpty { media.title },
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                            Box(
                                Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.62f))
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            ) {
                                ThreadTextLabel("▶", 24, Color.White)
                            }
                        }
                    }
                }
                else -> Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .border(1.dp, style.border, RoundedCornerShape(8.dp))
                        .clickable(enabled = media.target.isNotEmpty(), role = Role.Button) {
                            onAction("embed/$index", post.key)
                        },
                ) {
                    if (media.thumbnail.isNotEmpty()) {
                        AsyncImage(
                            model = media.thumbnail,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1.91f),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (media.title.isNotEmpty()) {
                            ThreadTextLabel(media.title, 15, weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        }
                        if (media.description.isNotEmpty()) {
                            ThreadTextLabel(media.description, 14, style.muted, maxLines = 4)
                        }
                        if (media.kind == "external" && media.source.isNotEmpty()) {
                            ThreadTextLabel(media.source, 13, style.muted, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (galleryIndex >= 0 && images.isNotEmpty()) {
        val page = rememberPagerState(initialPage = galleryIndex) { images.size }
        Dialog(
            onDismissRequest = { galleryIndex = -1 },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                HorizontalPager(state = page, modifier = Modifier.fillMaxSize()) { index ->
                    val image = images[index]
                    var scale by remember(index) { mutableFloatStateOf(1f) }
                    var translation by remember(index) { mutableStateOf(Offset.Zero) }
                    AsyncImage(
                        model = image.source,
                        contentDescription = image.description.ifEmpty { imageLabel },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                            .pointerInput(index) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    translation = if (scale > 1f) translation + pan else Offset.Zero
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = translation.x
                                translationY = translation.y
                            },
                    )
                }
                Box(Modifier.align(Alignment.TopEnd).padding(10.dp)) {
                    ThreadIconButton("close", closeLabel, 24, 42, Color.White) { galleryIndex = -1 }
                }
                val alt = images[page.currentPage].description
                if (alt.isNotEmpty()) {
                    ThreadTextLabel(
                        alt, 15, Color.White, centered = true,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.75f)).padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThreadImage(
    image: ThreadMedia,
    imageLabel: String,
    altLabel: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val style = LocalThreadStyle.current
    Box(modifier.background(style.surface).clickable(role = Role.Button, onClick = onClick)) {
        AsyncImage(
            model = image.thumbnail.ifEmpty { image.source },
            contentDescription = image.description.ifEmpty { imageLabel },
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        if (image.description.isNotEmpty()) {
            ThreadTextLabel(
                altLabel, 8, style.foreground, androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(style.surface.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .padding(4.dp),
            )
        }
    }
}

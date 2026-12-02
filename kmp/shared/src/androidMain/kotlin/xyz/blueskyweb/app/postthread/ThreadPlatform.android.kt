package xyz.blueskyweb.app.postthread

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlin.math.ceil

@Composable
internal actual fun threadFontFamily(useInter: Boolean): FontFamily {
    val context = LocalContext.current
    return remember(context, useInter) {
        if (useInter) {
            FontFamily(
                Font("fonts/Inter-Regular.otf", context.assets, FontWeight.Normal),
                Font("fonts/Inter-Medium.otf", context.assets, FontWeight.Medium),
                Font("fonts/Inter-SemiBold.otf", context.assets, FontWeight.SemiBold),
                Font("fonts/Inter-Bold.otf", context.assets, FontWeight.Bold),
            )
        } else {
            FontFamily.Default
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal actual fun ThreadVideo(url: String, modifier: Modifier) {
    val context = LocalContext.current
    val player = remember(url, context) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        modifier = modifier,
        factory = { PlayerView(it) },
        update = { it.player = player },
    )
}

internal actual fun threadPlatformTextStyle(): PlatformTextStyle? =
    PlatformTextStyle(includeFontPadding = false)

@kotlin.OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal actual fun threadTestTags(): Modifier = Modifier.semantics {
    testTagsAsResourceId = true
}

internal actual val centerThreadHeaderTitle: Boolean = false

internal actual fun threadFontSize(size: TextUnit, density: Density): TextUnit =
    with(density) { ceil(size.toPx()).toSp() }

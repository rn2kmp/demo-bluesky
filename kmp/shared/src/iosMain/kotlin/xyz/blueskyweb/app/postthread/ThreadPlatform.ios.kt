package xyz.blueskyweb.app.postthread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.viewinterop.UIKitViewController
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVKit.AVPlayerViewController
import platform.Foundation.NSURL

@Composable
internal actual fun threadFontFamily(useInter: Boolean): FontFamily = FontFamily.Default

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun ThreadVideo(url: String, modifier: Modifier) {
    val controller = remember(url) {
        AVPlayerViewController().apply {
            player = NSURL.URLWithString(url)?.let { AVPlayer(uRL = it) }
        }
    }
    DisposableEffect(controller) {
        controller.player?.play()
        onDispose { controller.player?.pause() }
    }
    UIKitViewController(factory = { controller }, modifier = modifier)
}

internal actual fun threadPlatformTextStyle(): PlatformTextStyle? = null

internal actual fun threadTestTags(): Modifier = Modifier

internal actual val centerThreadHeaderTitle: Boolean = true

internal actual fun threadFontSize(size: TextUnit, density: Density): TextUnit = size

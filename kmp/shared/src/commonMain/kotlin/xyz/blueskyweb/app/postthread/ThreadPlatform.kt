package xyz.blueskyweb.app.postthread

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit

@Composable
internal expect fun threadFontFamily(useInter: Boolean): FontFamily

@Composable
internal expect fun ThreadVideo(url: String, modifier: Modifier)

internal expect fun threadPlatformTextStyle(): PlatformTextStyle?

internal expect fun threadTestTags(): Modifier

internal expect val centerThreadHeaderTitle: Boolean

internal expect fun threadFontSize(size: TextUnit, density: Density): TextUnit

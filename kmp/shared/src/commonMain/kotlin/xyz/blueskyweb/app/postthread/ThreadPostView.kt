package xyz.blueskyweb.app.postthread

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import kotlin.math.roundToInt

internal class ThreadStyle(
    appearance: ThreadAppearance,
    private val fontFamily: FontFamily,
    private val density: Density,
) {
    val foreground = Color(appearance.foreground)
    val muted = Color(appearance.muted)
    val controls = Color(appearance.controls)
    val background = Color(appearance.background)
    val border = Color(appearance.border)
    val surface = Color(appearance.surface)
    val primary = Color(appearance.primary)
    val like = Color(appearance.like)
    val repost = Color(appearance.repost)
    val negative = Color(appearance.negative)
    private val scale = appearance.textScale

    fun text(
        size: Double,
        color: Color = foreground,
        weight: FontWeight = FontWeight.Normal,
        centered: Boolean = false,
    ): TextStyle = TextStyle(
        color = color,
        fontFamily = fontFamily,
        fontWeight = weight,
        fontSize = threadFontSize((size * scale).sp, density),
        lineHeight = (size * scale * 1.3).roundToInt().sp,
        textAlign = if (centered) TextAlign.Center else TextAlign.Unspecified,
        platformStyle = threadPlatformTextStyle(),
    )
}

internal val LocalThreadStyle = compositionLocalOf<ThreadStyle> { error("Missing thread style") }

@Composable
internal fun ThreadTextLabel(
    text: String,
    size: Int,
    color: Color = LocalThreadStyle.current.foreground,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    centered: Boolean = false,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = LocalThreadStyle.current.text(
            when (size) { 13 -> 13.1; 17 -> 16.9; else -> size.toDouble() },
            color, weight, centered,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun ThreadDivider() {
    Spacer(Modifier.fillMaxWidth().height(0.5.dp).background(LocalThreadStyle.current.border))
}

@Composable
internal fun ThreadIconButton(
    icon: String,
    label: String,
    iconSize: Int,
    targetSize: Int,
    color: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(targetSize.dp)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ThreadIcon(icon, color, iconSize)
    }
}

@Composable
internal fun ThreadAvatar(url: String?, label: String, diameter: Int, onClick: (() -> Unit)? = null) {
    val style = LocalThreadStyle.current
    val modifier = Modifier.size(diameter.dp).clip(CircleShape).background(style.surface)
    Box(
        if (onClick != null) {
            modifier.semantics { contentDescription = label }
                .clickable(role = Role.Button, onClick = onClick)
        } else {
            modifier
        },
        contentAlignment = Alignment.Center,
    ) {
        if (url == null) {
            ThreadTextLabel("@", diameter / 2, style.muted, FontWeight.SemiBold)
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
internal fun ThreadPostView(
    post: ThreadRow,
    tree: Boolean,
    showLabel: String,
    hideLabel: String,
    closeLabel: String,
    imageLabel: String,
    altLabel: String,
    showMoreLabel: String,
    onAction: (String, String) -> Unit,
) {
    val style = LocalThreadStyle.current
    val isAnchor = post.depth == 0
    var revealed by rememberSaveable(post.key, post.hideContent) { mutableStateOf(false) }
    val visible = !post.hideContent || revealed
    val authorClick = { onAction("author", post.key) }
    val openPost = { onAction("post", post.key) }
    val indent = if (tree && post.depth > 0) post.indent.coerceIn(0, 8) * 16 else 0
    val avatarSize = if (tree && !isAnchor && post.depth > 0) 24 else 42

    Column(Modifier.fillMaxWidth().testTag("postThreadItem-by-${post.handle.removePrefix("@")}")) {
        Column(Modifier.fillMaxWidth().padding(start = (16 + indent).dp, end = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(if (isAnchor) 16.dp else 12.dp)) {
                if (post.parentLine) {
                    Spacer(
                        Modifier.offset(x = (avatarSize / 2 - 1).dp)
                            .width(2.dp).fillMaxHeight().padding(bottom = 4.dp)
                            .background(style.border),
                    )
                }
            }
            if (isAnchor) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ThreadAvatar(post.avatar, post.author, avatarSize, authorClick)
                    Column(
                        Modifier.weight(1f).padding(start = 12.dp)
                            .clickable(role = Role.Button, onClick = authorClick),
                    ) {
                        ThreadAuthor(post, 17)
                        ThreadTextLabel(post.handle, 15, style.muted, maxLines = 1)
                    }
                    post.follow?.let { follow ->
                        ThreadTextLabel(
                            follow.label, 14,
                            style.primary, FontWeight.SemiBold,
                            Modifier.clip(CircleShape).background(style.surface)
                                .clickable(enabled = !follow.disabled, role = Role.Button) {
                                    onAction(follow.id, post.key)
                                }.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    ThreadBody(post, visible, revealed, showLabel, hideLabel, closeLabel, imageLabel, altLabel, showMoreLabel, onAction) {
                        revealed = !revealed
                    }
                    if (post.timestamp.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 13.dp, bottom = 13.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ThreadTextLabel(post.timestamp, 13, style.muted, modifier = Modifier.weight(1f, fill = false))
                            post.dateActions.forEach { action ->
                                ThreadTextLabel(
                                    action.label, 13, style.muted,
                                    modifier = Modifier.clickable(role = Role.Button) { onAction(action.id, post.key) },
                                )
                            }
                        }
                    }
                    if (post.stats.isNotEmpty()) {
                        ThreadDivider()
                        FlowRow(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            post.stats.forEach { stat ->
                                val countIndex = stat.label.indexOf(stat.value)
                                BasicText(
                                    text = buildAnnotatedString {
                                        append(stat.label)
                                        if (stat.value.isNotEmpty() && countIndex >= 0) {
                                            addStyle(
                                                SpanStyle(color = style.foreground, fontWeight = FontWeight.SemiBold),
                                                countIndex, countIndex + stat.value.length,
                                            )
                                        }
                                    },
                                    style = style.text(15.0, style.muted),
                                    modifier = if (stat.disabled) Modifier else Modifier.clickable {
                                        onAction(stat.id, post.key)
                                    },
                                )
                            }
                        }
                    }
                    post.knownLikers?.let { likers ->
                        KnownLikers(likers) { action -> onAction(action, post.key) }
                    }
                    ThreadPostControls(post, big = true, onAction = onAction)
                    Spacer(Modifier.height(7.dp))
                }
            } else if (visible) {
                Row(
                    Modifier.fillMaxWidth().drawBehind {
                        if (post.childLine) {
                            val x = (avatarSize / 2f).dp.toPx()
                            drawLine(style.border, Offset(x, (avatarSize + 4).dp.toPx()), Offset(x, size.height), 2.dp.toPx())
                        }
                    },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ThreadAvatar(post.avatar, post.author, avatarSize, authorClick)
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = openPost),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ThreadAuthor(post, 15, Modifier.widthIn(max = 145.dp))
                            if (post.handle.isNotEmpty()) {
                                ThreadTextLabel(
                                    post.handle, 15, style.muted,
                                    modifier = Modifier.weight(1f).padding(start = 4.dp, end = 4.dp),
                                    maxLines = 1,
                                )
                            }
                            ThreadTextLabel(post.timestamp, 15, style.muted, maxLines = 1)
                        }
                        Box(Modifier.padding(top = 3.dp).clickable(onClick = openPost)) {
                            ThreadBody(post, visible, revealed, showLabel, hideLabel, closeLabel, imageLabel, altLabel, showMoreLabel, onAction) {
                                revealed = !revealed
                            }
                        }
                        ThreadPostControls(post, big = false, onAction = onAction)
                        if (!post.childLine) Spacer(Modifier.height(9.dp))
                    }
                }
            } else {
                ThreadBody(post, false, false, showLabel, hideLabel, closeLabel, imageLabel, altLabel, showMoreLabel, onAction) {
                    revealed = true
                }
            }
        }
        if (!post.childLine || isAnchor) ThreadDivider()
    }
}

@Composable
private fun KnownLikers(likers: ThreadKnownLikers, onAction: (String) -> Unit) {
    val style = LocalThreadStyle.current
    Row(
        Modifier.padding(top = 4.dp, bottom = 8.dp)
            .testTag("knownLikersStat")
            .clickable(onClickLabel = likers.label) { onAction("known-likers") },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width((16 + (likers.avatars.size - 1) * 12).dp).height(16.dp)) {
            likers.avatars.forEachIndexed { index, avatar ->
                Box(
                    Modifier.offset(x = (index * 12).dp)
                        .zIndex(-index.toFloat())
                        .size(16.dp).clip(CircleShape).background(style.surface)
                        .border(0.5.dp, style.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    ThreadAvatar(avatar.url, "", 15)
                }
            }
        }
        BasicText(
            text = buildAnnotatedString {
                likers.text.forEachIndexed { index, part ->
                    if (part.target == null) {
                        append(part.text)
                    } else {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = "known-liker/$index",
                                styles = TextLinkStyles(style = SpanStyle(fontWeight = FontWeight.Medium)),
                                linkInteractionListener = { onAction("known-liker/$index") },
                            ),
                        ) { append(part.text) }
                    }
                }
            },
            style = style.text(13.1, style.muted),
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun ThreadAuthor(post: ThreadRow, size: Int, modifier: Modifier = Modifier) {
    val style = LocalThreadStyle.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        ThreadTextLabel(
            post.author, size, weight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f, fill = false), maxLines = 1,
        )
        if (post.verification.isNotEmpty()) {
            Spacer(Modifier.width(if (post.depth == 0) 4.dp else 2.dp))
            ThreadIcon(post.verification, style.primary, if (post.depth == 0) 14 else 12)
        }
    }
}

@Composable
private fun ThreadBody(
    post: ThreadRow,
    visible: Boolean,
    revealed: Boolean,
    showLabel: String,
    hideLabel: String,
    closeLabel: String,
    imageLabel: String,
    altLabel: String,
    showMoreLabel: String,
    onAction: (String, String) -> Unit,
    toggleRevealed: () -> Unit,
) {
    val style = LocalThreadStyle.current
    var mediaRevealed by rememberSaveable(post.key, post.mediaNotice) { mutableStateOf(false) }
    var expanded by rememberSaveable(post.key) { mutableStateOf(false) }
    val limitLines = post.depth != 0 && !expanded &&
        post.text.sumOf { piece -> piece.text.count { it == '\n' } } >= 25
    Column(Modifier.fillMaxWidth()) {
        if (post.notice.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    .background(style.surface, RoundedCornerShape(6.dp)).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ThreadTextLabel(post.notice, 14, style.muted, modifier = Modifier.weight(1f))
                if (post.canReveal) {
                    ThreadTextLabel(
                        if (revealed) hideLabel else showLabel,
                        14, style.primary, FontWeight.SemiBold,
                        Modifier.clickable(onClick = toggleRevealed),
                    )
                }
            }
        }
        if (visible) {
            if (post.text.any { it.text.isNotEmpty() }) {
                val text = buildAnnotatedString {
                    post.text.forEachIndexed { index, piece ->
                        if (piece.target.isNullOrEmpty()) {
                            append(piece.text)
                        } else {
                            withLink(
                                LinkAnnotation.Clickable(
                                    tag = index.toString(),
                                    styles = TextLinkStyles(style = SpanStyle(color = style.primary)),
                                    linkInteractionListener = { onAction("facet/$index", post.key) },
                                ),
                            ) { append(piece.text) }
                        }
                    }
                    if (post.postNumber.isNotEmpty() && !limitLines) {
                        append("  ")
                        withStyle(SpanStyle(style.muted, fontSize = 11.sp, background = style.surface)) {
                            append(" ${post.postNumber} ")
                        }
                    }
                }
                if (post.depth == 0) {
                    SelectionContainer {
                        BasicText(text, style = style.text(16.9).copy(lineBreak = LineBreak.Paragraph))
                    }
                } else {
                    BasicText(text, style = style.text(15.0), maxLines = if (limitLines) 25 else Int.MAX_VALUE)
                    if (limitLines) {
                        ThreadTextLabel(
                            showMoreLabel, 15, style.primary,
                            modifier = Modifier.clickable(role = Role.Button) { expanded = true },
                        )
                    }
                }
            } else if (post.postNumber.isNotEmpty()) {
                ThreadTextLabel(post.postNumber, 11, style.muted)
            }
            if (post.translation.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                ThreadTextLabel(post.translation, if (post.depth == 0) 17 else 15)
            }
            post.translateAction?.let { translate ->
                ThreadTextLabel(
                    translate.label, 13, style.primary,
                    modifier = Modifier.padding(top = 6.dp)
                        .clickable(enabled = !translate.disabled, role = Role.Button) {
                            onAction(translate.id, post.key)
                        },
                )
            }
            if (post.mediaNotice.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 5.dp)
                        .background(style.surface, RoundedCornerShape(8.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThreadTextLabel(post.mediaNotice, 14, style.muted, modifier = Modifier.weight(1f))
                    if (post.canRevealMedia) {
                        ThreadTextLabel(
                            if (mediaRevealed) hideLabel else showLabel, 14, style.primary,
                            modifier = Modifier.clickable { mediaRevealed = !mediaRevealed },
                        )
                    }
                }
            }
            if (post.mediaNotice.isEmpty() || mediaRevealed) {
                ThreadPostMedia(post, closeLabel, imageLabel, altLabel, onAction)
            }
        }
    }
}

@Composable
private fun ThreadPostControls(post: ThreadRow, big: Boolean, onAction: (String, String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(if (big) 38.dp else 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).widthIn(max = 320.dp).offset(x = if (big) (-5).dp else 0.dp)) {
            post.controls.take(3).forEachIndexed { index, control ->
                val offset = if (index == 0 && !big) (-6).dp else 0.dp
                Row(Modifier.weight(1f).offset(x = offset)) {
                    ThreadPostControl(control, big) { onAction(control.id, post.key) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(if (big) 8.dp else 4.dp)) {
            post.controls.drop(3).forEach { control ->
                ThreadPostControl(control, big) { onAction(control.id, post.key) }
            }
        }
    }
}

@Composable
private fun ThreadPostControl(control: ThreadAction, big: Boolean, onClick: () -> Unit) {
    val style = LocalThreadStyle.current
    val color = when {
        !control.selected -> style.controls
        control.id == "like" -> style.like
        control.id == "reposts" -> style.repost
        else -> style.primary
    }
    Row(
        Modifier.fillMaxHeight().testTag(controlTestTag(control.id))
            .semantics { contentDescription = control.label }
            .clickable(enabled = !control.disabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThreadIcon(control.icon, color, if (big) 22 else 18)
        if (control.value.isNotEmpty()) {
            ThreadTextLabel(control.value, if (big) 15 else 13, color, maxLines = 1)
        }
    }
}

private fun controlTestTag(id: String): String = when (id) {
    "reply" -> "replyBtn"
    "reposts" -> "repostBtn"
    "like" -> "likeBtn"
    "save" -> "postBookmarkBtn"
    "share" -> "postShareBtn"
    "menu" -> "postDropdownBtn"
    else -> id
}

@Composable
internal fun ThreadPlaceholder(row: ThreadRow, onAction: (String, String) -> Unit) {
    val style = LocalThreadStyle.current
    when (row.kind) {
        "skeleton" -> Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.size(42.dp).background(style.surface, CircleShape))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.size(125.dp, 12.dp).background(style.surface, CircleShape))
                Spacer(Modifier.size(190.dp, 12.dp).background(style.surface, CircleShape))
            }
        }
        "action" -> ThreadTextLabel(
            row.notice, 15, style.primary, FontWeight.SemiBold,
            Modifier.fillMaxWidth().clickable(role = Role.Button) { onAction("row", row.key) }
                .padding(start = (16 + row.indent * 16).dp, top = 10.dp, bottom = 10.dp),
        )
        "notice" -> ThreadTextLabel(
            row.notice, 15, style.muted, FontWeight.SemiBold,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                .background(style.surface, RoundedCornerShape(6.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

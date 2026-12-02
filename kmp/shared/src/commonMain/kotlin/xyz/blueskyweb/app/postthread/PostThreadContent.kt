package xyz.blueskyweb.app.postthread

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.rn2kmp.annotations.ReactNativeComponent

@ReactNativeComponent
@Composable
fun PostThreadContent(
    screen: ThreadScreen,
    appearance: ThreadAppearance,
    onAction: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = threadFontFamily(appearance.useInter)
    CompositionLocalProvider(LocalThreadStyle provides ThreadStyle(appearance, fontFamily, LocalDensity.current)) {
        PostThreadScreenContent(screen, onAction, modifier)
    }
}

@Composable
private fun PostThreadScreenContent(
    screen: ThreadScreen,
    onAction: (String, String) -> Unit,
    modifier: Modifier,
) {
    val style = LocalThreadStyle.current
    var showOptions by remember { mutableStateOf(false) }
    val action by rememberUpdatedState(onAction)
    val anchorIndex = screen.rows.indexOfFirst { it.depth == 0 }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = anchorIndex)
    val hasAnchor = screen.rows.any { it.depth == 0 }
    val anchorKey = screen.rows.find { it.depth == 0 }?.key
    LaunchedEffect(anchorKey) {
        if (hasAnchor) listState.scrollToItem(anchorIndex)
    }
    LaunchedEffect(listState) {
        val seen = mutableSetOf<String>()
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String } }
            .collect { keys ->
                keys.filter { seen.add(it) }.forEach { action("visible", it) }
            }
    }
    Column(
        modifier.fillMaxSize()
            .background(style.background)
            .then(threadTestTags()),
    ) {
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThreadIconButton("back", screen.backLabel, 24, 36, style.muted) {
                onAction("back", "")
            }
            ThreadTextLabel(
                screen.title,
                size = 17,
                weight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
                    .padding(start = 10.dp, end = if (centerThreadHeaderTitle) 10.dp else 0.dp),
                maxLines = 2,
                centered = centerThreadHeaderTitle,
            )
            ThreadIconButton("options", screen.optionsLabel, 18, 36, style.muted) {
                showOptions = true
                onAction("options", "")
            }
        }
        ThreadDivider()
        if (screen.errorTitle.isNotEmpty()) {
            ThreadErrorView(screen) { onAction("retry", "") }
        } else {
            Box(Modifier.weight(1f)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(
                        bottom = maxOf(
                            screen.anchorSpace,
                            if (screen.showReplyPrompt) 52 else 0,
                        ).dp,
                    ),
                ) {
                    items(screen.rows, key = { it.key }) { row ->
                        if (row.kind == "post") {
                            ThreadPostView(
                                post = row,
                                tree = screen.tree,
                                showLabel = screen.showLabel,
                                hideLabel = screen.hideLabel,
                                closeLabel = screen.closeLabel,
                                imageLabel = screen.imageLabel,
                                altLabel = screen.altLabel,
                                showMoreLabel = screen.showMoreLabel,
                                onAction = onAction,
                            )
                        } else {
                            ThreadPlaceholder(row, onAction)
                        }
                    }
                }
                if (screen.showReplyPrompt) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0.15f to Color.Transparent,
                                    0.4f to style.background,
                                ),
                            )
                            .padding(start = 8.dp, end = 8.dp, bottom = 2.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(42.dp)
                                .background(style.surface, CircleShape)
                                .border(0.5.dp, style.border, CircleShape)
                                .clickable(role = Role.Button) { onAction("compose", "") }
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ThreadAvatar(screen.replyAvatar, "", 24)
                            ThreadTextLabel(screen.replyLabel, 15, style.muted)
                        }
                    }
                }
            }
        }
    }
    if (showOptions) {
        ThreadActionSheet(
            items = screen.options,
            onClose = { showOptions = false },
            onSelect = { item -> showOptions = false; onAction(item.id, "") },
        )
    }
    if (screen.menuKey.isNotEmpty() && screen.activeMenu.isNotEmpty()) {
        ThreadActionSheet(
            items = screen.activeMenu,
            onClose = { onAction("closeMenu", screen.menuKey) },
            onSelect = { item -> onAction(item.id, screen.menuKey) },
        )
    }
    screen.confirmation?.let { confirmation ->
        ThreadConfirmationDialog(
            confirmation = confirmation,
            onCancel = { onAction("cancelConfirmation", "") },
            onConfirm = { onAction("confirm", "") },
        )
    }
}

@Composable
private fun ThreadErrorView(screen: ThreadScreen, onRetry: () -> Unit) {
    val style = LocalThreadStyle.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ThreadTextLabel(screen.errorTitle, 17, weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        ThreadTextLabel(screen.errorMessage, 14, style.muted, centered = true)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.background(style.foreground, CircleShape)
                .clickable(role = Role.Button, onClick = onRetry).padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThreadTextLabel(screen.retryLabel, 14, style.background)
            ThreadIcon("retry", style.background, 15)
        }
    }
}

@Composable
private fun ThreadActionSheet(
    items: List<ThreadAction>,
    onClose: () -> Unit,
    onSelect: (ThreadAction) -> Unit,
) {
    val style = LocalThreadStyle.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Spacer(Modifier.fillMaxSize().clickable(onClick = onClose))
            Column(
                Modifier.fillMaxWidth()
                    .background(style.background, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .padding(horizontal = 12.dp)
                    .padding(top = 8.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.size(34.dp, 4.dp).background(style.border, CircleShape))
                Spacer(Modifier.height(8.dp))
                Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                    items.forEach { item ->
                        if (item.id.isEmpty()) {
                            ThreadTextLabel(
                                item.label, 14, style.muted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            )
                        } else {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 45.dp)
                                    .semantics { contentDescription = item.label }
                                    .clickable(enabled = !item.disabled, role = Role.Button) { onSelect(item) }
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ThreadTextLabel(
                                    item.label,
                                    16,
                                    if (item.destructive) style.negative else style.foreground,
                                    modifier = Modifier.weight(1f),
                                )
                                if (item.selected) {
                                    ThreadTextLabel("✓", 18, style.primary)
                                } else if (item.icon.isNotEmpty()) {
                                    ThreadIcon(item.icon, style.muted, 18)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun ThreadConfirmationDialog(
    confirmation: ThreadConfirmation,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val style = LocalThreadStyle.current
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier.fillMaxWidth().background(style.background, RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThreadTextLabel(confirmation.title, 19, weight = FontWeight.SemiBold)
            ThreadTextLabel(confirmation.description, 15, style.muted)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ThreadTextLabel(
                    confirmation.cancelLabel, 15, style.muted, FontWeight.SemiBold,
                    Modifier.clickable(role = Role.Button, onClick = onCancel)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
                ThreadTextLabel(
                    confirmation.confirmLabel, 15, Color.White, FontWeight.SemiBold,
                    Modifier.background(
                        if (confirmation.destructive) style.negative else style.primary,
                        CircleShape,
                    ).clickable(role = Role.Button, onClick = onConfirm)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
    }
}

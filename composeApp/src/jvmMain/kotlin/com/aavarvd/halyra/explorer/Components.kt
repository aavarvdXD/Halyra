@file:OptIn(ExperimentalFoundationApi::class)

package com.aavarvd.halyra.explorer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.aavarvd.explorer.ConfirmSpec
import com.aavarvd.explorer.MenuItemSpec
import com.aavarvd.explorer.MenuSpec
import kotlin.math.max

@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Theme.text,
    size: TextUnit = 13.sp,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
) {
     BasicText(
         text,
         modifier,
         style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = align),
         overflow = TextOverflow.Ellipsis,
         maxLines = maxLines,
     )
}

@Composable
fun Ico(icon: ImageVector, tint: Color = Theme.textDim, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Image(
        imageVector = icon,
        contentDescription = null,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint)
    )
}

@Composable
fun Modifier.plainClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        enabled = enabled,
        onClick = onClick,
        indication = null
    )

@Composable
fun Tip(text: String) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        Modifier
            .shadow(6.dp, shape)
            .background(Theme.panel, shape)
            .border(1.dp, Theme.border, shape = shape)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) { Txt(text, size = 12.sp) }
}

@Composable
fun ToolButton(
    icon: ImageVector,
    tip: String,
    enabled: Boolean = true,
    active: Boolean = false,
    box: Dp = 30.dp,
    iconSize: Dp = 18.dp,
    onClick: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    TooltipArea(
        tooltip = { Tip(tip) },
        delayMillis = 500,
        tooltipPlacement = TooltipPlacement.CursorPoint(offset = DpOffset(0.dp, 18.dp))
    ) {
        Box(
            Modifier
                .size(box)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    when {
                        active -> Theme.selection
                        hovered && enabled -> Theme.hoverStrong
                        else -> Color.Transparent
                    }
                )
                .hoverable(src)
                .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
                .pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center
        ) {
            val tint = when {
                !enabled -> Theme.textFaint
                active -> Theme.accentText
                else -> Theme.text
            }
            Ico(icon, tint, size = iconSize)
        }
    }
}

fun scrollBarStyle() = ScrollbarStyle(
    minimalHeight = 24.dp,
    thickness = 8.dp,
    shape = RoundedCornerShape(4.dp),
    hoverDurationMillis = 300,
    unhoverColor = Theme.scrollIdle,
    hoverColor = Theme.scrollHover,
)

@Composable
private fun MenuRow(item: MenuItemSpec, onDismiss: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val tint = when {
        !item.enabled -> Theme.textFaint
        item.danger -> Theme.danger
        else -> Theme.text
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (hovered && item.enabled) Theme.hoverStrong else Color.Transparent)
            .hoverable(src)
            .plainClickable(enabled = item.enabled) {
                onDismiss()
                item.action()
            }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.icon != null) Ico(item.icon, tint, 16.dp) else Spacer(Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Txt(item.label, Modifier.weight(1f), color = tint)
        if (item.shortcut.isNotEmpty()) Txt(item.shortcut, color = Theme.textFaint, size = 11.sp)
    }
}

@Composable
fun MenuPopup(spec: MenuSpec, onDismiss: () -> Unit) {
    val provider = remember(spec.at) {
        object: PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset = IntOffset(
                spec.at.x.coerceIn(0, max(0, windowSize.width - popupContentSize.width)),
                spec.at.y.coerceIn(0, max(0, windowSize.height - popupContentSize.height))
            )
        }
    }
    val shape = RoundedCornerShape(8.dp)
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            Modifier
                .width(250.dp)
                .shadow(12.dp, shape)
                .background(Theme.panel, shape)
                .border(1.dp, Theme.border, shape = shape)
                .padding(4.dp)
        ) {
            spec.items.forEach { item ->
                if (item == null)
                    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(Theme.border))
                else
                    MenuRow(item, onDismiss)
            }
        }
    }
}

@Composable
fun ConfirmDialog(spec: ConfirmSpec, onClose: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .fillMaxSize()
            .background(Theme.scrim)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(400.dp)
                .shadow(24.dp, shape)
                .background(Theme.panel, shape)
                .border(1.dp, Theme.border, shape)
                .padding(20.dp),
        ) {
            Txt(spec.title, size = 15.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Txt(spec.body, color = Theme.textDim, maxLines = 4)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                DialogButton("Cancel", primary = false, danger = false) { onClose() }
                Spacer(Modifier.width(8.dp))
                DialogButton(spec.confirmLabel, primary = true, danger = true) {
                    onClose()
                    spec.onConfirm()
                }
            }
        }
    }
}

@Composable
private fun DialogButton(label: String, primary: Boolean, danger: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val base = when {
        primary && danger -> Theme.danger
        primary -> Theme.accent
        else -> Theme.hoverStrong
    }
    Box(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (hovered) base.copy(alpha = 0.85f) else base)
            .hoverable(src)
            .pointerHoverIcon(PointerIcon.Hand)
            .plainClickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, color = if (primary) Color.White else Theme.text, weight = FontWeight.Medium)
    }
}
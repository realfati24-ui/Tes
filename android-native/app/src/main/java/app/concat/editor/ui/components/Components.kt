// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.components

import androidx.compose.foundation.background
import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.concat.editor.ui.icons.VexIcons
import app.concat.editor.ui.theme.VexColors
import app.concat.editor.ui.theme.VexType
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing

/** One of the desktop's glyphs, tinted. */
@Composable
fun VexIcon(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = VexColors.fg, size: Dp = 22.dp, label: String? = null) {
    Icon(icon, contentDescription = label, tint = tint, modifier = modifier.size(size))
}

/** A round icon button: 40dp to touch, the glyph at 22. */
@Composable
fun IconAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = VexColors.fg,
    size: Dp = 22.dp,
    box: Dp = 40.dp,
) {
    Box(
        modifier
            .size(box)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) { VexIcon(icon, tint = tint, size = size, label = label) }
}

/** The primary action: solid lime, dark ink. */
@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 40.dp,
) {
    Row(
        modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(if (enabled) app.concat.editor.ui.theme.VexRedButton else androidx.compose.ui.graphics.SolidColor(VexColors.raised))
            .border(1.dp, if (enabled) Color.White.copy(alpha = 0.3f) else Color.Transparent, RoundedCornerShape(height / 2))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val ink = if (enabled) VexColors.onAccent else VexColors.fgDim
        if (icon != null) {
            VexIcon(icon, tint = ink, size = 18.dp)
            Spacer(Modifier.width(Spacing.xs + 2.dp))
        }
        Text(text, style = VexType.label.copy(fontSize = 14.sp), color = ink, maxLines = 1)
    }
}

/** A quiet action: raised surface, light text. */
@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, height: Dp = 40.dp) {
    Row(
        modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(VexColors.raised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg)
            .alpha(if (enabled) 1f else 0.4f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            VexIcon(icon, tint = VexColors.fg, size = 18.dp)
            Spacer(Modifier.width(Spacing.xs + 2.dp))
        }
        Text(text, style = VexType.label.copy(fontSize = 14.sp), color = VexColors.fg, maxLines = 1)
    }
}

/** A choice among a few: lime outline and text when picked. */
@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .height(32.dp)
            .clip(shape)
            .background(if (selected) VexColors.accentSoft else VexColors.raised)
            .border(1.dp, if (selected) VexColors.accent else Color.Transparent, shape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp)
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = VexType.label, color = if (selected) VexColors.accent else VexColors.fg, maxLines = 1)
    }
}

/** A labelled slider with its value on the right, lime on a dark rail. */
@Composable
fun ValueSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    describe: (Float) -> String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onDone: () -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = VexType.label, color = VexColors.fgMuted, modifier = Modifier.weight(1f))
            Text(describe(value), style = VexType.timecode, color = VexColors.accent)
        }
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = VexColors.fgHot,
                activeTrackColor = VexColors.accent,
                inactiveTrackColor = VexColors.fieldActive,
                activeTickColor = VexColors.onAccent,
                inactiveTickColor = VexColors.fgDim,
            ),
            modifier = Modifier.height(36.dp),
        )
    }
}

/**
 * A tool's options: a panel over the bottom of the timeline,
 * above the toolbar, so the preview stays in sight. A title row with a
 * close mark and (when it confirms) a check; the body scrolls when tall.
 */
@Composable
fun ToolPanel(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onConfirm: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    scroll: Boolean = true,
    padding: PaddingValues = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = Radii.xl, topEnd = Radii.xl))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xF21C0E10), Color(0xF20A0506))))
            .border(1.dp, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x80FF3B4A), Color(0x10FF3B4A))), RoundedCornerShape(topStart = Radii.xl, topEnd = Radii.xl))
            // Taps on the panel stay on the panel, never reaching the timeline below.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(VexColors.lineStrong))
        }
        Row(
            Modifier.fillMaxWidth().height(44.dp).padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction(VexIcons.Close, stringResource(R.string.voiceover_close), onClose, size = 20.dp)
            Text(
                title,
                style = VexType.heading,
                color = VexColors.fg,
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.xs),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            actions()
            if (onConfirm != null) {
                Box(
                    Modifier.padding(end = Spacing.xs).size(34.dp).clip(CircleShape).background(app.concat.editor.ui.theme.VexRedButton)
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.phoneCommon_done), onClick = onConfirm),
                    contentAlignment = Alignment.Center,
                ) { VexIcon(VexIcons.Check, tint = Color.White, size = 20.dp, label = stringResource(R.string.phoneCommon_done)) }
            }
        }
        // Weighted, so a body taller than the room left scrolls (or clips)
        // inside it rather than pushing the header out.
        val body = Modifier.weight(1f, fill = false).fillMaxWidth().padding(padding)
        Column(
            if (scroll) body.verticalScroll(rememberScrollState()) else body,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            content()
            Spacer(Modifier.height(Spacing.sm))
        }
    }
}

/** One tool of the bottom toolbar: the glyph over its 11sp label. */
@Composable
fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    width: Dp = 64.dp,
) {
    Column(
        modifier
            .widthIn(min = width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(Radii.md))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = VexColors.accent),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else 0.35f)
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        VexIcon(icon, tint = if (active) VexColors.accent else VexColors.fg, size = 24.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = VexType.caption,
            color = if (active) VexColors.accent else VexColors.fgMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A small label in the panels: what the next control is. */
@Composable
fun PanelLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, style = VexType.label, color = VexColors.fgMuted, modifier = modifier)

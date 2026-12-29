package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeId
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.FuchsiaGlow
import com.example.ui.theme.LocalMyTubePalette
import com.example.ui.theme.PurpleGlow
import com.example.ui.theme.RoseBright

@Composable
fun MyTubeAtmosphereBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalMyTubePalette.current
    val infiniteTransition = rememberInfiniteTransition(label = "liquidOrbs")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbDrift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.linearGradient(colors = palette.bgGradient))
    ) {
        if (palette.themeId == ThemeId.LIQUID_GLASS) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val offsetShift = drift * 40f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(CyanGlow.copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(w * 0.16f + offsetShift, h * 0.18f - offsetShift * 0.6f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.16f + offsetShift, h * 0.18f - offsetShift * 0.6f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(PurpleGlow.copy(alpha = 0.32f), Color.Transparent),
                        center = Offset(w * 0.85f - offsetShift, h * 0.25f + offsetShift * 0.5f),
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = Offset(w * 0.85f - offsetShift, h * 0.25f + offsetShift * 0.5f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(RoseBright.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(w * 0.5f + offsetShift * 0.5f, h * 0.85f - offsetShift),
                        radius = w * 0.7f
                    ),
                    radius = w * 0.7f,
                    center = Offset(w * 0.5f + offsetShift * 0.5f, h * 0.85f - offsetShift)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(FuchsiaGlow.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.82f),
                        radius = w * 0.55f
                    ),
                    radius = w * 0.55f,
                    center = Offset(w * 0.88f, h * 0.82f)
                )
            }
        }
        content()
    }
}

@Composable
fun MyTubeCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalMyTubePalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (palette.themeId == ThemeId.LIQUID_GLASS) {
        Brush.verticalGradient(
            colors = listOf(palette.cardHighlightTop, palette.cardBorder)
        )
    } else {
        SolidColor(palette.cardBorder)
    }

    Surface(
        modifier = modifier.border(BorderStroke(1.dp, borderBrush), shape),
        shape = shape,
        color = palette.cardBg,
        contentColor = palette.textPrimary,
        shadowElevation = if (palette.isLight) 2.dp else 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun MyTubeAccentButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalMyTubePalette.current
    val border = if (palette.accentBorder != Color.Transparent) {
        BorderStroke(1.dp, palette.accentBorder)
    } else null

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.accentBg,
            contentColor = palette.accentOnBg,
            disabledContainerColor = palette.accentBg.copy(alpha = 0.5f),
            disabledContentColor = palette.accentOnBg.copy(alpha = 0.6f)
        ),
        border = border,
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun MyTubeOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalMyTubePalette.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.cardBorder),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun MyTubeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {}
) {
    val palette = LocalMyTubePalette.current
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(palette.inputBg)
            .border(1.dp, palette.inputBorder, shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(8.dp))
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                cursorBrush = SolidColor(RoseBright),
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                keyboardActions = KeyboardActions(
                    onDone = { onImeAction() },
                    onSearch = { onImeAction() },
                    onGo = { onImeAction() }
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun MyTubeChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color? = null,
    selectedContentColor: Color? = null
) {
    val palette = LocalMyTubePalette.current
    val bg = if (selected) selectedContainerColor ?: palette.accentBg else Color.Transparent
    val fg = if (selected) selectedContentColor ?: palette.accentOnBg else palette.textMuted
    val borderColor = if (selected) {
        if (palette.accentBorder != Color.Transparent) palette.accentBorder else bg
    } else {
        palette.cardBorder
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1
            )
        }
    }
}

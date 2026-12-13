package org.airbridge.tws.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import org.airbridge.tws.R

@Composable
fun OneUiPageHeader(title: String, modifier: Modifier = Modifier) {
    val palette = LocalAirBudsPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = palette.textMain,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 10.dp),
        )
        HorizontalDivider(thickness = 1.dp, color = palette.divider)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun OneUiSectionHeader(title: String, modifier: Modifier = Modifier) {
    val palette = LocalAirBudsPalette.current
    Text(
        text = title,
        color = palette.textDim,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp),
    )
}

@Composable
fun OneUiCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        shape = OneUiShapes.Card,
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun OneUiTileRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

enum class TileVariant {
    TOGGLE,
    ACTION,
    DESTRUCTIVE,
}

@Composable
fun OneUiGridTile(
    title: String,
    @DrawableRes iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleAccent: Color? = null,
    activeTint: Color? = null,
    minHeight: Dp = 80.dp,
    horizontalLayout: Boolean = false,
    variant: TileVariant = TileVariant.TOGGLE,
    tag: String = title,
) {
    val palette = LocalAirBudsPalette.current
    val targetTint = when (variant) {
        TileVariant.DESTRUCTIVE -> palette.destructive
        TileVariant.ACTION -> activeTint ?: palette.primary
        TileVariant.TOGGLE -> activeTint ?: palette.primary
    }
    val targetBg = when (variant) {
        TileVariant.DESTRUCTIVE -> palette.cardInner
        TileVariant.ACTION -> if (selected) palette.primaryLight else palette.cardInner
        TileVariant.TOGGLE -> if (selected) palette.primaryLight else palette.cardInner
    }
    val targetBorder = when (variant) {
        TileVariant.DESTRUCTIVE -> palette.cardBorder
        TileVariant.ACTION -> if (selected) targetTint else palette.cardBorder
        TileVariant.TOGGLE -> if (selected) targetTint else palette.cardBorder
    }
    val targetIcon = when (variant) {
        TileVariant.DESTRUCTIVE -> palette.destructive
        TileVariant.ACTION -> targetTint
        TileVariant.TOGGLE -> if (selected) targetTint else palette.textDim
    }
    val targetTitle = when (variant) {
        TileVariant.DESTRUCTIVE -> palette.destructive
        TileVariant.ACTION -> if (selected) targetTint else palette.textMain
        TileVariant.TOGGLE -> if (selected) targetTint else palette.textMain
    }

    val bgColor by animateColorAsState(targetBg, tween(180), label = "tileBg")
    val borderColor by animateColorAsState(targetBorder, tween(180), label = "tileBorder")
    val iconColor by animateColorAsState(targetIcon, tween(180), label = "tileIcon")
    val textColor by animateColorAsState(targetTitle, tween(180), label = "tileText")

    val shape = OneUiShapes.Tile
    val isActiveVisual = variant == TileVariant.TOGGLE && selected
    Box(
        modifier = modifier
            .fillMaxHeight()
            .defaultMinSize(minHeight = minHeight)
            .clip(shape)
            .background(bgColor, shape)
            .border(if (isActiveVisual || (variant == TileVariant.ACTION && selected)) 1.5.dp else 1.dp, borderColor, shape)
            .semantics {
                if (variant == TileVariant.TOGGLE) {
                    this.selected = selected
                    this.stateDescription = if (selected) "On" else "Off"
                }
            }
            .testTag(tag)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (horizontalLayout) 12.dp else 6.dp, vertical = 10.dp),
        contentAlignment = if (horizontalLayout) Alignment.CenterStart else Alignment.Center,
    ) {
        if (horizontalLayout) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = textColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrEmpty()) {
                        Text(
                            text = subtitle,
                            color = subtitleAccent ?: if (selected) targetTint else palette.textDim,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = title,
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        color = subtitleAccent ?: if (selected) targetTint else palette.textDim,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun OneUiSwitchRow(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null,
    titleColorOverride: Color? = null,
    subtitleColorOverride: Color? = null,
) {
    val palette = LocalAirBudsPalette.current
    val activeAccent = accentOverride ?: palette.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = accentOverride ?: if (checked) activeAccent else palette.textDim,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = titleColorOverride ?: palette.textMain,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                color = subtitleColorOverride ?: palette.textDim,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimary,
                checkedTrackColor = activeAccent,
                uncheckedThumbColor = palette.cardBg,
                uncheckedTrackColor = palette.btnUnselected,
                uncheckedBorderColor = palette.cardBorder,
            ),
        )
    }
}

@Composable
fun OneUiPickerRow(
    title: String,
    valueText: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalAirBudsPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textMain,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = valueText,
                color = palette.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = palette.textDim,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun OneUiInsetDivider(startPadding: Dp = 56.dp) {
    val palette = LocalAirBudsPalette.current
    HorizontalDivider(
        thickness = 1.dp,
        color = palette.divider,
        modifier = Modifier.padding(start = startPadding, end = 16.dp),
    )
}

@Composable
fun AirBudsBottomNav(
    selectedTab: AirBudsTab,
    onSelectTab: (AirBudsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAirBudsPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.cardBg)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = palette.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            AirBudsTab.entries.forEach { tab ->
                val active = tab == selectedTab
                val pillColor by animateColorAsState(
                    targetValue = if (active) palette.primaryLight else Color.Transparent,
                    animationSpec = tween(180),
                    label = "navPill",
                )
                val tintColor by animateColorAsState(
                    targetValue = if (active) palette.primary else palette.textDim,
                    animationSpec = tween(180),
                    label = "navTint",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .semantics {
                            this.selected = active
                            this.stateDescription = if (active) "Selected" else "Unselected"
                        }
                        .testTag("nav_${tab.label}")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) { onSelectTab(tab) }
                        .padding(vertical = 4.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(pillColor),
                    ) {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = tab.label,
                            tint = tintColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = tintColor,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private val EQ_FREQ_LABELS = listOf("62Hz", "250Hz", "1kHz", "4kHz", "8kHz", "16kHz")

@Composable
fun EqGraphCanvas(
    gains: List<Int>,
    onGainChanged: (bandIdx: Int, gainDb: Int) -> Unit,
    onGainChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAirBudsPalette.current
    var activeBand by remember { mutableIntStateOf(-1) }
    val currentOnGainChanged by rememberUpdatedState(onGainChanged)
    val currentOnGainFinished by rememberUpdatedState(onGainChangeFinished)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .pointerInput(Unit) {
                val leftPad = 24.dp.toPx()
                val rightPad = 20.dp.toPx()
                val topPad = 22.dp.toPx()
                val bottomPad = 28.dp.toPx()
                val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                fun bandForX(x: Float): Int {
                    var closest = 0
                    var minDist = Float.MAX_VALUE
                    for (i in 0 until 6) {
                        val bx = leftPad + i * (usableW / 5f)
                        val d = abs(x - bx)
                        if (d < minDist) {
                            minDist = d
                            closest = i
                        }
                    }
                    return closest
                }

                fun dbForY(y: Float): Int {
                    val ratio = ((y - topPad) / usableH).coerceIn(0f, 1f)
                    return (6f - ratio * 12f).roundToInt().coerceIn(-6, 6)
                }

                detectTapGestures { offset ->
                    val band = bandForX(offset.x)
                    val db = dbForY(offset.y)
                    activeBand = band
                    currentOnGainChanged(band, db)
                    currentOnGainFinished()
                    activeBand = -1
                }
            }
            .pointerInput(Unit) {
                val leftPad = 24.dp.toPx()
                val rightPad = 20.dp.toPx()
                val topPad = 22.dp.toPx()
                val bottomPad = 28.dp.toPx()
                val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                fun bandForX(x: Float): Int {
                    var closest = 0
                    var minDist = Float.MAX_VALUE
                    for (i in 0 until 6) {
                        val bx = leftPad + i * (usableW / 5f)
                        val d = abs(x - bx)
                        if (d < minDist) {
                            minDist = d
                            closest = i
                        }
                    }
                    return closest
                }

                fun dbForY(y: Float): Int {
                    val ratio = ((y - topPad) / usableH).coerceIn(0f, 1f)
                    return (6f - ratio * 12f).roundToInt().coerceIn(-6, 6)
                }

                detectDragGestures(
                    onDragStart = { start ->
                        val band = bandForX(start.x)
                        activeBand = band
                        currentOnGainChanged(band, dbForY(start.y))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        if (activeBand in 0..5) {
                            currentOnGainChanged(activeBand, dbForY(change.position.y))
                        }
                    },
                    onDragEnd = {
                        activeBand = -1
                        currentOnGainFinished()
                    },
                    onDragCancel = {
                        activeBand = -1
                        currentOnGainFinished()
                    },
                )
            },
    ) {
        val leftPad = 24.dp.toPx()
        val rightPad = 20.dp.toPx()
        val topPad = 22.dp.toPx()
        val bottomPad = 28.dp.toPx()
        val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val zeroY = topPad + usableH / 2f

        // 0 dB center line
        drawLine(
            color = palette.cardBorder,
            start = Offset(leftPad, zeroY),
            end = Offset(size.width - rightPad, zeroY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )

        val points = (0 until 6).map { i ->
            val x = leftPad + i * (usableW / 5f)
            val db = gains.getOrElse(i) { 0 }.coerceIn(-6, 6)
            val y = topPad + ((6f - db) / 12f) * usableH
            Offset(x, y)
        }

        // Vertical guide lines
        points.forEach { pt ->
            drawLine(
                color = palette.divider,
                start = Offset(pt.x, topPad),
                end = Offset(pt.x, topPad + usableH),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // Smooth cubic path
        val curvePath = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, topPad + usableH)
            lineTo(points.first().x, topPad + usableH)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(palette.primary.copy(alpha = 0.28f), Color.Transparent),
                startY = topPad,
                endY = topPad + usableH,
            ),
        )
        drawPath(
            path = curvePath,
            color = palette.primary,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )

        val labelPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = 10.sp.toPx()
            textAlign = android.graphics.Paint.Align.CENTER
            color = palette.textDim.toArgb()
        }
        val dbPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = 10.sp.toPx()
            textAlign = android.graphics.Paint.Align.CENTER
            color = palette.primary.toArgb()
            isFakeBoldText = true
        }

        points.forEachIndexed { idx, pt ->
            val isDragging = idx == activeBand
            drawCircle(
                color = palette.cardBg,
                radius = if (isDragging) 9.dp.toPx() else 6.5.dp.toPx(),
                center = pt,
            )
            drawCircle(
                color = palette.primary,
                radius = if (isDragging) 9.dp.toPx() else 6.5.dp.toPx(),
                center = pt,
                style = Stroke(width = 2.5.dp.toPx()),
            )
            val db = gains.getOrElse(idx) { 0 }
            val dbStr = if (db > 0) "+$db" else "$db"
            drawContext.canvas.nativeCanvas.drawText(
                dbStr,
                pt.x,
                pt.y - 12.dp.toPx(),
                dbPaint,
            )
            drawContext.canvas.nativeCanvas.drawText(
                EQ_FREQ_LABELS[idx],
                pt.x,
                size.height - 6.dp.toPx(),
                labelPaint,
            )
        }
    }
}

package org.airbridge.tws.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import org.airbridge.tws.R

object OneUiShapes {
    val Card = RoundedCornerShape(24.dp)
    val Tile = RoundedCornerShape(14.dp)
    val Chip = RoundedCornerShape(999.dp)
}

@Immutable
data class AirBudsPalette(
    val bg: Color,
    val cardBg: Color,
    val cardInner: Color,
    val cardBorder: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryLight: Color,
    val destructive: Color,
    val textMain: Color,
    val textDim: Color,
    val textSub: Color,
    val btnUnselected: Color,
    val success: Color,
    val info: Color,
    val warning: Color,
    val offline: Color,
    val divider: Color,
    val isDark: Boolean,
)

val LocalAirBudsPalette = staticCompositionLocalOf<AirBudsPalette> {
    error("AirBudsPalette not provided")
}

@Composable
fun AirBudsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = AirBudsPalette(
        bg = colorResource(R.color.bg_dark),
        cardBg = colorResource(R.color.card_bg),
        cardInner = colorResource(R.color.card_inner),
        cardBorder = colorResource(R.color.card_border),
        primary = colorResource(R.color.primary),
        onPrimary = colorResource(R.color.on_primary),
        primaryLight = colorResource(R.color.primary_light),
        destructive = colorResource(R.color.destructive),
        textMain = colorResource(R.color.text_main),
        textDim = colorResource(R.color.text_dim),
        textSub = colorResource(R.color.text_sub),
        btnUnselected = colorResource(R.color.btn_unselected),
        success = colorResource(R.color.success),
        info = colorResource(R.color.info),
        warning = colorResource(R.color.warning),
        offline = colorResource(R.color.offline),
        divider = colorResource(R.color.divider),
        isDark = darkTheme,
    )

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryLight,
            onPrimaryContainer = palette.primary,
            background = palette.bg,
            onBackground = palette.textMain,
            surface = palette.cardBg,
            onSurface = palette.textMain,
            surfaceVariant = palette.cardInner,
            onSurfaceVariant = palette.textDim,
            outline = palette.cardBorder,
            outlineVariant = palette.divider,
            error = palette.destructive,
            onError = palette.onPrimary,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryLight,
            onPrimaryContainer = palette.primary,
            background = palette.bg,
            onBackground = palette.textMain,
            surface = palette.cardBg,
            onSurface = palette.textMain,
            surfaceVariant = palette.cardInner,
            onSurfaceVariant = palette.textDim,
            outline = palette.cardBorder,
            outlineVariant = palette.divider,
            error = palette.destructive,
            onError = palette.onPrimary,
        )
    }

    CompositionLocalProvider(LocalAirBudsPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}

package org.airbridge.tws.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import org.airbridge.tws.R

private val EqBandsSaver = listSaver<List<Int>, Int>(
    save = { it },
    restore = { it.take(6).let { restored -> if (restored.size == 6) restored else listOf(0, 0, 0, 0, 0, 0) } },
)

@Composable
fun SoundScreen(
    state: AirBudsUiState,
    onOpenAncLevel: () -> Unit,
    onToggleWindNoise: (Boolean) -> Unit,
    onToggleVocalEnhance: (Boolean) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onApplyCustomEq: (List<Int>) -> Unit,
    onResetCustomEq: () -> Unit,
    onToggleSpatialAudio: (Boolean) -> Unit,
    onToggleHiRes: (Boolean) -> Unit,
    onToggleDynamicBass: (Boolean) -> Unit,
    onDynamicBassLevel: (Int) -> Unit,
    onToggleVolBoost: (Boolean) -> Unit,
    onOpenGoldenHearingTest: () -> Unit,
    onToggleGoldenSound: (Boolean) -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    var draftBands by rememberSaveable(stateSaver = EqBandsSaver) {
        mutableStateOf(state.eqBands)
    }
    LaunchedEffect(state.eqBands) {
        draftBands = state.eqBands
    }

    var bassSliderValue by rememberSaveable { mutableFloatStateOf(state.dynamicBassLevel.toFloat()) }
    LaunchedEffect(state.dynamicBassLevel) {
        bassSliderValue = state.dynamicBassLevel.toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        OneUiPageHeader("Sound & EQ")

        // Noise control tuning (1x3 horizontal tiles)
        OneUiSectionHeader("Noise control tuning")
        OneUiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OneUiGridTile(
                    title = "ANC Level",
                    subtitle = formatAncLevelName(state.ancLevel),
                    subtitleAccent = palette.primary,
                    iconRes = R.drawable.ic_anc_level,
                    selected = false,
                    onClick = onOpenAncLevel,
                    minHeight = 82.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Wind Noise",
                    subtitle = "Outdoors",
                    iconRes = R.drawable.ic_wind_noise,
                    selected = state.windNoiseReduction,
                    onClick = { onToggleWindNoise(!state.windNoiseReduction) },
                    minHeight = 82.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Voices",
                    subtitle = "Transparency",
                    iconRes = R.drawable.ic_vocal_enhance,
                    selected = state.vocalEnhancement,
                    onClick = { onToggleVocalEnhance(!state.vocalEnhancement) },
                    minHeight = 82.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Equalizer (2x2 tiles + Custom expandable curve)
        OneUiSectionHeader("Equalizer presets")
        OneUiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OneUiGridTile(
                    title = "Serenade",
                    subtitle = "Vocals",
                    iconRes = R.drawable.ic_eq_serenade,
                    selected = state.eqPreset == 2,
                    onClick = { onSelectEqPreset(2) },
                    minHeight = 68.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Original",
                    subtitle = "Balanced",
                    iconRes = R.drawable.ic_eq_original,
                    selected = state.eqPreset == 0,
                    onClick = { onSelectEqPreset(0) },
                    minHeight = 68.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OneUiGridTile(
                    title = "Clear Bass",
                    subtitle = "Punchy",
                    iconRes = R.drawable.ic_eq_clear_bass,
                    selected = state.eqPreset == 3,
                    onClick = { onSelectEqPreset(3) },
                    minHeight = 68.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Deep Bass",
                    subtitle = "Subwoofer",
                    iconRes = R.drawable.ic_eq_deep_bass,
                    selected = state.eqPreset == 1,
                    onClick = { onSelectEqPreset(1) },
                    minHeight = 68.dp,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            val customSelected = state.eqPreset == 4
            val customShape = RoundedCornerShape(14.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clip(customShape)
                    .background(if (customSelected) palette.primaryLight else palette.cardInner, customShape)
                    .border(
                        width = if (customSelected) 1.5.dp else 1.dp,
                        color = if (customSelected) palette.primary else palette.cardBorder,
                        shape = customShape,
                    )
                    .clickable(role = Role.Button) { onSelectEqPreset(4) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_eq_custom),
                    contentDescription = null,
                    tint = if (customSelected) palette.primary else palette.textDim,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom Equalizer",
                        color = if (customSelected) palette.primary else palette.textMain,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Drag 6 frequency bands (-6 to +6 dB)",
                        color = palette.textDim,
                        fontSize = 11.sp,
                    )
                }
                Icon(
                    painter = painterResource(
                        if (customSelected) R.drawable.ic_radio_checked else R.drawable.ic_radio_unchecked,
                    ),
                    contentDescription = null,
                    tint = if (customSelected) palette.primary else palette.textDim,
                    modifier = Modifier.size(20.dp),
                )
            }

            AnimatedVisibility(visible = customSelected) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    EqGraphCanvas(
                        gains = draftBands,
                        onGainChanged = { idx, db ->
                            draftBands = draftBands.toMutableList().also { it[idx] = db }
                        },
                        onGainChangeFinished = {
                            onApplyCustomEq(draftBands)
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftBands = listOf(0, 0, 0, 0, 0, 0)
                                onResetCustomEq()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Reset Flat", color = palette.textMain, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onApplyCustomEq(draftBands) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Apply Curve", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Audio enhancements (2x2 tiles + Dynamic Bass slider + Golden Sound row)
        OneUiSectionHeader("Audio enhancements")
        OneUiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OneUiGridTile(
                    title = "Spatial Audio",
                    subtitle = if (state.spatialAudio) "Active • Fixed 360°" else "360° surround",
                    iconRes = R.drawable.ic_spatial_audio,
                    selected = state.spatialAudio,
                    onClick = { onToggleSpatialAudio(!state.spatialAudio) },
                    minHeight = 76.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "High-res LHDC",
                    subtitle = "96kHz audio",
                    iconRes = R.drawable.ic_hires_audio,
                    selected = state.hiResAudio,
                    onClick = { onToggleHiRes(!state.hiResAudio) },
                    minHeight = 76.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OneUiGridTile(
                    title = "Dynamic Bass",
                    subtitle = if (state.dynamicBass) "Level ${bassSliderValue.roundToInt()}/5" else "BassWave",
                    iconRes = R.drawable.ic_dynamic_bass,
                    selected = state.dynamicBass,
                    onClick = { onToggleDynamicBass(!state.dynamicBass) },
                    minHeight = 76.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Volume Boost",
                    subtitle = "High headroom",
                    iconRes = R.drawable.ic_volume_boost,
                    selected = state.highVolumeBoost,
                    onClick = { onToggleVolBoost(!state.highVolumeBoost) },
                    minHeight = 76.dp,
                    modifier = Modifier.weight(1f),
                )
            }

            AnimatedVisibility(visible = state.dynamicBass) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardInner)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Dynamic Bass level",
                            color = palette.textMain,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${bassSliderValue.roundToInt()} / 5",
                            color = palette.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = bassSliderValue,
                        onValueChange = { bassSliderValue = it },
                        onValueChangeFinished = {
                            onDynamicBassLevel(bassSliderValue.roundToInt().coerceIn(1, 5))
                        },
                        valueRange = 1f..5f,
                        steps = 3,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.btnUnselected,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.divider),
            )
            Spacer(Modifier.height(6.dp))

            // Golden Sound row (Calibrate button + Switch)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable(role = Role.Button, onClick = onOpenGoldenHearingTest)
                    .padding(vertical = 6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_golden_sound),
                    contentDescription = null,
                    tint = if (state.goldenSound) palette.primary else palette.textDim,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Golden Sound",
                        color = palette.textMain,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Ear canal & hearing compensation",
                        color = palette.textDim,
                        fontSize = 11.sp,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primaryLight)
                        .clickable(role = Role.Button, onClick = onOpenGoldenHearingTest)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Calibrate",
                        color = palette.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = state.goldenSound,
                    onCheckedChange = onToggleGoldenSound,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onPrimary,
                        checkedTrackColor = palette.primary,
                        uncheckedThumbColor = palette.cardBg,
                        uncheckedTrackColor = palette.btnUnselected,
                        uncheckedBorderColor = palette.cardBorder,
                    ),
                )
            }
        }
    }
}

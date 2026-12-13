package org.airbridge.tws.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.airbridge.tws.R

@Composable
fun GesturesScreen(
    state: AirBudsUiState,
    onPickGesture: (ear: Int, action: Int, title: String) -> Unit,
    onToggleCycleBit: (bit: Int) -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    var selectedEar by rememberSaveable { mutableIntStateOf(1) } // 1 = Left, 2 = Right

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        OneUiPageHeader("Gestures")

        AnimatedVisibility(visible = !state.gesturesUnlocked) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(OneUiShapes.Tile)
                    .background(palette.primaryLight)
                    .border(1.dp, palette.warning.copy(alpha = 0.5f), OneUiShapes.Tile)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = palette.warning,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (state.isHelmetMode) {
                        "Touch controls locked by Ride / Helmet Mode."
                    } else {
                        "Touch controls locked by Pocket Off standby."
                    },
                    color = palette.warning,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Left / Right segmented switcher + 4 gesture picker rows
        OneUiSectionHeader("Touch controls")
        OneUiCard(contentPadding = PaddingValues(vertical = 8.dp)) {
            OneUiTileRow(
                spacing = 4.dp,
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(OneUiShapes.Tile)
                    .background(palette.cardInner)
                    .padding(4.dp),
            ) {
                EarSegmentButton(
                    label = "Left earbud",
                    iconRes = R.drawable.ic_earbud_left,
                    selected = selectedEar == 1,
                    onClick = { selectedEar = 1 },
                    tag = "tab_left_earbud",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                EarSegmentButton(
                    label = "Right earbud",
                    iconRes = R.drawable.ic_earbud_right,
                    selected = selectedEar == 2,
                    onClick = { selectedEar = 2 },
                    tag = "tab_right_earbud",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }

            Spacer(Modifier.height(4.dp))

            val singleFn = if (selectedEar == 1) state.gestureLeftSingle else state.gestureRightSingle
            val doubleFn = if (selectedEar == 1) state.gestureLeftDouble else state.gestureRightDouble
            val tripleFn = if (selectedEar == 1) state.gestureLeftTriple else state.gestureRightTriple
            val holdFn = if (selectedEar == 1) state.gestureLeftHold else state.gestureRightHold

            OneUiPickerRow(
                title = "Single tap",
                valueText = gestureOptionName(singleFn),
                iconRes = R.drawable.ic_nav_gestures,
                enabled = state.gesturesUnlocked,
                onClick = { onPickGesture(selectedEar, 1, "Single tap") },
            )
            OneUiInsetDivider()
            OneUiPickerRow(
                title = "Double tap",
                valueText = gestureOptionName(doubleFn),
                iconRes = R.drawable.ic_nav_gestures,
                enabled = state.gesturesUnlocked,
                onClick = { onPickGesture(selectedEar, 2, "Double tap") },
            )
            OneUiInsetDivider()
            OneUiPickerRow(
                title = "Triple tap",
                valueText = gestureOptionName(tripleFn),
                iconRes = R.drawable.ic_nav_gestures,
                enabled = state.gesturesUnlocked,
                onClick = { onPickGesture(selectedEar, 3, "Triple tap") },
            )
            OneUiInsetDivider()
            OneUiPickerRow(
                title = "Touch & hold",
                valueText = gestureOptionName(holdFn),
                iconRes = R.drawable.ic_nav_gestures,
                enabled = state.gesturesUnlocked,
                onClick = { onPickGesture(selectedEar, 4, "Touch & hold") },
            )
        }

        // Noise control cycling (1x3 tiles)
        OneUiSectionHeader("Noise control cycling")
        OneUiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = "Modes cycled when pressing & holding either earbud:",
                color = palette.textDim,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            OneUiTileRow {
                OneUiGridTile(
                    title = "ANC",
                    iconRes = R.drawable.ic_anc_circle_noise,
                    selected = (state.ancHoldCycleMask and 0x08) != 0,
                    onClick = { onToggleCycleBit(0x08) },
                    minHeight = 76.dp,
                    tag = "cycle_anc",
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Transparency",
                    iconRes = R.drawable.ic_anc_circle_trans,
                    selected = (state.ancHoldCycleMask and 0x02) != 0,
                    onClick = { onToggleCycleBit(0x02) },
                    minHeight = 76.dp,
                    tag = "cycle_trans",
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Off",
                    iconRes = R.drawable.ic_anc_circle_off,
                    selected = (state.ancHoldCycleMask and 0x01) != 0,
                    onClick = { onToggleCycleBit(0x01) },
                    minHeight = 76.dp,
                    tag = "cycle_off",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun EarSegmentButton(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAirBudsPalette.current
    val shape = OneUiShapes.Tile
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(if (selected) palette.primaryLight else palette.cardInner, shape)
            .then(
                if (selected) Modifier.border(1.5.dp, palette.primary, shape) else Modifier,
            )
            .semantics {
                this.selected = selected
                this.stateDescription = if (selected) "Selected" else "Unselected"
            }
            .testTag(tag)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (selected) palette.primary else palette.textDim,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) palette.primary else palette.textDim,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

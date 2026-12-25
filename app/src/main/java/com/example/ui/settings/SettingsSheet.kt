package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.BackdropStyle
import com.example.domain.engine.GameSettings
import com.example.domain.engine.ThemeMode
import com.example.ui.theme.LocalPourlyColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onOpenThemePicker: () -> Unit,
    onResetProgress: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPourlyColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmReset by remember { mutableStateOf(false) }

    // Error-prevention: auto-disarm destructive reset confirmation after 4 seconds
    LaunchedEffect(confirmReset) {
        if (confirmReset) {
            delay(4000L)
            confirmReset = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary
            )

            // Appearance
            SectionHeader(stringResource(R.string.settings_appearance))

            OptionRow(
                title = stringResource(R.string.settings_theme),
                options = ThemeMode.entries.map { it.id to it.label },
                selectedId = settings.themeMode.id,
                onSelect = { id -> onUpdate { it.copy(themeMode = ThemeMode.fromId(id)) } }
            )

            OptionRow(
                title = stringResource(R.string.settings_backdrop),
                options = BackdropStyle.entries.map { it.id to it.label },
                selectedId = settings.backdropStyle.id,
                onSelect = { id -> onUpdate { it.copy(backdropStyle = BackdropStyle.fromId(id)) } }
            )

            // Dedicated Theme Studio entry showing active tube design + 8-color palette swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.elevated)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                    .testTag("open_theme_picker_button")
                    .clickable(onClick = onOpenThemePicker)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accentPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.theme_picker_open_label),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.inkPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        settings.liquidPalette.swatches.forEach { sw ->
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(sw.hex)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${settings.tubeSkin.label} · ${settings.liquidPalette.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = stringResource(R.string.theme_picker_open_action),
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            HorizontalDivider(color = colors.borderSubtle)

            // Audio & Feedback
            SectionHeader(stringResource(R.string.settings_audio_feedback))

            ToggleRow(
                title = stringResource(R.string.settings_sound),
                subtitle = null,
                checked = settings.soundEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(soundEnabled = v) } },
                tag = "toggle_sound"
            )

            ToggleRow(
                title = stringResource(R.string.settings_haptics),
                subtitle = null,
                checked = settings.hapticsEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(hapticsEnabled = v) } },
                tag = "toggle_haptics"
            )

            ToggleRow(
                title = stringResource(R.string.settings_calm_audio),
                subtitle = stringResource(R.string.settings_calm_audio_desc),
                checked = settings.relaxMode,
                onCheckedChange = { v -> onUpdate { it.copy(relaxMode = v) } },
                tag = "toggle_calm_mode"
            )

            HorizontalDivider(color = colors.borderSubtle)

            // Accessibility
            SectionHeader(stringResource(R.string.settings_accessibility))

            ToggleRow(
                title = stringResource(R.string.settings_color_symbols),
                subtitle = stringResource(R.string.settings_color_symbols_desc),
                checked = settings.colorblindMode,
                onCheckedChange = { v -> onUpdate { it.copy(colorblindMode = v) } },
                tag = "toggle_color_symbols"
            )

            ToggleRow(
                title = stringResource(R.string.settings_reduce_motion),
                subtitle = stringResource(R.string.settings_reduce_motion_desc),
                checked = settings.reducedMotion,
                onCheckedChange = { v -> onUpdate { it.copy(reducedMotion = v) } },
                tag = "toggle_reduce_motion"
            )

            HorizontalDivider(color = colors.borderSubtle)

            // Reset progress (inline 2-step confirmation with auto-cancel)
            SectionHeader(stringResource(R.string.settings_data))

            OutlinedButton(
                onClick = {
                    if (confirmReset) {
                        confirmReset = false
                        onResetProgress()
                    } else {
                        confirmReset = true
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (confirmReset) colors.danger.copy(alpha = 0.14f) else Color.Transparent,
                    contentColor = colors.danger
                ),
                border = BorderStroke(
                    width = if (confirmReset) 1.5.dp else 1.dp,
                    color = if (confirmReset) colors.danger else colors.danger.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_progress_button")
            ) {
                Text(
                    text = if (confirmReset) stringResource(R.string.settings_reset_confirm)
                    else stringResource(R.string.settings_reset_progress),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = LocalPourlyColors.current.accentPrimary
    )
}

@Composable
private fun OptionRow(
    title: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    val colors = LocalPourlyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (id, label) ->
                val selected = id == selectedId
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) colors.accentPrimary else colors.elevated)
                        .border(
                            1.dp,
                            if (selected) colors.accentPrimary else colors.borderSubtle,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(id) }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) colors.onAccentPrimary else colors.inkPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val colors = LocalPourlyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.inkPrimary
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccentPrimary,
                checkedTrackColor = colors.accentPrimary,
                uncheckedThumbColor = colors.inkSecondary,
                uncheckedTrackColor = colors.elevated,
                uncheckedBorderColor = colors.borderSubtle
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}

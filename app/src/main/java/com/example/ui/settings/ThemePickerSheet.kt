package com.example.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameSettings
import com.example.domain.engine.LiquidPalette
import com.example.domain.engine.TubeSkin
import com.example.ui.components.GlossyPillButton
import com.example.ui.components.drawGlassBottle
import com.example.ui.theme.LocalPourlyColors
import com.example.ui.theme.PoppinsFontFamily

/**
 * Interactive Theme Studio sheet allowing players to preview and customize
 * tube designs (5 handcrafted glass styles) and 8-color liquid palettes live.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPourlyColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 28.dp)
                .testTag("theme_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Sheet Title Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_picker_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "${settings.tubeSkin.label} · ${settings.liquidPalette.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

            // Live Stage Trio Preview Card
            ThemeLivePreviewCard(
                tubeSkin = settings.tubeSkin,
                liquidPalette = settings.liquidPalette,
                colorblindMode = settings.colorblindMode,
                isDark = colors.isDark,
                modifier = Modifier.padding(horizontal = 22.dp)
            )

            // Tube Design Carousel
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_tube_skin).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.accentPrimary,
                    modifier = Modifier.padding(horizontal = 22.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(TubeSkin.entries, key = { it.id }) { skin ->
                        TubeSkinPreviewCard(
                            skin = skin,
                            liquidPalette = settings.liquidPalette,
                            colorblindMode = settings.colorblindMode,
                            selected = settings.tubeSkin == skin,
                            isDark = colors.isDark,
                            onClick = { onUpdate { it.copy(tubeSkin = skin) } }
                        )
                    }
                }
            }

            // Liquid Color Palette Selector
            Column(
                modifier = Modifier.padding(horizontal = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_liquid_palette).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.accentPrimary
                )
                LiquidPalette.entries.forEach { palette ->
                    LiquidPaletteCard(
                        palette = palette,
                        selected = settings.liquidPalette == palette,
                        onClick = { onUpdate { it.copy(liquidPalette = palette) } }
                    )
                }
            }

            // Done Button
            Box(modifier = Modifier.padding(horizontal = 22.dp, vertical = 2.dp)) {
                GlossyPillButton(
                    label = stringResource(R.string.theme_picker_done),
                    icon = Icons.Rounded.Check,
                    showAdBadge = false,
                    height = 52.dp,
                    shape = RoundedCornerShape(18.dp),
                    fillWidth = true,
                    fontSize = 17.sp,
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_picker_done_button")
                )
            }
        }
    }
}

@Composable
private fun ThemeLivePreviewCard(
    tubeSkin: TubeSkin,
    liquidPalette: LiquidPalette,
    colorblindMode: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalPourlyColors.current
    val previewBg = Brush.verticalGradient(
        colors = listOf(colors.stageBg, colors.canvas, colors.stageBgBottom)
    )
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF28558A).copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(previewBg)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(22.dp))
            .padding(vertical = 16.dp, horizontal = 18.dp)
    ) {
        Text(
            text = stringResource(R.string.theme_picker_preview_label).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PoppinsFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = colors.inkSecondary.copy(alpha = 0.85f),
            modifier = Modifier.align(Alignment.TopStart)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Canvas(
                    modifier = Modifier
                        .width(42.dp)
                        .height(106.dp)
                        .graphicsLayer { rotationZ = -6f }
                ) {
                    drawGlassBottle(
                        layers = listOf(0, 2, 3, 6),
                        capacity = GameConstants.BOTTLE_CAPACITY,
                        skin = tubeSkin,
                        liquidPalette = liquidPalette,
                        isDark = isDark,
                        isSelected = false,
                        isHintSource = false,
                        isHintTarget = false,
                        isCompleted = false,
                        corkProgress = 0f,
                        completionFlash = 0f,
                        colorblindMode = colorblindMode
                    )
                }
                Canvas(
                    modifier = Modifier
                        .width(48.dp)
                        .height(124.dp)
                ) {
                    drawGlassBottle(
                        layers = listOf(4, 4, 4, 4, 4),
                        capacity = GameConstants.BOTTLE_CAPACITY,
                        skin = tubeSkin,
                        liquidPalette = liquidPalette,
                        isDark = isDark,
                        isSelected = false,
                        isHintSource = false,
                        isHintTarget = false,
                        isCompleted = true,
                        corkProgress = 1f,
                        completionFlash = 0f,
                        colorblindMode = colorblindMode
                    )
                }
                Canvas(
                    modifier = Modifier
                        .width(42.dp)
                        .height(106.dp)
                        .graphicsLayer { rotationZ = 6f }
                ) {
                    drawGlassBottle(
                        layers = listOf(1, 5, 7, 3),
                        capacity = GameConstants.BOTTLE_CAPACITY,
                        skin = tubeSkin,
                        liquidPalette = liquidPalette,
                        isDark = isDark,
                        isSelected = false,
                        isHintSource = false,
                        isHintTarget = false,
                        isCompleted = false,
                        corkProgress = 0f,
                        completionFlash = 0f,
                        colorblindMode = colorblindMode
                    )
                }
            }
            Canvas(
                modifier = Modifier
                    .width(156.dp)
                    .height(8.dp)
            ) {
                drawOval(
                    color = shadowColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height)
                )
            }
        }
    }
}

@Composable
private fun TubeSkinPreviewCard(
    skin: TubeSkin,
    liquidPalette: LiquidPalette,
    colorblindMode: Boolean,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalPourlyColors.current
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.accentPrimary else colors.borderSubtle,
        animationSpec = tween(180),
        label = "skin_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.accentPrimary.copy(alpha = 0.14f) else colors.elevated,
        animationSpec = tween(180),
        label = "skin_bg"
    )

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(90.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .semantics {
                this.selected = selected
                contentDescription = "${skin.label} tube design"
            }
            .testTag("tube_skin_${skin.id}")
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(colors.accentPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onAccentPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(34.dp)
                    .height(82.dp)
            ) {
                drawGlassBottle(
                    layers = listOf(0, 2, 7),
                    capacity = GameConstants.BOTTLE_CAPACITY,
                    skin = skin,
                    liquidPalette = liquidPalette,
                    isDark = isDark,
                    isSelected = false,
                    isHintSource = false,
                    isHintTarget = false,
                    isCompleted = false,
                    corkProgress = 0f,
                    completionFlash = 0f,
                    colorblindMode = colorblindMode
                )
            }
            Text(
                text = skin.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = PoppinsFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (selected) colors.inkPrimary else colors.inkSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiquidPaletteCard(
    palette: LiquidPalette,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalPourlyColors.current
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.accentPrimary else colors.borderSubtle,
        animationSpec = tween(180),
        label = "palette_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.accentPrimary.copy(alpha = 0.13f) else colors.elevated,
        animationSpec = tween(180),
        label = "palette_bg"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .semantics {
                this.selected = selected
                contentDescription = "${palette.label} liquid palette"
            }
            .testTag("liquid_palette_${palette.id}")
            .clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = palette.label,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = PoppinsFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.inkPrimary
                    )
                    Text(
                        text = palette.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.accentPrimary else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (selected) colors.accentPrimary else colors.borderSubtle,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.onAccentPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // All 8 glossy liquid swatches laid out cleanly
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                palette.swatches.forEach { sw ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(sw.lightHex, sw.hex, sw.deepHex)
                                )
                            )
                            .border(
                                width = 0.8.dp,
                                color = Color.White.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(8.dp)
                            )
                    ) {
                        // Crisp specular droplet sheen
                        Spacer(
                            modifier = Modifier
                                .padding(start = 4.dp, top = 3.dp)
                                .fillMaxWidth(0.55f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.36f))
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.engine.PlayerAvatar

fun avatarIcon(avatar: PlayerAvatar): ImageVector = when (avatar) {
    PlayerAvatar.COBALT_DROP -> Icons.Rounded.WaterDrop
    PlayerAvatar.CORAL_FLASK -> Icons.Rounded.Science
    PlayerAvatar.EMERALD_POTION -> Icons.Rounded.Science
    PlayerAvatar.AMBER_SPARK -> Icons.Rounded.AutoAwesome
    PlayerAvatar.VIOLET_MIST -> Icons.Rounded.Bolt
    PlayerAvatar.AQUA_PRISM -> Icons.Rounded.Diamond
    PlayerAvatar.RUBY_FLAME -> Icons.Rounded.LocalFireDepartment
    PlayerAvatar.MINT_LEAF -> Icons.Rounded.Eco
    PlayerAvatar.INDIGO_MOON -> Icons.Rounded.NightsStay
    PlayerAvatar.SUNSET_WAVE -> Icons.Rounded.Waves
    PlayerAvatar.PRISM_STAR -> Icons.Rounded.Star
    PlayerAvatar.CRYSTAL_CROWN -> Icons.Rounded.WorkspacePremium
}

@Composable
fun AvatarBadge(
    avatarId: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    selected: Boolean = false,
    borderColor: Color = Color.White.copy(alpha = 0.25f)
) {
    val avatar = PlayerAvatar.fromId(avatarId)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(avatar.gradientStart, avatar.gradientMid, avatar.gradientEnd)
                )
            )
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color.White else borderColor,
                shape = CircleShape
            )
    ) {
        Icon(
            imageVector = avatarIcon(avatar),
            contentDescription = avatar.label,
            tint = Color.White,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

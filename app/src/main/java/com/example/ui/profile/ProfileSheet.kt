package com.example.ui.profile

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.PlayerAvatar
import com.example.domain.engine.PlayerProfile
import com.example.domain.engine.PlayerProgress
import com.example.ui.components.AvatarBadge
import com.example.ui.theme.LocalPourlyColors

private val USERNAME_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9 _.-]*$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    profile: PlayerProfile,
    progress: PlayerProgress,
    onSave: (username: String, avatarId: String, serverUrl: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPourlyColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var username by remember(profile.username) { mutableStateOf(profile.username) }
    var selectedAvatarId by remember(profile.avatarId) { mutableStateOf(profile.avatarId) }
    val serverUrl by remember(profile.serverUrl) { mutableStateOf(profile.serverUrl) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AvatarBadge(avatarId = selectedAvatarId, size = 58.dp, selected = true)
                Column {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Level ${progress.currentLevel} · ${progress.totalCompleted} solved",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
            }

            // Username Field with live character counter and theme-matched colors
            OutlinedTextField(
                value = username,
                onValueChange = {
                    if (it.length <= 24) {
                        username = it
                        errorMsg = null
                    }
                },
                label = {
                    Text(
                        text = stringResource(R.string.profile_username_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                singleLine = true,
                isError = errorMsg != null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentPrimary,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedLabelColor = colors.accentPrimary,
                    unfocusedLabelColor = colors.inkSecondary,
                    focusedTextColor = colors.inkPrimary,
                    unfocusedTextColor = colors.inkPrimary,
                    cursorColor = colors.accentPrimary,
                    errorBorderColor = colors.danger,
                    errorLabelColor = colors.danger
                ),
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorMsg ?: "",
                            color = colors.danger,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${username.length}/24",
                            color = colors.inkSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_username_input")
            )

            // 12 Game-Themed Avatars Grid (crisp 3x4 symmetrical grid)
            Text(
                text = stringResource(R.string.profile_avatar_label).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.accentPrimary
            )

            val avatarRows = remember { PlayerAvatar.entries.chunked(4) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                avatarRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { avatar ->
                            val isSelected = avatar.id == selectedAvatarId
                            val scale by animateFloatAsState(
                                targetValue = if (isSelected) 1.04f else 1f,
                                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                                label = "avatar_scale_${avatar.id}"
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) colors.elevated else Color.Transparent)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isSelected) colors.accentPrimary else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedAvatarId = avatar.id }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                AvatarBadge(avatarId = avatar.id, size = 44.dp, selected = isSelected)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = avatar.label.substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Stats Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevated, RoundedCornerShape(16.dp))
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatChip("Current", "L${progress.currentLevel}")
                StatChip("Solved", "${progress.totalCompleted}")
                StatChip("Highest", "L${progress.highestUnlocked}")
            }

            // Optional Cloud Sync Endpoint Notice
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevated.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudQueue,
                    contentDescription = null,
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.profile_cloud_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            Button(
                onClick = {
                    val trimmed = username.trim()
                    if (trimmed.length < 2 || !USERNAME_REGEX.matches(trimmed)) {
                        errorMsg = "Use 2–24 letters, numbers, spaces, _, ., or -"
                    } else {
                        onSave(trimmed, selectedAvatarId, serverUrl)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentPrimary,
                    contentColor = colors.onAccentPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_save_button")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    val colors = LocalPourlyColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
    }
}

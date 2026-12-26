package com.prabath.peakriff.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prabath.peakriff.LinkDesktopUiState
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.stream.LanPairingProtocol

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkDesktopBottomSheet(
    state: LinkDesktopUiState,
    onRescan: () -> Unit,
    onLink: (host: String, port: Int, pin: String) -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedDesktop by remember { mutableStateOf<LanPairingProtocol.DiscoveredDesktop?>(null) }
    var useManualAddress by remember { mutableStateOf(false) }
    var manualAddress by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }

    LaunchedEffect(state.discoveredDesktops) {
        val current = selectedDesktop
        if (current == null || state.discoveredDesktops.none { it.sessionId == current.sessionId }) {
            selectedDesktop = state.discoveredDesktops.firstOrNull()
        }
    }

    val parsedManual = remember(manualAddress) { LanPairingProtocol.parseHostPort(manualAddress) }
    val targetHostPort: Pair<String, Int>? = when {
        useManualAddress -> parsedManual
        selectedDesktop != null -> selectedDesktop!!.host to selectedDesktop!!.port
        parsedManual != null -> parsedManual
        else -> null
    }
    val canSubmit = !state.isLinking && targetHostPort != null && pinInput.length == 6

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = if (palette.isDynamic) {
            lerp(colors.floatingBar, palette.primaryGlow, if (colors.isDark) 0.22f else 0.10f)
        } else {
            colors.floatingBar
        },
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Link Desktop PC",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Open Sign in on PeakRiff Desktop on the same Wi-Fi",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                PeakRiffPillIconButton(
                    icon = PeakRiffIcons.Refresh,
                    contentDescription = "Scan Wi-Fi",
                    onClick = onRescan,
                    size = 38.dp,
                    iconSize = 18.dp,
                    containerColor = colors.cardElevated,
                    borderColor = null,
                )
            }

            // Discovered Desktops section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PeakRiffShapes.ArtworkMedium)
                    .background(colors.cardPrimary.copy(alpha = if (colors.isDark) 0.72f else 0.94f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (state.isScanning) "Scanning local Wi-Fi…" else "Nearby PeakRiff Desktop",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                    if (state.isScanning) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                if (state.discoveredDesktops.isEmpty() && !state.isScanning) {
                    Text(
                        text = "No PC found automatically yet. Make sure both devices are on the same Wi-Fi and Sign-In is open on Desktop, or enter its address below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                } else {
                    state.discoveredDesktops.forEach { desktop ->
                        val isSel = !useManualAddress && selectedDesktop?.sessionId == desktop.sessionId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) palette.pillTint else colors.cardElevated.copy(alpha = 0.55f))
                                .clickable(role = Role.RadioButton) {
                                    useManualAddress = false
                                    selectedDesktop = desktop
                                    onClearError()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = PeakRiffIcons.Devices,
                                contentDescription = null,
                                tint = if (isSel) palette.accent else colors.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = desktop.deviceName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSel) palette.accent else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${desktop.host}:${desktop.port}",
                                    style = TabularNumberStyle,
                                    color = colors.textSecondary,
                                )
                            }
                            if (isSel) {
                                Icon(
                                    imageVector = PeakRiffIcons.Check,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Text(
                    text = if (useManualAddress) "Hide manual address" else "Can't see your PC? Enter IP:Port manually",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { useManualAddress = !useManualAddress }
                        .padding(vertical = 4.dp),
                )

                AnimatedVisibility(visible = useManualAddress) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardElevated)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        if (manualAddress.isEmpty()) {
                            Text(
                                text = "e.g. 192.168.1.15:54321",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                            )
                        }
                        BasicTextField(
                            value = manualAddress,
                            onValueChange = { manualAddress = it.trim(); onClearError() },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(palette.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 6-digit PIN Entry
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Enter 6-digit code shown on PC",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.cardElevated)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pinInput.isEmpty()) {
                        Text(
                            text = "000 000",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                letterSpacing = 4.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = colors.textMuted.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                        )
                    }
                    BasicTextField(
                        value = pinInput,
                        onValueChange = { next ->
                            pinInput = next.filter { it.isDigit() }.take(6)
                            onClearError()
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            color = colors.textPrimary,
                            letterSpacing = 4.sp,
                            textAlign = TextAlign.Center,
                            fontFeatureSettings = "tnum",
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            state.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFFFF5C72),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = PeakRiffIcons.Shield,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Protected with ECDH P-256 forward secrecy, mutual PIN proof & AES-256-GCM. Your session never leaves your phone if the PIN or PC check fails.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            PeakRiffPillButton(
                text = if (state.isLinking) "Connecting…" else "Connect Desktop PC",
                icon = if (state.isLinking) null else PeakRiffIcons.Sync,
                enabled = canSubmit,
                onClick = {
                    val (host, port) = targetHostPort ?: return@PeakRiffPillButton
                    onLink(host, port, pinInput)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

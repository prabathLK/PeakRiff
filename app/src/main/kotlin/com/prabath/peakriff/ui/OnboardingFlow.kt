package com.prabath.peakriff.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.prabath.peakriff.core.common.estimateAudioBytes
import com.prabath.peakriff.core.data.scanner.AudioPermissions
import com.prabath.peakriff.core.designsystem.component.PeakRiffLogoMark
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.ui.R as UiR
import com.prabath.peakriff.core.ui.component.AccountProfilePill
import com.prabath.peakriff.core.ui.component.TasteGenresPickerContent
import com.prabath.peakriff.feature.settings.AccountSignInScreen
import kotlinx.coroutines.launch

private enum class OnboardingStep {
    ACCOUNT,
    TASTE,
    QUALITY,
    PERM_AUDIO,
    PERM_NOTIFICATIONS,
}

@Composable
fun OnboardingFlow(
    isSignedIn: Boolean,
    accountProfile: AccountProfile?,
    initialQuality: AudioQuality,
    onSaveSessionCookie: (String) -> Boolean,
    onComplete: (selectedGenres: List<String>, selectedQuality: AudioQuality, audioGranted: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val scope = rememberCoroutineScope()

    val steps = remember {
        buildList {
            add(OnboardingStep.ACCOUNT)
            add(OnboardingStep.TASTE)
            add(OnboardingStep.QUALITY)
            if (!AudioPermissions.hasReadAudioPermission(context)) {
                add(OnboardingStep.PERM_AUDIO)
            }
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(OnboardingStep.PERM_NOTIFICATIONS)
            }
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { steps.size })
    var selectedGenres by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedQuality by remember(initialQuality) { mutableStateOf(initialQuality) }
    var audioGranted by remember { mutableStateOf(AudioPermissions.hasReadAudioPermission(context)) }
    var showSignInOverlay by remember { mutableStateOf(false) }

    fun finishOnboarding() {
        onComplete(selectedGenres, selectedQuality, audioGranted)
    }

    fun goNext() {
        val next = pagerState.currentPage + 1
        if (next < steps.size) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(340, easing = PeakRiffMotion.EmphasizedDecelerate),
                )
            }
        } else {
            finishOnboarding()
        }
    }

    fun goBack() {
        val prev = pagerState.currentPage - 1
        if (prev >= 0) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = prev,
                    animationSpec = tween(280, easing = PeakRiffMotion.EmphasizedDecelerate),
                )
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        audioGranted = granted || AudioPermissions.hasReadAudioPermission(context)
        goNext()
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        goNext()
    }

    LaunchedEffect(isSignedIn, showSignInOverlay) {
        if (isSignedIn && showSignInOverlay) {
            showSignInOverlay = false
            if (steps[pagerState.currentPage] == OnboardingStep.ACCOUNT) {
                goNext()
            }
        }
    }

    BackHandler(enabled = showSignInOverlay || pagerState.currentPage > 0) {
        if (showSignInOverlay) {
            showSignInOverlay = false
        } else {
            goBack()
        }
    }

    AnimatedContent(
        targetState = showSignInOverlay,
        transitionSpec = {
            if (targetState) {
                slideInHorizontally(tween(340, easing = PeakRiffMotion.PageSlideEasing)) { it }
                    .togetherWith(
                        slideOutHorizontally(tween(340, easing = PeakRiffMotion.PageSlideEasing)) { -(it * 0.24f).toInt() } +
                            fadeOut(tween(240), targetAlpha = 0.6f),
                    )
            } else {
                (slideInHorizontally(tween(320, easing = PeakRiffMotion.PageSlideEasing)) { -(it * 0.24f).toInt() } +
                    fadeIn(tween(240), initialAlpha = 0.6f))
                    .togetherWith(
                        slideOutHorizontally(tween(320, easing = PeakRiffMotion.PageSlideEasing)) { it },
                    )
            }
        },
        modifier = modifier.fillMaxSize(),
        label = "onboarding_signin",
    ) { signingIn ->
        if (signingIn) {
            AccountSignInScreen(
                onBack = { showSignInOverlay = false },
                onSaveSessionCookie = { cookie ->
                    val saved = onSaveSessionCookie(cookie)
                    if (saved) {
                        showSignInOverlay = false
                    }
                    saved
                },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(40.dp)) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = pagerState.currentPage > 0,
                                enter = fadeIn(tween(200)) + scaleIn(tween(220, easing = PeakRiffMotion.PageSlideEasing), initialScale = 0.78f),
                                exit = fadeOut(tween(150)) + scaleOut(tween(170), targetScale = 0.78f),
                            ) {
                                PeakRiffPillIconButton(
                                    icon = PeakRiffIcons.Back,
                                    contentDescription = stringResource(UiR.string.common_back),
                                    onClick = ::goBack,
                                    size = 40.dp,
                                    iconSize = 20.dp,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            steps.indices.forEach { index ->
                                val isCurrent = index == pagerState.currentPage
                                val isDone = index < pagerState.currentPage
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isCurrent) 24.dp else 7.dp,
                                    animationSpec = tween(240, easing = PeakRiffMotion.EmphasizedDecelerate),
                                    label = "step_dot_w",
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = when {
                                        isCurrent -> palette.accent
                                        isDone -> palette.accent.copy(alpha = 0.50f)
                                        else -> colors.outline
                                    },
                                    animationSpec = tween(200),
                                    label = "step_dot_c",
                                )
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(dotWidth)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.size(40.dp))
                    }

                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) { page ->
                        val isLast = page == steps.lastIndex
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (steps[page]) {
                                OnboardingStep.ACCOUNT -> AccountStepPage(
                                    isSignedIn = isSignedIn,
                                    accountProfile = accountProfile,
                                    onContinue = ::goNext,
                                    onSignIn = { showSignInOverlay = true },
                                )
                                OnboardingStep.TASTE -> TasteStepPage(
                                    selectedGenres = selectedGenres,
                                    onToggleGenre = { genre ->
                                        val exists = selectedGenres.any { it.equals(genre, ignoreCase = true) }
                                        selectedGenres = if (exists) {
                                            selectedGenres.filterNot { it.equals(genre, ignoreCase = true) }
                                        } else if (selectedGenres.size < 16) {
                                            selectedGenres + genre
                                        } else {
                                            selectedGenres
                                        }
                                    },
                                    onAddCustomGenre = { custom ->
                                        val clean = custom.trim()
                                        if (clean.length >= 2 && selectedGenres.size < 16 &&
                                            selectedGenres.none { it.equals(clean, ignoreCase = true) }
                                        ) {
                                            selectedGenres = selectedGenres + clean
                                        }
                                    },
                                    onSkip = ::goNext,
                                    onContinue = ::goNext,
                                )
                                OnboardingStep.QUALITY -> QualityStepPage(
                                    selectedQuality = selectedQuality,
                                    isLast = isLast,
                                    onSelectQuality = { selectedQuality = it },
                                    onContinue = ::goNext,
                                )
                                OnboardingStep.PERM_AUDIO -> PermissionStepPage(
                                    icon = PeakRiffIcons.Folder,
                                    title = stringResource(UiR.string.perm_audio_title),
                                    description = stringResource(UiR.string.perm_audio_desc),
                                    privacyNote = stringResource(UiR.string.perm_audio_privacy),
                                    allowLabel = stringResource(UiR.string.perm_audio_allow),
                                    skipLabel = stringResource(UiR.string.common_not_now),
                                    onAllow = {
                                        if (AudioPermissions.hasReadAudioPermission(context)) {
                                            audioGranted = true
                                            goNext()
                                        } else {
                                            audioPermLauncher.launch(AudioPermissions.readAudioPermission)
                                        }
                                    },
                                    onSkip = ::goNext,
                                )
                                OnboardingStep.PERM_NOTIFICATIONS -> PermissionStepPage(
                                    icon = PeakRiffIcons.Notifications,
                                    title = stringResource(UiR.string.perm_notif_title),
                                    description = stringResource(UiR.string.perm_notif_desc),
                                    privacyNote = stringResource(UiR.string.perm_notif_privacy),
                                    allowLabel = stringResource(UiR.string.perm_notif_allow),
                                    skipLabel = stringResource(UiR.string.common_not_now),
                                    onAllow = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            goNext()
                                        }
                                    },
                                    onSkip = ::goNext,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountStepPage(
    isSignedIn: Boolean,
    accountProfile: AccountProfile?,
    onContinue: () -> Unit,
    onSignIn: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(1f))
        PeakRiffLogoMark(size = 80.dp)
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(UiR.string.onboarding_welcome_title),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(UiR.string.onboarding_welcome_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (isSignedIn) {
            Spacer(modifier = Modifier.height(20.dp))
            AccountProfilePill(
                profile = accountProfile,
                onClick = {},
                maxNameWidth = 220.dp,
            )
        }
        Spacer(modifier = Modifier.weight(1.2f))
        if (isSignedIn) {
            PeakRiffPillButton(
                text = stringResource(UiR.string.common_continue),
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            PeakRiffPillButton(
                text = stringResource(UiR.string.onboarding_continue_guest),
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            PeakRiffPillButton(
                text = stringResource(UiR.string.onboarding_sign_in),
                icon = PeakRiffIcons.Login,
                onClick = onSignIn,
                containerColor = colors.cardElevated,
                contentColor = colors.textPrimary,
                borderColor = colors.outline,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun TasteStepPage(
    selectedGenres: List<String>,
    onToggleGenre: (String) -> Unit,
    onAddCustomGenre: (String) -> Unit,
    onSkip: () -> Unit,
    onContinue: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(UiR.string.onboarding_taste_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(UiR.string.onboarding_taste_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            TasteGenresPickerContent(
                selectedGenres = selectedGenres,
                onToggleGenre = onToggleGenre,
                onAddCustomGenre = onAddCustomGenre,
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PeakRiffPillButton(
                text = stringResource(UiR.string.common_skip),
                onClick = onSkip,
                containerColor = colors.cardElevated,
                contentColor = colors.textPrimary,
                borderColor = colors.outline,
                modifier = Modifier.weight(0.38f),
            )
            val continueLabel = if (selectedGenres.isNotEmpty()) {
                "${stringResource(UiR.string.common_continue)} (${selectedGenres.size})"
            } else {
                stringResource(UiR.string.common_continue)
            }
            PeakRiffPillButton(
                text = continueLabel,
                onClick = onContinue,
                modifier = Modifier.weight(0.62f),
            )
        }
    }
}

@Composable
private fun QualityStepPage(
    selectedQuality: AudioQuality,
    isLast: Boolean,
    onSelectQuality: (AudioQuality) -> Unit,
    onContinue: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(UiR.string.onboarding_quality_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(UiR.string.onboarding_quality_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(22.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AudioQuality.entries.forEach { quality ->
                val isSelected = quality == selectedQuality
                val (labelRes, descRes) = when (quality) {
                    AudioQuality.DATA_SAVER -> UiR.string.quality_data_saver to UiR.string.quality_data_saver_desc
                    AudioQuality.NORMAL -> UiR.string.quality_normal to UiR.string.quality_normal_desc
                    AudioQuality.HIGH -> UiR.string.quality_high to UiR.string.quality_high_desc
                }
                val mbPerMin = estimateAudioBytes(60_000L, quality.estimatedKbps) / (1024f * 1024f)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PeakRiffShapes.Card,
                    color = if (isSelected) palette.pillTint else colors.cardPrimary,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.accent else colors.outlineSubtle,
                    ),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                haptics.toggle()
                                onSelectQuality(quality)
                            }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Text(
                                text = "${stringResource(UiR.string.quality_kbps_approx, quality.estimatedKbps)} · ${
                                    stringResource(UiR.string.onboarding_quality_mb_min, mbPerMin)
                                }",
                                style = TabularNumberStyle,
                                color = if (isSelected) palette.accent else colors.textMuted,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) palette.accent else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) palette.accent else colors.outline,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = PeakRiffIcons.Check,
                                    contentDescription = null,
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        PeakRiffPillButton(
            text = stringResource(if (isLast) UiR.string.common_get_started else UiR.string.common_continue),
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun PermissionStepPage(
    icon: ImageVector,
    title: String,
    description: String,
    privacyNote: String,
    allowLabel: String,
    skipLabel: String,
    onAllow: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(palette.pillTint)
                .border(1.2.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(38.dp),
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.cardElevated)
                .border(1.dp, colors.outlineSubtle, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = PeakRiffIcons.Lock,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = privacyNote,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.weight(1.2f))
        PeakRiffPillButton(
            text = allowLabel,
            onClick = onAllow,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        PeakRiffPillButton(
            text = skipLabel,
            onClick = onSkip,
            containerColor = colors.cardElevated,
            contentColor = colors.textPrimary,
            borderColor = colors.outline,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

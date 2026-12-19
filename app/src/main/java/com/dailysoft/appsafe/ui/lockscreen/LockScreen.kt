package com.dailysoft.appsafe.ui.lockscreen

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailysoft.appsafe.R
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockScreen(
    title: String,
    subtitle: String,
    isBiometricAvailable: Boolean,
    isFaceUnlockEnabled: Boolean = false,
    hasDedicatedPin: Boolean = false,
    showDedicatedPinHint: Boolean = true,
    showBackgroundArtwork: Boolean = true,
    passwordHint: String? = null,
    isLockedOut: Boolean = false,
    remainingLockoutMillis: Long = 0L,
    isAppBlocked: Boolean = false,
    showMasterPinUnblockOption: Boolean = false,
    isMasterGatekeeper: Boolean = false,
    onPinSubmitted: (String) -> Unit,
    onBiometricRequested: () -> Unit,
    onCancelOrBack: () -> Unit,
    errorMessage: String? = null
) {
    var pinText by remember { mutableStateOf("") }
    var isErrorState by remember { mutableStateOf(false) }
    var showUnblockPinInput by remember { mutableStateOf(false) }

    val shakeAnim = remember { Animatable(0f) }

    val handleDigit: (String) -> Unit = { digit ->
        if (!isLockedOut && pinText.length < 6) {
            if (isErrorState) {
                isErrorState = false
            }
            val newPin = pinText + digit
            pinText = newPin
            if (newPin.length == 6) {
                onPinSubmitted(newPin)
            }
        }
    }

    val handleBackspace: () -> Unit = {
        if (!isLockedOut && pinText.isNotEmpty()) {
            if (isErrorState) {
                isErrorState = false
            }
            pinText = pinText.dropLast(1)
        }
    }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrEmpty()) {
            isErrorState = true
            shakeAnim.snapTo(0f)
            shakeAnim.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 450
                    0f at 0 using FastOutSlowInEasing
                    (-18f) at 60 using FastOutSlowInEasing
                    18f at 130 using FastOutSlowInEasing
                    (-12f) at 200 using FastOutSlowInEasing
                    12f at 270 using FastOutSlowInEasing
                    (-6f) at 340 using FastOutSlowInEasing
                    6f at 400 using FastOutSlowInEasing
                    0f at 450
                }
            )
            pinText = ""
        }
    }

    val isSubmitEnabled = !isLockedOut && pinText.length in 4..6

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (showBackgroundArtwork) {
            LockScreenBackgroundArtwork()
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent
        ) {
            if (isAppBlocked && !showUnblockPinInput) {
                // Dedicated Application Blocked Screen View
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Block,
                        contentDescription = stringResource(R.string.lock_blocked_title),
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.error
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.lock_blocked_title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.lock_blocked_card_msg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = onCancelOrBack,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(Icons.Default.Home, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_return_home), style = MaterialTheme.typography.titleMedium)
                    }

                    if (showMasterPinUnblockOption) {
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = { showUnblockPinInput = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.btn_unblock_master_pin))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Header Section
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 28.dp)
                    ) {
                        // Face Smiley Vector Graphic (Displayed top-center when Face Unlock is enabled)
                        if (isFaceUnlockEnabled) {
                            Icon(
                                imageVector = Icons.Default.SentimentSatisfiedAlt,
                                contentDescription = "Face Unlock Indicator",
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .size(32.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Icon(
                            imageVector = if (isAppBlocked) Icons.Default.Block else Icons.Default.Lock,
                            contentDescription = "Lock Icon",
                            modifier = Modifier.size(56.dp),
                            tint = if (isAppBlocked || isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (isAppBlocked) stringResource(R.string.lock_unblock_app_title) else title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isAppBlocked) stringResource(R.string.lock_unblock_app_subtitle) else subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Subtle Dedicated PIN Hint Badge
                        if (showDedicatedPinHint && hasDedicatedPin && !isAppBlocked) {
                            Spacer(modifier = Modifier.height(8.dp))
                            SuggestionChip(
                                onClick = {},
                                label = {
                                    Text(
                                        text = stringResource(R.string.badge_dedicated_pin),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                modifier = Modifier.height(26.dp)
                            )
                        }

                        // Per-App Custom Password Hint (Displayed ONLY if specified for the app)
                        if (!passwordHint.isNullOrEmpty() && !isLockedOut && !isAppBlocked) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.hint_prefix, passwordHint),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // PIN Indicator Dots with Balloon Scale & Shake Animation
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.graphicsLayer {
                                translationX = shakeAnim.value.dp.toPx()
                            }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val dotsCount = if (pinText.length > 4) 6 else 4
                                for (i in 0 until dotsCount) {
                                    val isFilled = i < pinText.length
                                    AnimatedPinDot(
                                        isFilled = isFilled,
                                        isError = isErrorState
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            KeypadIconButton(
                                onClick = handleBackspace,
                                enabled = !isLockedOut && pinText.isNotEmpty(),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Delete Digit",
                                    tint = if (!isLockedOut && pinText.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (isLockedOut) {
                            Spacer(modifier = Modifier.height(14.dp))
                            val remainingSec = (remainingLockoutMillis / 1000).coerceAtLeast(0)
                            val minutes = remainingSec / 60
                            val seconds = remainingSec % 60
                            val timerStr = String.format("%02dm %02ds", minutes, seconds)
                            val countdownMsg = if (isMasterGatekeeper) {
                                stringResource(R.string.lockout_master_countdown_msg, timerStr)
                            } else {
                                stringResource(R.string.lockout_app_countdown_msg, timerStr)
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = countdownMsg,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        } else if (!errorMessage.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Keypad & Biometric Section
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        // 3x4 Number Keypad Grid
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                KeypadDigitButton("1", onClick = { handleDigit("1") }, enabled = !isLockedOut)
                                KeypadDigitButton("2", onClick = { handleDigit("2") }, enabled = !isLockedOut)
                                KeypadDigitButton("3", onClick = { handleDigit("3") }, enabled = !isLockedOut)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                KeypadDigitButton("4", onClick = { handleDigit("4") }, enabled = !isLockedOut)
                                KeypadDigitButton("5", onClick = { handleDigit("5") }, enabled = !isLockedOut)
                                KeypadDigitButton("6", onClick = { handleDigit("6") }, enabled = !isLockedOut)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                KeypadDigitButton("7", onClick = { handleDigit("7") }, enabled = !isLockedOut)
                                KeypadDigitButton("8", onClick = { handleDigit("8") }, enabled = !isLockedOut)
                                KeypadDigitButton("9", onClick = { handleDigit("9") }, enabled = !isLockedOut)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (isBiometricAvailable && !isAppBlocked) {
                                    KeypadIconButton(
                                        onClick = onBiometricRequested,
                                        enabled = !isLockedOut,
                                        modifier = Modifier.size(68.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = "Biometric Authentication",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(68.dp))
                                }

                                KeypadDigitButton("0", onClick = { handleDigit("0") }, enabled = !isLockedOut)

                                KeypadIconButton(
                                    onClick = {
                                        if (isSubmitEnabled) {
                                            onPinSubmitted(pinText)
                                        }
                                    },
                                    enabled = isSubmitEnabled,
                                    modifier = Modifier.size(68.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSubmitEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(54.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Submit PIN",
                                                tint = if (isSubmitEnabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Bottom Actions Row: Cancel / Back
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(onClick = onCancelOrBack) {
                                Text(
                                    text = stringResource(R.string.btn_cancel),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun AnimatedPinDot(
    isFilled: Boolean,
    isError: Boolean
) {
    val scale by animateFloatAsState(
        targetValue = if (isFilled) 1.25f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "dot_scale"
    )

    val color = when {
        isError -> MaterialTheme.colorScheme.error
        isFilled -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    Box(
        modifier = Modifier
            .size(16.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(if (isFilled || isError) color else Color.Transparent)
            .border(
                border = if (!isFilled && !isError) BorderStroke(1.5.dp, color) else BorderStroke(0.dp, Color.Transparent),
                shape = CircleShape
            )
    )
}

@Composable
private fun KeypadDigitButton(
    digit: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "digit_scale"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (isPressed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        interactionSource = interactionSource,
        modifier = Modifier
            .size(68.dp)
            .scale(scale)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        }
    }
}

@Composable
private fun KeypadIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "icon_button_scale"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        interactionSource = interactionSource,
        modifier = modifier.scale(scale)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun LockScreenBackgroundArtwork() {
    val infiniteTransition = rememberInfiniteTransition(label = "artwork_anim")

    val cloudOffset1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cloud1"
    )

    val waveOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2 * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave"
    )

    val primaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val secondaryColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.06f)
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        // 1. Animated Sky Clouds
        drawCircle(
            color = primaryColor,
            radius = 120.dp.toPx(),
            center = Offset(width * 0.2f + cloudOffset1, height * 0.15f)
        )
        drawCircle(
            color = secondaryColor,
            radius = 90.dp.toPx(),
            center = Offset(width * 0.75f - cloudOffset1 * 0.8f, height * 0.22f)
        )

        // 2. Rolling Horizon Hills & Wave Gradients
        val path = Path().apply {
            moveTo(0f, height * 0.82f)
            for (x in 0..width.toInt() step 20) {
                val y = height * 0.82f + sin((x / 120f) + waveOffset) * 18f
                lineTo(x.toFloat(), y)
            }
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(path = path, color = secondaryColor)

        // 3. Subtle Vector Outline Elements
        drawPath(
            path = path,
            color = outlineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
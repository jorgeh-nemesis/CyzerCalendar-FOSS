package com.cyzer.cyzercalendar.ui.screens.lock

import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.ui.components.CyzerCalendarHeader
import com.cyzer.cyzercalendar.ui.theme.*
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.ceil

@Composable
fun LockScreen(
    viewModel: LockViewModel,
    onUnlocked: () -> Unit,
    isEnglish: Boolean = true
) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val state by viewModel.state.collectAsState()

    val lockMessages = stringResource(R.string.lock_message)
    val unlockLabel = stringResource(R.string.unlock)
    val incorrectPin = stringResource(R.string.incorrect_pin)

    val remainingSeconds = ceil(state.remainingLockoutMs / 1000.0).toInt()
    val lockoutMessage = stringResource(R.string.locked_out_seconds, remainingSeconds)
    val attemptsMessage = stringResource(
        R.string.attempts_remaining,
        (LockViewModel.MAX_ATTEMPTS - state.failedAttempts).coerceAtLeast(0)
    )

    // --- Optional fingerprint/face unlock -------------------------------------------------
    val activity = LocalActivity.current as? FragmentActivity
    val biometricEnabled = viewModel.isBiometricUnlockEnabled
    val biometricAvailable = remember(context) {
        runCatching {
            BiometricManager.from(context)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }
    val showBiometric = biometricEnabled && biometricAvailable
    var biometricMessage by remember { mutableStateOf<String?>(null) }

    val promptTitle = stringResource(R.string.biometric_prompt_title)
    val promptSubtitle = stringResource(R.string.biometric_prompt_subtitle)
    val usePinLabel = stringResource(R.string.use_pin)
    val biometricFailedMsg = stringResource(R.string.biometric_failed)
    val biometricUnavailableMsg = stringResource(R.string.biometric_unavailable)

    val onUnlockedLatest by rememberUpdatedState(onUnlocked)
    val prompt = remember(activity, showBiometric) {
        if (activity == null || !showBiometric) {
            null
        } else {
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        biometricMessage = null
                        viewModel.onBiometricSuccess()
                        onUnlockedLatest()
                    }

                    override fun onAuthenticationFailed() {
                        // The system prompt stays open for another try; just surface a hint.
                        biometricMessage = biometricFailedMsg
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_CANCELED
                        ) {
                            biometricMessage = errString.toString()
                        }
                    }
                }
            )
        }
    }
    val promptInfo = remember(promptTitle, promptSubtitle, usePinLabel) {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(promptTitle)
            .setSubtitle(promptSubtitle)
            .setNegativeButtonText(usePinLabel)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
    }

    fun launchBiometricPrompt() {
        if (state.lockedOut) return
        if (prompt == null) {
            biometricMessage = biometricUnavailableMsg
            return
        }
        biometricMessage = null
        runCatching { prompt.authenticate(promptInfo) }
            .onFailure { biometricMessage = it.message ?: biometricUnavailableMsg }
    }

    // Prompt automatically when the lock screen appears, but never while PIN-locked out.
    LaunchedEffect(prompt, state.lockedOut, showBiometric) {
        if (showBiometric && !state.lockedOut) {
            runCatching { prompt?.authenticate(promptInfo) }
        }
    }

    // Subtle shake whenever the PIN is rejected.
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            shake.animateTo(
                0f,
                animationSpec = keyframes {
                    durationMillis = 360
                    0f at 0
                    -18f at 60
                    16f at 130
                    -12f at 200
                    8f at 270
                    0f at 360
                }
            )
        }
    }

    fun attemptUnlock() {
        if (state.lockedOut) return
        if (viewModel.verifyPin(pin)) {
            onUnlocked()
        } else {
            errorMessage = incorrectPin
            pin = ""
        }
    }

    val glassEnabled = rememberGlassEnabled()
    val lockHazeState = rememberHazeState()
    val cardShape = RoundedCornerShape(26.dp)
    val cardModifier = if (glassEnabled) {
        Modifier
            .clip(cardShape)
            .hazeEffect(
                state = lockHazeState,
                style = HazeStyle(
                    backgroundColor = CyzerColors.GlassSheetFillBlurred,
                    blurRadius = 32.dp,
                    tint = HazeTint(CyzerColors.Background.copy(alpha = 0.35f))
                )
            )
            .cyzerGlass(cardShape, Color.Transparent)
    } else {
        Modifier.cyzerGlass(cardShape, CyzerColors.GlassCardFill)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop captured by Haze: obsidian canvas + soft signal blooms behind the card.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (glassEnabled) Modifier.hazeSource(lockHazeState) else Modifier)
                .cyzerLockAmbientBackground()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
          Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardModifier)
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            CyzerCalendarHeader(fontSize = 24.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = lockMessages,
                style = MaterialTheme.typography.bodyLarge,
                color = CyzerColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))

            Column(
                modifier = Modifier
                    .graphicsLayer { translationX = shake.value }
            ) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.take(6)
                        errorMessage = null
                    },
                    label = {
                        Text(
                            lockMessages,
                            style = MaterialTheme.typography.labelMedium,
                            color = CyzerColors.TextMuted
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { attemptUnlock() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = lockMessages }
                        .heightIn(min = 58.dp),
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = CyzerColors.TextPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 6.sp
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = CyzerColors.GlassLayerBorder,
                        focusedTextColor = CyzerColors.TextPrimary,
                        unfocusedTextColor = CyzerColors.TextPrimary,
                        cursorColor = AccentGreen,
                        focusedContainerColor = CyzerColors.GlassLayerFill,
                        unfocusedContainerColor = CyzerColors.GlassLayerFill
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            errorMessage?.let {
                Text(
                    text = it,
                    color = CyzerColors.Danger,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (state.lockedOut) {
                Text(
                    text = lockoutMessage,
                    color = CyzerColors.Danger,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
            } else if (state.failedAttempts >= 3) {
                Text(
                    text = attemptsMessage,
                    color = CyzerColors.Warning,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = { attemptUnlock() },
                enabled = !state.lockedOut,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentGreen,
                    contentColor = Color.Black,
                    disabledContainerColor = CyzerColors.SurfaceHighlight,
                    disabledContentColor = CyzerColors.TextMuted
                )
            ) {
                Text(
                    text = unlockLabel,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            if (showBiometric) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CyzerColors.GlassLayerFill)
                        .border(
                            1.dp,
                            if (state.lockedOut) CyzerColors.GlassLayerBorder else CyzerColors.AccentBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(enabled = !state.lockedOut) { launchBiometricPrompt() }
                        .semantics { contentDescription = context.getString(R.string.fingerprint_unlock) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.lockedOut) CyzerColors.SurfaceHighlight
                                else CyzerColors.AccentSoft
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = if (state.lockedOut) CyzerColors.TextMuted else AccentGreen,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.fingerprint_unlock),
                        color = if (state.lockedOut) CyzerColors.TextMuted else AccentGreen,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
                biometricMessage?.let { message ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = message,
                        color = CyzerColors.Warning,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
          }
        }
    }
}

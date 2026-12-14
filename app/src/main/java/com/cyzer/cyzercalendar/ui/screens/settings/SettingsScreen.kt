package com.cyzer.cyzercalendar.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.data.io.IncorrectPassphraseException
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.ui.screens.calendar.CalendarViewModel
import com.cyzer.cyzercalendar.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
    calendarViewModel: CalendarViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lockEnabled by viewModel.lockEnabled.collectAsState()
    val pinSet by viewModel.pinSet.collectAsState()
    val biometricEnabled by viewModel.biometricEnabled.collectAsState()
    val weekStartDay by calendarViewModel.weekStartDay.collectAsState()
    val autoRelock by calendarViewModel.autoRelockEnabled.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    val biometricAvailable = remember(context) {
        runCatching {
            BiometricManager.from(context)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }
    val biometricUsable = biometricAvailable && lockEnabled && pinSet

    var showPinDialog by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(0) }
    var pinError by remember { mutableStateOf<String?>(null) }

    var showBackupDialog by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf("") }
    var isExport by remember { mutableStateOf(true) }
    var backupError by remember { mutableStateOf<String?>(null) }

    var pendingExportPayload by remember { mutableStateOf<String?>(null) }
    // Kept in memory so a wrong passphrase can be retried without re-picking the file.
    var cachedImportEncoded by remember { mutableStateOf<String?>(null) }
    var importInProgress by remember { mutableStateOf(false) }

    val savedMsg = stringResource(R.string.backup_saved)
    val saveFailed = stringResource(R.string.save_failed)
    val restoredMsg = stringResource(R.string.backup_restored)
    val importFailed = stringResource(R.string.import_failed)
    val cannotRead = stringResource(R.string.cannot_read_file)
    val incorrectPassphraseMsg = stringResource(R.string.incorrect_passphrase)

    fun notify(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun decryptAndImport(encoded: String, passphrase: CharArray) {
        scope.launch {
            importInProgress = true
            try {
                withContext(Dispatchers.IO) {
                    calendarViewModel.importData(encoded, passphrase, merge = true)
                }
                backupPassphrase = ""
                backupError = null
                cachedImportEncoded = null
                showBackupDialog = false
                notify(restoredMsg)
            } catch (e: IncorrectPassphraseException) {
                // Keep the dialog open so the passphrase can be corrected and retried.
                backupError = incorrectPassphraseMsg
                notify(incorrectPassphraseMsg)
            } catch (e: Exception) {
                backupError = "$importFailed: ${e.message ?: ""}".trim()
                notify(backupError!!)
            } finally {
                importInProgress = false
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val payload = pendingExportPayload
        if (uri != null && payload != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                    withContext(Dispatchers.Main) { notify(savedMsg) }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) { notify("$saveFailed: ${e.message}") }
                }
            }
        }
        pendingExportPayload = null
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val pass = backupPassphrase.toCharArray()
        if (uri != null) {
            scope.launch {
                val encoded = try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use {
                            it.readBytes().toString(Charsets.UTF_8)
                        } ?: throw IllegalStateException(cannotRead)
                    }
                } catch (e: Exception) {
                    backupError = "$importFailed: ${e.message ?: cannotRead}".trim()
                    null
                }
                if (encoded != null) {
                    cachedImportEncoded = encoded
                    decryptAndImport(encoded, pass)
                }
            }
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = CyzerColors.SurfaceHighlight,
                    contentColor = CyzerColors.TextPrimary
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.settings),
                        style = MaterialTheme.typography.titleLarge,
                        color = CyzerColors.TextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = AccentGreen
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = CyzerColors.Background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsSectionTitle(stringResource(R.string.security))

            SettingsCard {
                SettingSwitchRow(
                    title = stringResource(R.string.master_pin),
                    subtitle = if (lockEnabled) stringResource(R.string.pin_enabled_desc)
                    else stringResource(R.string.pin_disabled_desc),
                    checked = lockEnabled,
                    onCheckedChange = { checked ->
                        if (checked) {
                            step = 0
                            pin = ""
                            confirmPin = ""
                            pinError = null
                            showPinDialog = true
                        } else viewModel.disableLock()
                    },
                    leading = {
                        SettingIcon(Icons.Default.Lock, if (lockEnabled) AccentGreen else CyzerColors.TextMuted)
                    }
                )

                SettingDivider()

                SettingSwitchRow(
                    title = stringResource(R.string.fingerprint_unlock),
                    subtitle = when {
                        !biometricAvailable -> stringResource(R.string.fingerprint_not_enrolled)
                        !lockEnabled || !pinSet -> stringResource(R.string.fingerprint_set_pin_first)
                        else -> stringResource(R.string.fingerprint_unlock_description)
                    },
                    checked = biometricEnabled && biometricUsable,
                    enabled = biometricUsable,
                    onCheckedChange = { viewModel.setBiometricEnabled(it) },
                    leading = {
                        SettingIcon(
                            Icons.Default.Fingerprint,
                            if (biometricUsable) AccentGreen else CyzerColors.TextMuted
                        )
                    }
                )

                SettingDivider()

                SettingSwitchRow(
                    title = stringResource(R.string.auto_relock),
                    subtitle = stringResource(R.string.auto_relock_description),
                    checked = autoRelock,
                    onCheckedChange = { calendarViewModel.setAutoRelockEnabled(it) }
                )

                AnimatedVisibility(
                    visible = lockEnabled && pinSet,
                    enter = fadeIn(tween(160)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(100)) + shrinkVertically(tween(140))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                step = 0
                                pin = ""
                                confirmPin = ""
                                pinError = null
                                showPinDialog = true
                            }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.change_master_pin),
                            color = AccentGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            SettingsSectionTitle(stringResource(R.string.regional))

            SettingsCard {
                Text(
                    stringResource(R.string.week_starts_on),
                    style = MaterialTheme.typography.bodyLarge,
                    color = CyzerColors.TextPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CyzerColors.Surface)
                        .border(1.dp, CyzerColors.Outline, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        DayOfWeek.SUNDAY to stringResource(R.string.weekday_sun),
                        DayOfWeek.MONDAY to stringResource(R.string.weekday_mon),
                        DayOfWeek.SATURDAY to stringResource(R.string.weekday_sat)
                    ).forEach { (day, label) ->
                        WeekStartOption(
                            label = label,
                            selected = weekStartDay == day,
                            onClick = { calendarViewModel.setWeekStartDay(day) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            SettingsSectionTitle(stringResource(R.string.data_management))

            SettingsCard {
                DataActionRow(
                    icon = Icons.Default.Save,
                    title = stringResource(R.string.export_backup),
                    tint = AccentGreen,
                    onClick = {
                        backupPassphrase = ""
                        backupError = null
                        cachedImportEncoded = null
                        importInProgress = false
                        isExport = true
                        showBackupDialog = true
                    }
                )
                SettingDivider()
                DataActionRow(
                    icon = Icons.Default.Upload,
                    title = stringResource(R.string.import_backup),
                    tint = AccentAmber,
                    onClick = {
                        backupPassphrase = ""
                        backupError = null
                        cachedImportEncoded = null
                        importInProgress = false
                        isExport = false
                        showBackupDialog = true
                    }
                )
            }

            Text(
                stringResource(R.string.backup_note),
                style = MaterialTheme.typography.bodySmall,
                color = CyzerColors.TextMuted,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = {
                Text(
                    if (step == 0) stringResource(R.string.set_master_pin) else stringResource(R.string.confirm_pin),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyzerColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = if (step == 0) pin else confirmPin,
                        onValueChange = {
                            if (step == 0) pin = it.take(6) else confirmPin = it.take(6)
                            pinError = null
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = settingsFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    )
                    pinError?.let { message ->
                        Text(
                            message,
                            color = CyzerColors.Danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (step == 0) {
                            if (pin.length >= 4) {
                                step = 1
                                pinError = null
                            } else {
                                pinError = context.getString(R.string.min_4_digits)
                            }
                        } else {
                            if (pin == confirmPin) {
                                viewModel.setLock(true, pin)
                                showPinDialog = false
                            } else {
                                pinError = context.getString(R.string.pins_dont_match)
                                step = 0
                                pin = ""
                                confirmPin = ""
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGreen,
                        contentColor = Color.Black
                    )
                ) {
                    Text(
                        if (step == 0) stringResource(R.string.next) else stringResource(R.string.save),
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text(stringResource(R.string.cancel), color = CyzerColors.TextSecondary)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!importInProgress) {
                    showBackupDialog = false
                    cachedImportEncoded = null
                }
            },
            title = {
                Text(
                    if (isExport) stringResource(R.string.export_backup_title) else stringResource(R.string.import_backup_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyzerColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(
                            if (isExport) R.string.passphrase_hint
                            else R.string.import_passphrase_hint
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyzerColors.TextSecondary
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = {
                            backupPassphrase = it
                            backupError = null
                        },
                        enabled = !importInProgress,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = settingsFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    )
                    Text(
                        stringResource(
                            if (isExport) R.string.passphrase_warning
                            else R.string.import_passphrase_warning
                        ),
                        color = CyzerColors.Warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                    backupError?.let { message ->
                        Text(
                            message,
                            color = CyzerColors.Danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !importInProgress,
                    onClick = {
                        if (isExport) {
                            if (backupPassphrase.length < 8) {
                                backupError = context.getString(R.string.passphrase_too_short)
                                return@Button
                            }
                            val pass = backupPassphrase.toCharArray()
                            scope.launch {
                                try {
                                    val encrypted = withContext(Dispatchers.IO) {
                                        calendarViewModel.exportData(pass)
                                    }
                                    pendingExportPayload = encrypted
                                    val stamp = java.time.LocalDate.now().toString()
                                    showBackupDialog = false
                                    exportLauncher.launch("cyzercalendar-backup-$stamp.ccb")
                                } catch (e: Exception) {
                                    notify("$saveFailed: ${e.message ?: ""}".trim())
                                }
                            }
                        } else {
                            if (backupPassphrase.isBlank()) return@Button
                            val cached = cachedImportEncoded
                            if (cached != null) {
                                // Retry in place when the passphrase was wrong.
                                decryptAndImport(cached, backupPassphrase.toCharArray())
                            } else {
                                importLauncher.launch(arrayOf("*/*"))
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGreen,
                        contentColor = Color.Black
                    )
                ) {
                    if (importInProgress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.Black
                        )
                    } else {
                        Text(
                            stringResource(R.string.proceed),
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text(stringResource(R.string.cancel), color = CyzerColors.TextSecondary)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = CyzerColors.TextMuted,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(20.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(
        color = CyzerColors.Outline,
        modifier = Modifier.padding(vertical = 6.dp)
    )
}

@Composable
private fun SettingIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        leading?.let {
            it()
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) CyzerColors.TextPrimary else CyzerColors.TextMuted,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CyzerColors.TextMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = AccentGreen,
                uncheckedThumbColor = CyzerColors.TextMuted,
                uncheckedTrackColor = CyzerColors.SurfaceHighlight,
                uncheckedBorderColor = CyzerColors.Outline,
                disabledCheckedTrackColor = CyzerColors.Outline,
                disabledUncheckedTrackColor = CyzerColors.SurfaceHighlight
            )
        )
    }
}

@Composable
private fun WeekStartOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background by animateColorAsState(
        targetValue = if (selected) CyzerColors.AccentSoft else Color.Transparent,
        animationSpec = tween(180),
        label = "weekStartBackground"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) AccentGreen else CyzerColors.TextSecondary,
        animationSpec = tween(180),
        label = "weekStartContent"
    )
    Box(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun DataActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIcon(icon, tint)
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = CyzerColors.TextPrimary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.6f))
        )
    }
}

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AccentGreen,
    unfocusedBorderColor = CyzerColors.OutlineStrong,
    focusedTextColor = CyzerColors.TextPrimary,
    unfocusedTextColor = CyzerColors.TextPrimary,
    cursorColor = AccentGreen,
    focusedContainerColor = CyzerColors.Surface,
    unfocusedContainerColor = CyzerColors.Surface
)

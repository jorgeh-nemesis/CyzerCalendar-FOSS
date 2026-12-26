package com.cyzer.cyzercalendar

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cyzer.cyzercalendar.data.local.db.StorageState
import com.cyzer.cyzercalendar.data.local.db.StorageStatus
import com.cyzer.cyzercalendar.ui.screens.calendar.CalendarScreen
import com.cyzer.cyzercalendar.ui.screens.calendar.CalendarViewModel
import com.cyzer.cyzercalendar.ui.screens.calendar.NavigationDrawerContent
import com.cyzer.cyzercalendar.ui.screens.lock.LockScreen
import com.cyzer.cyzercalendar.ui.screens.lock.LockViewModel
import com.cyzer.cyzercalendar.ui.screens.settings.SettingsScreen
import com.cyzer.cyzercalendar.ui.screens.settings.SettingsViewModel
import com.cyzer.cyzercalendar.ui.theme.AccentAmber
import com.cyzer.cyzercalendar.ui.theme.AccentGreen
import com.cyzer.cyzercalendar.ui.theme.BackgroundCanvas
import com.cyzer.cyzercalendar.ui.theme.CyzerCalendarTheme
import com.cyzer.cyzercalendar.ui.theme.CyzerColors
import com.cyzer.cyzercalendar.ui.theme.GlassAlertDialog
import com.cyzer.cyzercalendar.ui.theme.GlassBackdropController
import com.cyzer.cyzercalendar.ui.theme.GlassWindowBlurRadius
import com.cyzer.cyzercalendar.ui.theme.LocalGlassBackdropController
import com.cyzer.cyzercalendar.ui.theme.cyzerAmbientBackground
import com.cyzer.cyzercalendar.ui.theme.cyzerGlass
import com.cyzer.cyzercalendar.ui.theme.rememberGlassEnabled
import com.cyzer.cyzercalendar.ui.theme.JetBrainsMonoFontFamily
import com.cyzer.cyzercalendar.ui.theme.StructuralBorder
import com.cyzer.cyzercalendar.ui.theme.SurfaceContainer
import com.cyzer.cyzercalendar.ui.theme.TextPrimary
import com.cyzer.cyzercalendar.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Official release builds hide content from screenshots, screen recordings and the
        // recents thumbnail. Debug builds leave FLAG_SECURE off for development and UI testing.
        if (!BuildConfig.DEBUG) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            CyzerCalendarTheme {
                val glassBackdrop = remember { GlassBackdropController() }
                val glassEnabled = rememberGlassEnabled()
                // Blur our own content while a glass dialog/sheet/menu is open; those
                // windows stay translucent so the blurred screen shows through. Older
                // devices get flat surfaces and no blur.
                val blurModifier = if (glassEnabled && glassBackdrop.activeCount > 0) {
                    Modifier.blur(GlassWindowBlurRadius, GlassWindowBlurRadius)
                } else {
                    Modifier
                }
                CompositionLocalProvider(LocalGlassBackdropController provides glassBackdrop) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(blurModifier)
                            .cyzerAmbientBackground()
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            contentColor = CyzerColors.TextPrimary
                        ) {
                            val storageStatus by StorageState.status.collectAsState()
                            when (val status = storageStatus) {
                                is StorageStatus.Opening -> StorageLoadingScreen()
                                is StorageStatus.Failed -> StorageRecoveryScreen(reason = status.reason)
                                is StorageStatus.Ready -> AppContent()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val lockViewModel: LockViewModel = viewModel()
    val calendarViewModel: CalendarViewModel = viewModel()
    val isEn by calendarViewModel.isLocaleEnglish.collectAsState()
    val autoRelock by calendarViewModel.autoRelockEnabled.collectAsState()

    var isUnlocked by remember { mutableStateOf(!lockViewModel.isLockEnabled) }

    // String resources follow the in-app language toggle, not just the OS locale.
    val localizedContext = remember(context, isEn) {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(if (isEn) Locale.ENGLISH else Locale("pt", "BR"))
        context.createConfigurationContext(configuration)
    }

    // Android 13+ runtime notification permission. The app still works if denied (reminders are
    // simply not posted) — scheduling itself remains fully functional.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* No-op: denial is a supported state. */ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Auto-relock on ON_STOP, and refresh time-sensitive state on ON_RESUME / date rollover.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, autoRelock) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    lockViewModel.refresh()
                    calendarViewModel.onResume()
                }
                Lifecycle.Event.ON_STOP -> {
                    if (autoRelock && lockViewModel.isLockEnabled) {
                        isUnlocked = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The localized Context below replaces LocalContext, and both the default
    // ActivityResultRegistryOwner and LocalActivity are derived from LocalContext. Capture the
    // real values first and re-provide them so rememberLauncherForActivityResult (Settings backup
    // export/import) and the biometric prompt on the lock screen keep working.
    val activityResultRegistryOwner = checkNotNull(LocalActivityResultRegistryOwner.current)
    val hostActivity = LocalActivity.current

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalActivityResultRegistryOwner provides activityResultRegistryOwner,
        LocalActivity provides hostActivity
    ) {
        if (!isUnlocked) {
            LockScreen(
                viewModel = lockViewModel,
                onUnlocked = { isUnlocked = true },
                isEnglish = isEn
            )
        } else {
            val navController = rememberNavController()
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
            val hazeState = rememberHazeState()
            val scope = rememberCoroutineScope()
            // Activity-scoped (never nav-entry-scoped) so the Android Application is
            // always present when the LockManager is built.
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = remember {
                    SettingsViewModel.factory(context.applicationContext as android.app.Application)
                }
            )

            ModalNavigationDrawer(
                drawerState = drawerState,
                // The drawer opens only via the top-left menu button; horizontal swipes are
                // reserved for navigating the day/week/month grids.
                gesturesEnabled = false,
                drawerContent = {
                    // Span the whole screen so the transparent area right of the sheet is
                    // part of the drawer layer and can act as a tap-to-close scrim. The sheet
                    // itself stays 288.dp wide (NavigationDrawerContent's panel width).
                    Row(modifier = Modifier.fillMaxSize()) {
                        val drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                        ModalDrawerSheet(
                            drawerState = drawerState,
                            modifier = Modifier
                                .width(288.dp)
                                .fillMaxHeight()
                                .hazeEffect(
                                    state = hazeState,
                                    style = HazeStyle(
                                        backgroundColor = CyzerColors.GlassSheetFill,
                                        blurRadius = 25.dp,
                                        tint = HazeTint(CyzerColors.Background.copy(alpha = 0.5f))
                                    )
                                )
                                .border(1.dp, CyzerColors.GlassLayerBorder, drawerShape),
                            drawerContainerColor = Color.Transparent,
                            drawerContentColor = CyzerColors.TextPrimary,
                            drawerShape = drawerShape
                        ) {
                            NavigationDrawerContent(
                                viewModel = calendarViewModel,
                                onNavigateToSettings = { navController.navigate("settings") },
                                onCloseDrawer = { scope.launch { drawerState.close() } }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pointerInput(Unit) {
                                    detectTapGestures { scope.launch { drawerState.close() } }
                                }
                        )
                    }
                }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = "calendar",
                        enterTransition = {
                            fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 14 }
                        },
                        exitTransition = { fadeOut(tween(150)) },
                        popEnterTransition = { fadeIn(tween(220)) },
                        popExitTransition = {
                            fadeOut(tween(150)) + slideOutHorizontally(tween(220)) { it / 14 }
                        }
                    ) {
                        composable("calendar") {
                            CalendarScreen(
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                viewModel = calendarViewModel
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                onBack = { navController.popBackStack() },
                                viewModel = settingsViewModel,
                                calendarViewModel = calendarViewModel
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageLoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            color = AccentGreen,
            strokeWidth = 3.dp,
            modifier = Modifier.size(34.dp)
        )
    }
}

@Composable
private fun StorageRecoveryScreen(reason: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(CyzerColors.WarningSoft)
                .border(1.dp, CyzerColors.Warning.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = AccentAmber,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.storage_error_title),
            style = MaterialTheme.typography.headlineSmall,
            color = CyzerColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.storage_error_message),
            style = MaterialTheme.typography.bodyMedium,
            color = CyzerColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        if (!reason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CyzerColors.SurfaceHighlight)
                    .border(1.dp, CyzerColors.Outline, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = reason,
                    color = AccentAmber,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = { scope.launch(Dispatchers.IO) { StorageState.retry(context) } },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(
                text = stringResource(R.string.storage_retry),
                color = Color.Black,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { showResetConfirm = true },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CyzerColors.Warning.copy(alpha = 0.45f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentAmber),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(
                text = stringResource(R.string.storage_reset),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (showResetConfirm) {
        GlassAlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = {
                Text(
                    stringResource(R.string.storage_reset_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyzerColors.TextPrimary
                )
            },
            text = {
                Text(
                    stringResource(R.string.storage_reset_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyzerColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    scope.launch(Dispatchers.IO) { StorageState.resetEncryptedStorage(context) }
                }) {
                    Text(
                        stringResource(R.string.storage_reset_confirm),
                        color = AccentAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(
                        stringResource(R.string.cancel),
                        color = CyzerColors.TextSecondary
                    )
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

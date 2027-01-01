@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.tonbiattack.museautoapprove.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tonbiattack.museautoapprove.MuseController
import com.tonbiattack.museautoapprove.R
import com.tonbiattack.museautoapprove.data.ApprovalKind
import kotlinx.coroutines.flow.collect

private enum class Screen { BROWSER, SETTINGS, HISTORY }

@Composable
fun MuseApp(controller: MuseController, onExit: () -> Unit) {
    val context = LocalContext.current
    val settings by controller.settings.collectAsStateWithLifecycle()
    val pending by controller.pending.collectAsStateWithLifecycle()
    val history by controller.history.collectAsStateWithLifecycle()
    val loading by controller.loading.collectAsStateWithLifecycle()
    val pageError by controller.pageError.collectAsStateWithLifecycle()
    val monitoring by controller.monitoring.collectAsStateWithLifecycle()
    val monitoringInterrupted by controller.monitoringInterrupted.collectAsStateWithLifecycle()

    // 監視中だけ画面を消灯させない（Issue #13）。オプションがオフ・自動承認がオフ・
    // 緊急停止中はフラグを外す。OS の制限は回避しない。
    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() }
    val keepScreenOn = settings.keepScreenOn && settings.enabled && !settings.emergencyStopped
    DisposableEffect(keepScreenOn, activity) {
        val window = activity?.window
        if (window != null) {
            if (keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    var screen by rememberSaveable { mutableStateOf(Screen.BROWSER) }
    var showPending by rememberSaveable { mutableStateOf(false) }
    var showEnableDialog by rememberSaveable { mutableStateOf(false) }
    var showStopDialog by rememberSaveable { mutableStateOf(false) }
    var showEmergencyStopDialog by rememberSaveable { mutableStateOf(false) }
    var showEmergencyResumeDialog by rememberSaveable { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        controller.messages.collect { res ->
            snackbar.showSnackbar(context.getString(res))
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        controller.onFileChosen(uri)
    }
    DisposableEffect(controller) {
        controller.requestFileChooser = {
            runCatching { filePicker.launch("*/*") }
        }
        onDispose { controller.requestFileChooser = null }
    }

    val askNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val enableAutoApprove: () -> Unit = {
        controller.update { it.copy(enabled = true, emergencyStopped = false) }
        askNotifications()
    }

    BackHandler {
        when {
            showPending -> showPending = false
            screen != Screen.BROWSER -> screen = Screen.BROWSER
            controller.canGoBack() -> controller.goBack()
            else -> onExit()
        }
    }

    // edge-to-edge では adjustResize が効かないため、IME のインセットでレイアウトを縮める。
    val imeVisible = WindowInsets.isImeVisible

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            when (screen) {
                                Screen.BROWSER -> R.string.app_name
                                Screen.SETTINGS -> R.string.settings_title
                                Screen.HISTORY -> R.string.history_title
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                navigationIcon = {
                    if (screen != Screen.BROWSER) {
                        IconButton(onClick = { screen = Screen.BROWSER }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    }
                },
                actions = {
                    StatusChip(
                        settings = settings,
                        onClick = {
                            when {
                                settings.emergencyStopped -> showEmergencyResumeDialog = true
                                settings.enabled -> showStopDialog = true
                                settings.riskAccepted -> enableAutoApprove()
                                else -> showEnableDialog = true
                            }
                        },
                    )
                    PendingBadgeButton(
                        count = pending.size,
                        contentDescription = stringResource(R.string.pending_sheet_title, pending.size),
                        onClick = { showPending = true },
                    )
                    IconButton(onClick = { screen = Screen.HISTORY }) {
                        Icon(
                            Icons.AutoMirrored.Filled.List,
                            contentDescription = stringResource(R.string.history_title),
                        )
                    }
                    IconButton(onClick = { screen = Screen.SETTINGS }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                },
            )
        },
        bottomBar = {
            // キーボード表示中はブラウザのナビゲーションバーを隠し、WebView をキーボードの上まで広げる。
            if (screen == Screen.BROWSER && !imeVisible) {
                BrowserBottomBar(controller)
            }
        },
        contentWindowInsets = if (imeVisible) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            BrowserContent(
                controller = controller,
                settings = settings,
                loading = loading,
                pageError = pageError,
                monitoring = monitoring,
                monitoringInterrupted = monitoringInterrupted,
                onEnable = {
                    if (settings.riskAccepted) enableAutoApprove() else showEnableDialog = true
                },
                onResume = { showEmergencyResumeDialog = true },
                onDismissInterrupted = controller::dismissMonitoringInterrupted,
                modifier = Modifier.fillMaxSize(),
            )
            when (screen) {
                Screen.BROWSER -> Unit
                Screen.SETTINGS -> SettingsScreen(
                    controller = controller,
                    settings = settings,
                    onToggleEnabled = { value ->
                        when {
                            value && !settings.enabled ->
                                if (settings.riskAccepted) enableAutoApprove() else showEnableDialog = true

                            value && settings.emergencyStopped -> showEmergencyResumeDialog = true
                            !value && settings.enabled -> showStopDialog = true
                        }
                    },
                    onEmergencyStop = { showEmergencyStopDialog = true },
                    onEmergencyResume = { showEmergencyResumeDialog = true },
                    onRequestNotifications = askNotifications,
                    onSignOut = {
                        controller.signOut()
                        screen = Screen.BROWSER
                    },
                    onBack = { screen = Screen.BROWSER },
                    modifier = Modifier.fillMaxSize(),
                )

                Screen.HISTORY -> HistoryScreen(
                    history = history,
                    onClear = { controller.clearHistory() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showPending) {
        PendingSheet(
            pending = pending,
            onDismiss = { showPending = false },
            onAllowOnce = { item ->
                controller.allowOnce(item)
                showPending = false
            },
            onTrust = { item ->
                when (item.kind) {
                    ApprovalKind.NAVIGATION -> controller.trustSite(item.host, includeSubdomains = false)
                    else -> controller.trustAction(item)
                }
                showPending = false
            },
            onTrustChat = { name ->
                controller.trustChat(name)
                showPending = false
            },
        )
    }

    if (showEnableDialog) {
        ConfirmDialog(
            title = stringResource(R.string.enable_dialog_title),
            message = stringResource(R.string.enable_dialog_body),
            confirmLabel = stringResource(R.string.enable_dialog_confirm),
            onConfirm = {
                controller.update { it.copy(riskAccepted = true) }
                enableAutoApprove()
                showEnableDialog = false
            },
            onDismiss = { showEnableDialog = false },
        )
    }

    if (showStopDialog) {
        ConfirmDialog(
            title = stringResource(R.string.stop_dialog_title),
            message = stringResource(R.string.stop_dialog_body),
            confirmLabel = stringResource(R.string.stop_dialog_confirm),
            destructive = true,
            onConfirm = {
                controller.update { it.copy(enabled = false) }
                showStopDialog = false
            },
            onDismiss = { showStopDialog = false },
        )
    }

    if (showEmergencyStopDialog) {
        ConfirmDialog(
            title = stringResource(R.string.emergency_stop_dialog_title),
            message = stringResource(R.string.emergency_stop_dialog_body),
            confirmLabel = stringResource(R.string.emergency_stop_dialog_confirm),
            destructive = true,
            onConfirm = {
                controller.update { it.copy(emergencyStopped = true) }
                showEmergencyStopDialog = false
            },
            onDismiss = { showEmergencyStopDialog = false },
        )
    }

    if (showEmergencyResumeDialog) {
        ConfirmDialog(
            title = stringResource(R.string.emergency_resume_dialog_title),
            message = stringResource(R.string.emergency_resume_dialog_body),
            confirmLabel = stringResource(R.string.emergency_resume_dialog_confirm),
            onConfirm = {
                controller.update { it.copy(emergencyStopped = false) }
                showEmergencyResumeDialog = false
            },
            onDismiss = { showEmergencyResumeDialog = false },
        )
    }
}

@Composable
private fun BrowserBottomBar(controller: MuseController) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { controller.goBack() }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            IconButton(onClick = { controller.goForward() }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.action_forward),
                )
            }
            IconButton(onClick = { controller.goHome() }) {
                Icon(
                    Icons.Filled.Home,
                    contentDescription = stringResource(R.string.action_home),
                )
            }
            IconButton(onClick = { controller.reload() }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.action_reload),
                )
            }
        }
    }
}

/** Compose の Context から Activity を取り出す。 */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

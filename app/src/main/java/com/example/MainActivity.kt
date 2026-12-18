package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardVoice
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardVoice
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ime.ImeStatusHelper
import com.example.model.AppStrings
import com.example.model.LocalAppStrings
import com.example.ui.GapirTab
import com.example.ui.GapirViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.KeyboardSetupScreen
import com.example.ui.screens.RecorderScreen
import com.example.ui.theme.GapirTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val requestMicImmediately = intent?.getBooleanExtra(EXTRA_REQUEST_MIC_PERMISSION, false) == true
        setContent {
            GapirTheme {
                val vm: GapirViewModel = viewModel(
                    factory = GapirViewModel.Factory(application)
                )
                GapirAppRoot(
                    viewModel = vm,
                    requestMicOnLaunch = requestMicImmediately
                )
            }
        }
    }

    companion object {
        const val EXTRA_REQUEST_MIC_PERMISSION = "extra_request_mic_permission"
    }
}

@Composable
private fun GapirAppRoot(
    viewModel: GapirViewModel,
    requestMicOnLaunch: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(uiState.appLanguage) { AppStrings.forLanguage(uiState.appLanguage) }
    val snackbarHostState = remember { SnackbarHostState() }

    var imeStatus by remember { mutableStateOf(ImeStatusHelper.queryStatus(context)) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                imeStatus = ImeStatusHelper.queryStatus(context)
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                viewModel.syncLanguageFromIme()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
    }

    var startAfterPermission by remember { mutableStateOf(false) }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            if (startAfterPermission) {
                startAfterPermission = false
                viewModel.startRecording()
            }
        } else {
            startAfterPermission = false
            viewModel.showMessage(strings.permissionDeniedToast)
        }
    }

    LaunchedEffect(requestMicOnLaunch) {
        if (requestMicOnLaunch && !hasMicPermission) {
            startAfterPermission = false
            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onToggleRecord = {
        if (uiState.isListening) {
            viewModel.stopRecording()
        } else if (hasMicPermission) {
            viewModel.startRecording()
        } else {
            startAfterPermission = true
            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onRequestMicPermissionOnly = {
        if (!hasMicPermission) {
            startAfterPermission = false
            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onCopyText: (String) -> Unit = { text ->
        if (text.isNotBlank()) {
            copyToClipboard(context, text)
            viewModel.showMessage(strings.copiedToast)
        }
    }

    val onShareText: (String) -> Unit = { text ->
        if (text.isNotBlank()) {
            sharePlainText(context, text, strings.shareChooserTitle)
        }
    }

    if (uiState.activeTab != GapirTab.RECORDER) {
        BackHandler {
            viewModel.selectTab(GapirTab.RECORDER)
        }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 840.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!isExpanded) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                NavigationBarItem(
                                    selected = uiState.activeTab == GapirTab.RECORDER,
                                    onClick = { viewModel.selectTab(GapirTab.RECORDER) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == GapirTab.RECORDER) {
                                                Icons.Rounded.GraphicEq
                                            } else {
                                                Icons.Outlined.GraphicEq
                                            },
                                            contentDescription = strings.navRecorder
                                        )
                                    },
                                    label = { Text(strings.navRecorder) },
                                    modifier = Modifier.testTag("nav_recorder_tab")
                                )
                                NavigationBarItem(
                                    selected = uiState.activeTab == GapirTab.KEYBOARD,
                                    onClick = { viewModel.selectTab(GapirTab.KEYBOARD) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == GapirTab.KEYBOARD) {
                                                Icons.Rounded.KeyboardVoice
                                            } else {
                                                Icons.Outlined.KeyboardVoice
                                            },
                                            contentDescription = strings.navKeyboard
                                        )
                                    },
                                    label = { Text(strings.navKeyboard) },
                                    modifier = Modifier.testTag("nav_keyboard_tab")
                                )
                                NavigationBarItem(
                                    selected = uiState.activeTab == GapirTab.HISTORY,
                                    onClick = { viewModel.selectTab(GapirTab.HISTORY) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == GapirTab.HISTORY) {
                                                Icons.Rounded.History
                                            } else {
                                                Icons.Outlined.History
                                            },
                                            contentDescription = strings.navHistory
                                        )
                                    },
                                    label = { Text(strings.navHistory) },
                                    modifier = Modifier.testTag("nav_history_tab")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    if (isExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                NavigationRailItem(
                                    selected = uiState.activeTab == GapirTab.RECORDER,
                                    onClick = { viewModel.selectTab(GapirTab.RECORDER) },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = strings.navRecorder
                                        )
                                    },
                                    label = { Text(strings.navRecorder) }
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == GapirTab.KEYBOARD,
                                    onClick = { viewModel.selectTab(GapirTab.KEYBOARD) },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardVoice,
                                            contentDescription = strings.navKeyboard
                                        )
                                    },
                                    label = { Text(strings.navKeyboard) }
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == GapirTab.HISTORY,
                                    onClick = { viewModel.selectTab(GapirTab.HISTORY) },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = strings.navHistory
                                        )
                                    },
                                    label = { Text(strings.navHistory) }
                                )
                            }

                            if (uiState.activeTab == GapirTab.KEYBOARD) {
                                KeyboardSetupScreen(
                                    appLanguage = uiState.appLanguage,
                                    imeStatus = imeStatus,
                                    hasMicPermission = hasMicPermission,
                                    onSelectAppLanguage = viewModel::selectAppLanguage,
                                    onOpenImeSettings = { ImeStatusHelper.openInputMethodSettings(context) },
                                    onShowImePicker = { ImeStatusHelper.showInputMethodPicker(context) },
                                    onRequestMicPermission = onRequestMicPermissionOnly,
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .fillMaxHeight()
                                )
                            } else {
                                RecorderScreen(
                                    uiState = uiState,
                                    isKeyboardEnabled = imeStatus.isEnabledInSettings,
                                    onSelectAppLanguage = viewModel::selectAppLanguage,
                                    onSelectLanguage = viewModel::selectLanguage,
                                    onToggleRecord = onToggleRecord,
                                    onToggleContinuous = viewModel::toggleContinuousMode,
                                    onOpenKeyboardSetup = { viewModel.selectTab(GapirTab.KEYBOARD) },
                                    onTextChanged = viewModel::updateCommittedText,
                                    onConvertScript = viewModel::toggleUzbekScriptInEditor,
                                    onCopyText = { onCopyText(uiState.fullDisplayText) },
                                    onShareText = { onShareText(uiState.fullDisplayText) },
                                    onSaveTranscript = viewModel::saveCurrentTranscript,
                                    onClearText = viewModel::clearEditor,
                                    onDismissError = viewModel::dismissError,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .fillMaxHeight()
                                )
                            }

                            VerticalDivider()

                            HistoryScreen(
                                uiState = uiState,
                                onSelectAppLanguage = viewModel::selectAppLanguage,
                                onSearchChanged = viewModel::setSearchQuery,
                                onFilterSelected = viewModel::setHistoryFilter,
                                onOpenInEditor = viewModel::loadTranscriptIntoEditor,
                                onCopyItem = onCopyText,
                                onShareItem = onShareText,
                                onFlipScript = viewModel::flipHistoryItemScript,
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearAllHistory,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            val constrained = Modifier
                                .fillMaxSize()
                                .widthIn(max = 600.dp)

                            when (uiState.activeTab) {
                                GapirTab.RECORDER -> RecorderScreen(
                                    uiState = uiState,
                                    isKeyboardEnabled = imeStatus.isEnabledInSettings,
                                    onSelectAppLanguage = viewModel::selectAppLanguage,
                                    onSelectLanguage = viewModel::selectLanguage,
                                    onToggleRecord = onToggleRecord,
                                    onToggleContinuous = viewModel::toggleContinuousMode,
                                    onOpenKeyboardSetup = { viewModel.selectTab(GapirTab.KEYBOARD) },
                                    onTextChanged = viewModel::updateCommittedText,
                                    onConvertScript = viewModel::toggleUzbekScriptInEditor,
                                    onCopyText = { onCopyText(uiState.fullDisplayText) },
                                    onShareText = { onShareText(uiState.fullDisplayText) },
                                    onSaveTranscript = viewModel::saveCurrentTranscript,
                                    onClearText = viewModel::clearEditor,
                                    onDismissError = viewModel::dismissError,
                                    modifier = constrained
                                )

                                GapirTab.KEYBOARD -> KeyboardSetupScreen(
                                    appLanguage = uiState.appLanguage,
                                    imeStatus = imeStatus,
                                    hasMicPermission = hasMicPermission,
                                    onSelectAppLanguage = viewModel::selectAppLanguage,
                                    onOpenImeSettings = { ImeStatusHelper.openInputMethodSettings(context) },
                                    onShowImePicker = { ImeStatusHelper.showInputMethodPicker(context) },
                                    onRequestMicPermission = onRequestMicPermissionOnly,
                                    modifier = constrained
                                )

                                GapirTab.HISTORY -> HistoryScreen(
                                    uiState = uiState,
                                    onSelectAppLanguage = viewModel::selectAppLanguage,
                                    onSearchChanged = viewModel::setSearchQuery,
                                    onFilterSelected = viewModel::setHistoryFilter,
                                    onOpenInEditor = viewModel::loadTranscriptIntoEditor,
                                    onCopyItem = onCopyText,
                                    onShareItem = onShareText,
                                    onFlipScript = viewModel::flipHistoryItemScript,
                                    onDeleteItem = viewModel::deleteHistoryItem,
                                    onClearAll = viewModel::clearAllHistory,
                                    modifier = constrained
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Gapir", text))
}

private fun sharePlainText(context: Context, text: String, chooserTitle: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
}

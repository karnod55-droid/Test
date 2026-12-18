package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardVoice
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppLanguage
import com.example.model.LocalAppStrings
import com.example.model.SpeechLanguage
import com.example.ui.GapirUiState
import com.example.ui.components.AppLanguageMenuButton
import com.example.ui.components.LanguageGridSelector
import com.example.ui.components.RecordOrbButton
import com.example.ui.components.StudioWaveform
import java.util.Locale

@Composable
fun RecorderScreen(
    uiState: GapirUiState,
    isKeyboardEnabled: Boolean,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onToggleRecord: () -> Unit,
    onToggleContinuous: () -> Unit,
    onOpenKeyboardSetup: () -> Unit,
    onTextChanged: (String) -> Unit,
    onConvertScript: () -> Unit,
    onCopyText: () -> Unit,
    onShareText: () -> Unit,
    onSaveTranscript: () -> Unit,
    onClearText: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        StudioHeaderBar(
            appLanguage = uiState.appLanguage,
            isListening = uiState.isListening,
            continuousMode = uiState.continuousMode,
            isKeyboardEnabled = isKeyboardEnabled,
            onSelectAppLanguage = onSelectAppLanguage,
            onToggleContinuous = onToggleContinuous,
            onOpenKeyboardSetup = onOpenKeyboardSetup
        )

        LanguageGridSelector(
            selected = uiState.selectedLanguage,
            onSelect = onSelectLanguage
        )

        AnimatedVisibility(
            visible = uiState.errorMessage != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            uiState.errorMessage?.let { error ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.cdDismiss,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        TranscriptStudioPad(
            uiState = uiState,
            onTextChanged = onTextChanged,
            onConvertScript = onConvertScript,
            modifier = Modifier.weight(1f)
        )

        StudioControlDeck(
            uiState = uiState,
            onToggleRecord = onToggleRecord,
            onCopyText = onCopyText,
            onShareText = onShareText,
            onSaveTranscript = onSaveTranscript,
            onClearText = onClearText
        )
    }
}

@Composable
private fun StudioHeaderBar(
    appLanguage: AppLanguage,
    isListening: Boolean,
    continuousMode: Boolean,
    isKeyboardEnabled: Boolean,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onToggleContinuous: () -> Unit,
    onOpenKeyboardSetup: () -> Unit
) {
    val strings = LocalAppStrings.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    StatusPill(isListening = isListening)
                }
                Text(
                    text = strings.appTagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppLanguageMenuButton(
                    currentLanguage = appLanguage,
                    onSelectLanguage = onSelectAppLanguage
                )

                FilledTonalIconButton(
                    onClick = onOpenKeyboardSetup,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (isKeyboardEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("open_keyboard_setup_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardVoice,
                        contentDescription = strings.cdKeyboardSetup,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = continuousMode,
                onClick = onToggleContinuous,
                label = {
                    Text(
                        text = strings.continuousMode,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("continuous_mode_chip")
            )
        }
    }
}

@Composable
private fun StatusPill(isListening: Boolean) {
    val strings = LocalAppStrings.current
    val dotColor = if (isListening) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val text = if (isListening) strings.statusListening else strings.statusReady

    Surface(
        shape = RoundedCornerShape(100.dp),
        color = dotColor.copy(alpha = 0.14f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = dotColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TranscriptStudioPad(
    uiState: GapirUiState,
    onTextChanged: (String) -> Unit,
    onConvertScript: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val borderColor = if (uiState.isListening) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (uiState.isListening) 1.5.dp else 1.dp, borderColor),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${uiState.selectedLanguage.nativeLabel} · ${uiState.selectedLanguage.scriptLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.wordCount > 0) {
                        Text(
                            text = strings.wordsCount(uiState.wordCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.selectedLanguage.isUzbek) {
                    val convertLabel = if (uiState.selectedLanguage == SpeechLanguage.UZ_LATIN) {
                        strings.convertToCyrillic
                    } else {
                        strings.convertToLatin
                    }
                    TextButton(
                        onClick = onConvertScript,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("uzbek_script_convert_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = strings.cdConvertScript,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = convertLabel,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(16.dp)
            ) {
                val hasAnyText = uiState.committedText.isNotEmpty() || uiState.livePartialText.isNotEmpty()

                if (!hasAnyText && !uiState.isListening) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_studio_wave_1797549807391),
                            contentDescription = strings.cdStudioWaveArt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.emptyEditorHint(uiState.selectedLanguage),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BasicTextField(
                            value = uiState.committedText,
                            onValueChange = onTextChanged,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transcript_editor_input"),
                            decorationBox = { innerTextField ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (uiState.committedText.isEmpty() && uiState.livePartialText.isEmpty()) {
                                        Text(
                                            text = strings.listeningEditorHint(uiState.selectedLanguage),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )

                        if (uiState.livePartialText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = uiState.livePartialText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
private fun StudioControlDeck(
    uiState: GapirUiState,
    onToggleRecord: () -> Unit,
    onCopyText: () -> Unit,
    onShareText: () -> Unit,
    onSaveTranscript: () -> Unit,
    onClearText: () -> Unit
) {
    val strings = LocalAppStrings.current
    val hasText = uiState.fullDisplayText.isNotBlank()

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StudioWaveform(
                    bars = uiState.waveformBars,
                    isListening = uiState.isListening,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        text = formatDuration(uiState.elapsedSeconds),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (uiState.isListening) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalIconButton(
                    onClick = onCopyText,
                    enabled = hasText,
                    modifier = Modifier.testTag("copy_transcript_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = strings.cdCopyText,
                        modifier = Modifier.size(21.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = onShareText,
                    enabled = hasText,
                    modifier = Modifier.testTag("share_transcript_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = strings.cdShareText,
                        modifier = Modifier.size(21.dp)
                    )
                }

                RecordOrbButton(
                    isListening = uiState.isListening,
                    isProcessing = false,
                    onClick = onToggleRecord
                )

                FilledTonalIconButton(
                    onClick = onSaveTranscript,
                    enabled = hasText,
                    modifier = Modifier.testTag("save_transcript_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = strings.cdSaveText,
                        modifier = Modifier.size(21.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = onClearText,
                    enabled = hasText || uiState.isListening,
                    modifier = Modifier.testTag("clear_transcript_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = strings.cdClearText,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

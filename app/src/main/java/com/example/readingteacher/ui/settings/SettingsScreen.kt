package com.example.readingteacher.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.readingteacher.R
import com.example.readingteacher.alphabet.Alphabets
import com.example.readingteacher.audio.SpeechPlayer
import com.example.readingteacher.data.AppSettings
import com.example.readingteacher.data.Difficulty
import com.example.readingteacher.data.nextLevel
import com.example.readingteacher.lock.LockService
import com.example.readingteacher.lock.Permissions
import com.example.readingteacher.ui.components.PillButton
import com.example.readingteacher.ui.components.RoundButton
import com.example.readingteacher.ui.components.ScreenBackground
import com.example.readingteacher.ui.components.SectionCard
import com.example.readingteacher.ui.theme.KidColors
import com.example.readingteacher.ui.theme.TextDropShadow

private val QuickIntervals = listOf(1, 3, 5, 10, 15, 30)
private val QuickLevelUpCounts = listOf(10, 25, 50, 100)
private val QuickPromptRepeats = listOf(3, 5, 10, 15, 30)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    speech: SpeechPlayer,
    onOpenRecordings: () -> Unit,
    /** Called after the alphabet changed, so the screens can switch to its language. */
    onLanguageChanged: () -> Unit,
) {
    val context = LocalContext.current
    var lockEnabled by remember { mutableStateOf(settings.lockEnabled) }
    var interval by remember { mutableIntStateOf(settings.intervalMinutes) }
    var difficulty by remember { mutableStateOf(settings.difficulty) }
    var autoLevelUp by remember { mutableStateOf(settings.autoLevelUp) }
    var unlocksToLevelUp by remember { mutableIntStateOf(settings.unlocksToLevelUp) }
    var unlocksAtLevel by remember { mutableIntStateOf(settings.unlocksAtLevel) }
    var alphabetId by remember { mutableStateOf(settings.alphabetId) }
    var promptRepeatSeconds by remember { mutableIntStateOf(settings.promptRepeatSeconds) }
    var canDrawOverlays by remember { mutableStateOf(Permissions.canDrawOverlays(context)) }
    var hasNotifications by remember { mutableStateOf(Permissions.hasNotifications(context)) }
    var enableAfterOverlayGrant by rememberSaveable { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasNotifications = it
    }

    fun setLockEnabled(enabled: Boolean) {
        lockEnabled = enabled
        settings.lockEnabled = enabled
        if (enabled) LockService.start(context) else LockService.stop(context)
    }

    fun requestEnable() {
        if (!Permissions.canDrawOverlays(context)) {
            enableAfterOverlayGrant = true
            context.startActivity(Permissions.overlaySettingsIntent(context))
            return
        }
        if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setLockEnabled(true)
    }

    LifecycleResumeEffect(Unit) {
        canDrawOverlays = Permissions.canDrawOverlays(context)
        hasNotifications = Permissions.hasNotifications(context)
        // The lock service may have counted unlocks or raised the level meanwhile.
        difficulty = settings.difficulty
        unlocksAtLevel = settings.unlocksAtLevel
        if (enableAfterOverlayGrant && canDrawOverlays) {
            enableAfterOverlayGrant = false
            requestEnable()
        }
        // Make sure the timer runs, e.g. after the app was force-stopped.
        if (lockEnabled && canDrawOverlays) LockService.start(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(alphabetId) { speech.alphabet = Alphabets.byId(alphabetId) }

    Box(Modifier.fillMaxSize().background(ScreenBackground)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val sectionModifier = Modifier.widthIn(max = 640.dp)

            Header(lockEnabled = lockEnabled, interval = interval, alphabetId = alphabetId, modifier = sectionModifier)

            if (!canDrawOverlays) {
                SectionCard("⚠️", stringResource(R.string.section_permissions), KidColors.Red, sectionModifier) {
                    Text(stringResource(R.string.permission_overlay_desc), style = MaterialTheme.typography.bodyLarge)
                    PillButton(stringResource(R.string.permission_grant), KidColors.Red, onClick = {
                        context.startActivity(Permissions.overlaySettingsIntent(context))
                    })
                }
            } else if (lockEnabled && !hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                SectionCard("🔔", stringResource(R.string.section_permissions), KidColors.Orange, sectionModifier) {
                    Text(stringResource(R.string.permission_notifications_desc), style = MaterialTheme.typography.bodyLarge)
                    PillButton(stringResource(R.string.permission_grant), KidColors.Orange, onClick = {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    })
                }
            }

            SectionCard("⏰", stringResource(R.string.section_lock), KidColors.Orange, sectionModifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.lock_enable),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = lockEnabled,
                        onCheckedChange = { if (it) requestEnable() else setLockEnabled(false) },
                        colors = SwitchDefaults.colors(checkedTrackColor = KidColors.Green),
                    )
                }
                Text(
                    stringResource(R.string.lock_enable_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KidColors.Ink.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.lock_interval), style = MaterialTheme.typography.titleMedium)
                NumberPicker(
                    value = interval,
                    range = AppSettings.MIN_INTERVAL_MINUTES..AppSettings.MAX_INTERVAL_MINUTES,
                    step = 1,
                    quickValues = QuickIntervals,
                    color = KidColors.Orange,
                    label = { stringResource(R.string.minutes_short, it) },
                ) { value ->
                    interval = value
                    settings.intervalMinutes = value
                    if (lockEnabled) LockService.reschedule(context)
                }
            }

            SectionCard("🎯", stringResource(R.string.section_difficulty), KidColors.Purple, sectionModifier) {
                DifficultyPicker(difficulty) {
                    difficulty = it
                    settings.difficulty = it
                    unlocksAtLevel = 0
                }
                Text(
                    stringResource(
                        when (difficulty) {
                            Difficulty.EASY -> R.string.difficulty_easy_desc
                            Difficulty.MEDIUM -> R.string.difficulty_medium_desc
                            Difficulty.HARD -> R.string.difficulty_hard_desc
                            Difficulty.MASTER -> R.string.difficulty_master_desc
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KidColors.Ink.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(4.dp))
                AutoLevelUp(
                    enabled = autoLevelUp,
                    onEnabledChange = {
                        autoLevelUp = it
                        settings.autoLevelUp = it
                    },
                    unlocksToLevelUp = unlocksToLevelUp,
                    onUnlocksToLevelUpChange = {
                        unlocksToLevelUp = it
                        settings.unlocksToLevelUp = it
                    },
                    unlocksAtLevel = unlocksAtLevel,
                    nextLevel = difficulty.nextLevel(),
                )
            }

            SectionCard("🔤", stringResource(R.string.section_alphabet), KidColors.Blue, sectionModifier) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Alphabets.all.forEach { alphabet ->
                        Chip(
                            text = "${alphabet.flag} ${alphabet.nativeName}",
                            selected = alphabet.id == alphabetId,
                            color = KidColors.Blue,
                            onClick = {
                                if (alphabet.id != alphabetId) {
                                    alphabetId = alphabet.id
                                    settings.alphabetId = alphabet.id
                                    onLanguageChanged()
                                }
                            },
                        )
                    }
                }
            }

            SectionCard("🔊", stringResource(R.string.section_sound), KidColors.Green, sectionModifier) {
                Text(
                    stringResource(
                        when (speech.ttsStatus) {
                            SpeechPlayer.TtsStatus.INITIALIZING -> R.string.tts_initializing
                            SpeechPlayer.TtsStatus.READY -> R.string.tts_ready
                            SpeechPlayer.TtsStatus.MISSING_DATA -> R.string.tts_missing_data
                            SpeechPlayer.TtsStatus.UNAVAILABLE -> R.string.tts_unavailable
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (speech.ttsStatus == SpeechPlayer.TtsStatus.MISSING_DATA) {
                    PillButton(stringResource(R.string.tts_install), KidColors.Blue, onClick = {
                        runCatching {
                            context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                        }
                    })
                }
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.prompt_repeat), style = MaterialTheme.typography.titleMedium)
                NumberPicker(
                    value = promptRepeatSeconds,
                    range = AppSettings.MIN_PROMPT_REPEAT_SECONDS..AppSettings.MAX_PROMPT_REPEAT_SECONDS,
                    step = 1,
                    quickValues = QuickPromptRepeats,
                    color = KidColors.Green,
                    label = { stringResource(R.string.seconds_short, it) },
                ) { value ->
                    promptRepeatSeconds = value
                    settings.promptRepeatSeconds = value
                }
                Text(
                    stringResource(R.string.prompt_repeat_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KidColors.Ink.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(4.dp))
                PillButton(stringResource(R.string.record_own_voice), KidColors.Green, onClick = onOpenRecordings)
                Text(
                    stringResource(R.string.sound_priority_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KidColors.Ink.copy(alpha = 0.7f),
                )
            }

            TryNowButton(sectionModifier) {
                if (Permissions.canDrawOverlays(context)) {
                    LockService.lockNow(context)
                } else {
                    context.startActivity(Permissions.overlaySettingsIntent(context))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Header(lockEnabled: Boolean, interval: Int, alphabetId: String, modifier: Modifier) {
    val shape = RoundedCornerShape(32.dp)
    val letters = Alphabets.byId(alphabetId).letters.take(3)
    val bubbleColors = listOf(KidColors.Orange, KidColors.Green, KidColors.Blue)
    val tilts = listOf(-10f, 5f, -4f)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(KidColors.Purple, KidColors.Pink)))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            letters.forEachIndexed { index, letter ->
                Box(
                    Modifier
                        .rotate(tilts[index])
                        .size(60.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(bubbleColors[index]),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        letter.upper,
                        color = Color.White,
                        style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Black, shadow = TextDropShadow),
                    )
                }
            }
        }
        Text(
            stringResource(R.string.app_name),
            color = Color.White,
            style = MaterialTheme.typography.headlineLarge.copy(shadow = TextDropShadow),
        )
        Text(stringResource(R.string.settings_subtitle), color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(
            text = if (lockEnabled) "🟢 " + stringResource(R.string.status_active, interval)
            else "⚪ " + stringResource(R.string.status_inactive),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.22f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun AutoLevelUp(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    unlocksToLevelUp: Int,
    onUnlocksToLevelUpChange: (Int) -> Unit,
    unlocksAtLevel: Int,
    nextLevel: Difficulty?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.level_auto),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = enabled,
            onCheckedChange = onEnabledChange,
            colors = SwitchDefaults.colors(checkedTrackColor = KidColors.Green),
        )
    }
    if (!enabled) return
    Text(stringResource(R.string.level_unlocks_needed), style = MaterialTheme.typography.bodyLarge)
    NumberPicker(
        value = unlocksToLevelUp,
        range = AppSettings.MIN_UNLOCKS_TO_LEVEL_UP..AppSettings.MAX_UNLOCKS_TO_LEVEL_UP,
        step = 5,
        quickValues = QuickLevelUpCounts,
        color = KidColors.Purple,
        label = { it.toString() },
        onChange = onUnlocksToLevelUpChange,
    )
    if (nextLevel == null) {
        Text(stringResource(R.string.level_top), style = MaterialTheme.typography.bodyLarge, color = KidColors.Purple)
    } else {
        LinearProgressIndicator(
            progress = { (unlocksAtLevel.toFloat() / unlocksToLevelUp).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)),
            color = KidColors.Purple,
            trackColor = KidColors.Purple.copy(alpha = 0.15f),
            drawStopIndicator = {},
        )
        Text(
            stringResource(
                R.string.level_progress,
                stringResource(nextLevel.nameRes),
                unlocksAtLevel.coerceAtMost(unlocksToLevelUp),
                unlocksToLevelUp,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = KidColors.Ink.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun NumberPicker(
    value: Int,
    range: IntRange,
    step: Int,
    quickValues: List<Int>,
    color: Color,
    label: @Composable (Int) -> String,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            RoundButton(
                symbol = "−",
                color = color,
                enabled = value > range.first,
                onClick = { onChange((value - step).coerceIn(range)) },
            )
            Text(
                label(value),
                style = MaterialTheme.typography.headlineMedium,
                color = color,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            RoundButton(
                symbol = "+",
                color = color,
                enabled = value < range.last,
                onClick = { onChange((value + step).coerceIn(range)) },
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickValues.forEach { quick ->
                Chip(
                    text = label(quick),
                    selected = quick == value,
                    color = color,
                    onClick = { onChange(quick) },
                )
            }
        }
    }
}

private val Difficulty.nameRes: Int
    get() = when (this) {
        Difficulty.EASY -> R.string.difficulty_easy
        Difficulty.MEDIUM -> R.string.difficulty_medium
        Difficulty.HARD -> R.string.difficulty_hard
        Difficulty.MASTER -> R.string.difficulty_master
    }

@Composable
private fun DifficultyPicker(selected: Difficulty, onSelect: (Difficulty) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Difficulty.entries.forEach { difficulty ->
            val (emoji, name, color) = when (difficulty) {
                Difficulty.EASY -> Triple("🐣", R.string.difficulty_easy, KidColors.Green)
                Difficulty.MEDIUM -> Triple("🦊", R.string.difficulty_medium, KidColors.Orange)
                Difficulty.HARD -> Triple("🦁", R.string.difficulty_hard, KidColors.Red)
                Difficulty.MASTER -> Triple("🦉", R.string.difficulty_master, KidColors.Purple)
            }
            val shape = RoundedCornerShape(22.dp)
            val isSelected = difficulty == selected
            Column(
                Modifier
                    .weight(1f)
                    .alpha(if (difficulty.implemented) 1f else 0.5f)
                    .clip(shape)
                    .background(color)
                    .then(if (isSelected) Modifier.border(4.dp, KidColors.Ink, shape) else Modifier)
                    .clickable(enabled = difficulty.implemented) { onSelect(difficulty) }
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(emoji, fontSize = 34.sp)
                Text(
                    stringResource(name),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge.copy(shadow = TextDropShadow),
                    textAlign = TextAlign.Center,
                )
                if (!difficulty.implemented) {
                    Text(
                        stringResource(R.string.coming_soon),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (selected) Color.White else color,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) color else color.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun TryNowButton(modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(Brush.horizontalGradient(KidColors.Rainbow))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.try_now),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge.copy(shadow = TextDropShadow),
        )
    }
}

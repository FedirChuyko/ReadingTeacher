package com.example.readingteacher.ui.recordings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.readingteacher.R
import com.example.readingteacher.alphabet.Alphabet
import com.example.readingteacher.alphabet.SoundKeys
import com.example.readingteacher.audio.Recordings
import com.example.readingteacher.audio.SpeechItem
import com.example.readingteacher.audio.SpeechPlayer
import com.example.readingteacher.audio.VoiceRecorder
import com.example.readingteacher.audio.speechItem
import com.example.readingteacher.lock.Permissions
import com.example.readingteacher.ui.components.RoundButton
import com.example.readingteacher.ui.components.ScreenBackground
import com.example.readingteacher.ui.theme.KidColors

private data class RecordItem(val title: String, val subtitle: String, val speech: SpeechItem)

@Composable
fun RecordingsScreen(alphabet: Alphabet, speech: SpeechPlayer, onBack: () -> Unit) {
    val context = LocalContext.current
    var recordingKey by remember { mutableStateOf<String?>(null) }
    // Bumped whenever recordings change, so tiles re-check whether their file exists.
    var version by remember { mutableIntStateOf(0) }
    val recorder = remember {
        VoiceRecorder(context) {
            recordingKey = null
            version++
        }
    }
    DisposableEffect(Unit) { onDispose { recorder.stop(save = false) } }

    fun startRecording(key: String) {
        if (recorder.start(Recordings.file(context, alphabet.id, key))) {
            recordingKey = key
        } else {
            Toast.makeText(context, R.string.recording_failed, Toast.LENGTH_SHORT).show()
        }
    }

    var pendingKey by remember { mutableStateOf<String?>(null) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val key = pendingKey
        pendingKey = null
        if (granted && key != null) {
            startRecording(key)
        } else if (!granted) {
            Toast.makeText(context, R.string.mic_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    fun toggleRecording(key: String) {
        speech.stop()
        val wasRecording = recordingKey
        if (wasRecording != null) {
            recorder.stop()
            recordingKey = null
            version++
            if (wasRecording == key) return
        }
        if (Permissions.hasMicrophone(context)) {
            startRecording(key)
        } else {
            pendingKey = key
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val letterItems = alphabet.letters.map { RecordItem(it.display, it.spokenName, it.speechItem()) }
    val wordItems = alphabet.words.map { RecordItem(it.emoji, it.text.uppercase(), it.speechItem()) }
    val phraseItems = listOf(
        RecordItem("👍", stringResource(R.string.phrase_praise), SpeechItem(SoundKeys.PRAISE, alphabet.praisePhrases.first())),
        RecordItem("🤔", stringResource(R.string.phrase_try_again), SpeechItem(SoundKeys.TRY_AGAIN, alphabet.tryAgainPhrase)),
    )

    Box(Modifier.fillMaxSize().background(ScreenBackground)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                RoundButton(symbol = "←", color = KidColors.Purple, onClick = onBack)
                Text(stringResource(R.string.recordings_title), style = MaterialTheme.typography.headlineMedium, color = KidColors.Purple)
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.recordings_hint), style = MaterialTheme.typography.bodyLarge)
                }
                item(span = { GridItemSpan(maxLineSpan) }) { GroupTitle(stringResource(R.string.recordings_letters)) }
                itemsIndexed(letterItems, key = { _, it -> it.speech.key }) { index, item ->
                    RecordTile(
                        item = item,
                        color = KidColors.Rainbow[index % KidColors.Rainbow.size],
                        hasRecording = remember(version) { Recordings.exists(context, alphabet.id, item.speech.key) },
                        isRecording = recordingKey == item.speech.key,
                        onPlay = { speech.play(listOf(item.speech)) },
                        onRecord = { toggleRecording(item.speech.key) },
                        onDelete = {
                            Recordings.delete(context, alphabet.id, item.speech.key)
                            version++
                        },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) { GroupTitle(stringResource(R.string.recordings_words)) }
                items(wordItems, key = { it.speech.key }) { item ->
                    RecordTile(
                        item = item,
                        color = KidColors.Purple,
                        hasRecording = remember(version) { Recordings.exists(context, alphabet.id, item.speech.key) },
                        isRecording = recordingKey == item.speech.key,
                        onPlay = { speech.play(listOf(item.speech)) },
                        onRecord = { toggleRecording(item.speech.key) },
                        onDelete = {
                            Recordings.delete(context, alphabet.id, item.speech.key)
                            version++
                        },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) { GroupTitle(stringResource(R.string.recordings_phrases)) }
                items(phraseItems, key = { it.speech.key }) { item ->
                    RecordTile(
                        item = item,
                        color = KidColors.Pink,
                        hasRecording = remember(version) { Recordings.exists(context, alphabet.id, item.speech.key) },
                        isRecording = recordingKey == item.speech.key,
                        onPlay = { speech.play(listOf(item.speech)) },
                        onRecord = { toggleRecording(item.speech.key) },
                        onDelete = {
                            Recordings.delete(context, alphabet.id, item.speech.key)
                            version++
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = KidColors.Ink, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun RecordTile(
    item: RecordItem,
    color: Color,
    hasRecording: Boolean,
    isRecording: Boolean,
    onPlay: () -> Unit,
    onRecord: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val pulse = rememberInfiniteTransition(label = "recording").animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
        label = "pulse",
    )
    Column(
        Modifier
            .shadow(4.dp, shape)
            .clip(shape)
            .background(Color.White)
            .then(if (isRecording) Modifier.border(4.dp, KidColors.Red.copy(alpha = pulse.value), shape) else Modifier)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            item.title,
            color = lerp(color, KidColors.Ink, 0.1f),
            style = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Black),
        )
        Text(item.subtitle, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Text(
            if (hasRecording) "✅ " + stringResource(R.string.recordings_custom) else " ",
            style = MaterialTheme.typography.bodyMedium,
            color = KidColors.Green,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundButton(symbol = "▶", color = KidColors.Blue, onClick = onPlay, size = 42.dp, enabled = !isRecording)
            RoundButton(symbol = if (isRecording) "■" else "🎤", color = KidColors.Red, onClick = onRecord, size = 42.dp)
            if (hasRecording && !isRecording) {
                RoundButton(symbol = "✕", color = KidColors.Ink.copy(alpha = 0.6f), onClick = onDelete, size = 42.dp)
            }
        }
    }
}

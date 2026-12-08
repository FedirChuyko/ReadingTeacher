package com.example.readingteacher

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.readingteacher.audio.SpeechPlayer
import com.example.readingteacher.data.AppLanguage
import com.example.readingteacher.data.AppSettings
import com.example.readingteacher.ui.recordings.RecordingsScreen
import com.example.readingteacher.ui.settings.SettingsScreen
import com.example.readingteacher.ui.theme.ReadingTeacherTheme

/** Launching the app opens the parent settings; the child only sees the lock screen overlay. */
class MainActivity : ComponentActivity() {
    // Screens use the language of the chosen alphabet.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ReadingTeacherTheme {
                AppRoot(onLanguageChanged = ::recreate)
            }
        }
    }
}

private enum class Screen { SETTINGS, RECORDINGS }

@Composable
private fun AppRoot(onLanguageChanged: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }
    val speech = remember { SpeechPlayer(context) }
    DisposableEffect(speech) { onDispose { speech.release() } }
    var screen by rememberSaveable { mutableStateOf(Screen.SETTINGS) }

    when (screen) {
        Screen.SETTINGS -> SettingsScreen(
            settings = settings,
            speech = speech,
            onOpenRecordings = { screen = Screen.RECORDINGS },
            onLanguageChanged = onLanguageChanged,
        )
        Screen.RECORDINGS -> {
            BackHandler { screen = Screen.SETTINGS }
            RecordingsScreen(
                alphabet = settings.alphabet,
                speech = speech,
                onBack = { screen = Screen.SETTINGS },
            )
        }
    }
}

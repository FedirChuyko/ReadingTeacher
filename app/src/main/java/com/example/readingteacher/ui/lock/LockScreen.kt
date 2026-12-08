package com.example.readingteacher.ui.lock

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.readingteacher.R
import com.example.readingteacher.alphabet.Alphabet
import com.example.readingteacher.alphabet.Letter
import com.example.readingteacher.audio.SpeechItem
import com.example.readingteacher.audio.SpeechPlayer
import com.example.readingteacher.audio.praiseItem
import com.example.readingteacher.audio.speechItem
import com.example.readingteacher.audio.tryAgainItem
import com.example.readingteacher.data.Difficulty
import com.example.readingteacher.game.WordRound
import com.example.readingteacher.ui.theme.KidColors
import com.example.readingteacher.ui.theme.TextDropShadow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val OPTION_COUNT = 10
private const val GRID_COLUMNS = 5
private const val PARENT_HOLD_MS = 3_000
private const val MIN_CELEBRATION_MS = 2_000L
private const val MAX_PRAISE_WAIT_MS = 5_000L
/** Longest wait for one spoken prompt, in case the speech engine never reports that it finished. */
private const val MAX_PROMPT_WAIT_MS = 15_000L

private val ChoiceColors = listOf(KidColors.Red, KidColors.Blue, KidColors.Green, KidColors.Purple, KidColors.Orange, KidColors.Pink)
private val PendingLetterColor = Color(0xFFC3C6D1)
private val PendingSlotColor = Color(0xFFF2F3F7)

/** How strict the word game is. */
private data class WordRules(
    /** Wrong letters fade out and can't be pressed until the next correct letter. */
    val dimWrongLetters: Boolean,
    /** After this many mistakes the word starts over from the first letter; null means never. */
    val mistakesBeforeRestart: Int?,
    /** The word's letters stay hidden until found, so the child only hears them. */
    val hideLetters: Boolean = false,
    /** Letter names are spoken; when false only the whole word is. */
    val sayLetters: Boolean = true,
)

private val EasyRules = WordRules(dimWrongLetters = true, mistakesBeforeRestart = null)
private val MediumRules = WordRules(dimWrongLetters = false, mistakesBeforeRestart = 2)
private val HardRules = MediumRules.copy(hideLetters = true)
private val MasterRules = HardRules.copy(sayLetters = false)

/** Remembered across lock screens so the same word doesn't come up twice in a row. */
private var lastWordId: String? = null

@Composable
fun LockScreen(
    alphabet: Alphabet,
    difficulty: Difficulty,
    /** How often the current letter (or, on the master level, the word) is repeated. */
    promptRepeatSeconds: Int,
    speech: SpeechPlayer,
    /** Called with true when the child solved the task, false when a parent dismissed the screen. */
    onUnlocked: (solved: Boolean) -> Unit,
) {
    val shift = rememberInfiniteTransition(label = "background").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "backgroundShift",
    )
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val t = shift.value
                drawRect(
                    Brush.verticalGradient(
                        listOf(lerp(Color(0xFF8E7CFF), Color(0xFFFF7EB6), t), lerp(Color(0xFF4FC3F7), Color(0xFFFFD166), t))
                    )
                )
            }
    ) {
        FloatingBubbles(Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            val rules = when (difficulty) {
                Difficulty.EASY -> EasyRules
                Difficulty.MEDIUM -> MediumRules
                Difficulty.HARD -> HardRules
                Difficulty.MASTER -> MasterRules
            }
            WordChallenge(alphabet, speech, rules, promptRepeatSeconds * 1_000L, onSolved = { onUnlocked(true) })
            ParentExitButton(
                modifier = Modifier.align(Alignment.TopEnd),
                onExit = {
                    speech.stop()
                    onUnlocked(false)
                },
            )
        }
    }
}

/**
 * A short word is shown in grey (or as empty slots). The child hears each letter's name (or only
 * the word) and taps the letters among [OPTION_COUNT] buttons; every found letter lights up in the
 * word. The prompt repeats every [repeatMs] until the child answers. [rules] set the level.
 */
@Composable
private fun WordChallenge(
    alphabet: Alphabet,
    speech: SpeechPlayer,
    rules: WordRules,
    repeatMs: Long,
    onSolved: () -> Unit,
) {
    val round = remember(alphabet) {
        WordRound.create(alphabet, OPTION_COUNT, avoidWordId = lastWordId).also { lastWordId = it.word.id }
    }
    val slotColors = remember(round) { KidColors.OnWhite.shuffled().let { c -> round.letters.indices.map { c[it % c.size] } } }
    val buttonColors = remember(round) { round.options.indices.map { ChoiceColors[it % ChoiceColors.size] } }
    var found by remember(round) { mutableIntStateOf(0) }
    var mistakes by remember(round) { mutableIntStateOf(0) }
    var restarts by remember(round) { mutableIntStateOf(0) }
    val wrongIds = remember(round) { mutableStateListOf<String>() }
    val shakes = remember(round) { mutableStateMapOf<String, Int>() }
    val solved = found == round.letters.size
    val scope = rememberCoroutineScope()
    val currentOnSolved by rememberUpdatedState(onSolved)

    // Completes when the last prompt finished; a new value restarts the repeat timer.
    var spoken by remember(round) { mutableStateOf(CompletableDeferred(Unit)) }

    fun say(items: List<SpeechItem>) {
        val done = CompletableDeferred<Unit>()
        spoken = done
        if (items.isEmpty()) done.complete(Unit) else speech.play(items) { done.complete(Unit) }
    }

    /** What to repeat while the child is looking for the current letter. */
    fun reminder(): List<SpeechItem> =
        if (rules.sayLetters) listOfNotNull(round.letters.getOrNull(found)?.speechItem())
        else listOf(round.word.speechItem())

    fun sayWordAndCurrentLetter() {
        say(if (rules.sayLetters) listOf(round.word.speechItem()) + reminder() else reminder())
    }
    LaunchedEffect(round) {
        delay(600)
        sayWordAndCurrentLetter()
    }
    LaunchedEffect(spoken, solved) {
        if (solved) return@LaunchedEffect
        withTimeoutOrNull(MAX_PROMPT_WAIT_MS) { spoken.await() }
        while (true) {
            delay(repeatMs)
            withTimeoutOrNull(MAX_PROMPT_WAIT_MS) { speech.playAndWait(reminder()) }
        }
    }

    fun choose(letter: Letter) {
        val target = round.letters.getOrNull(found) ?: return
        if (rules.dimWrongLetters && letter.id in wrongIds) return
        if (letter != target) {
            shakes[letter.id] = (shakes[letter.id] ?: 0) + 1
            if (rules.dimWrongLetters) wrongIds += letter.id
            mistakes++
            val limit = rules.mistakesBeforeRestart
            if (limit != null && mistakes >= limit) {
                mistakes = 0
                found = 0
                restarts++
                wrongIds.clear()
                // Starts over: "try again", the word and, on letter levels, its first letter.
                say(listOf(alphabet.tryAgainItem()) + if (rules.sayLetters) listOf(round.word.speechItem()) + reminder() else reminder())
            } else {
                say(listOf(alphabet.tryAgainItem()) + reminder())
            }
            return
        }
        found++
        wrongIds.clear()
        val next = round.letters.getOrNull(found)
        if (next != null) {
            // On the master level the word isn't repeated right away: the child keeps going.
            say(if (rules.sayLetters) reminder() else emptyList())
            return
        }
        scope.launch {
            val praiseDone = CompletableDeferred<Unit>()
            speech.play(listOf(round.word.speechItem(), alphabet.praiseItem())) { praiseDone.complete(Unit) }
            delay(MIN_CELEBRATION_MS)
            withTimeoutOrNull(MAX_PRAISE_WAIT_MS) { praiseDone.await() }
            currentOnSolved()
        }
    }

    val title: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(if (solved) R.string.lock_well_done else R.string.lock_build_word),
                color = Color.White,
                style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Black, shadow = TextDropShadow),
            )
            rules.mistakesBeforeRestart?.let { limit -> if (!solved) Hearts(total = limit, lost = mistakes) }
        }
    }
    val wordCard: @Composable (Modifier) -> Unit = { modifier ->
        WordCard(
            round = round,
            found = found,
            hideLetters = rules.hideLetters,
            slotColors = slotColors,
            celebrating = solved,
            restartSignal = restarts,
            onClick = ::sayWordAndCurrentLetter,
            modifier = modifier,
        )
    }
    val letterGrid: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            round.options.withIndex().chunked(GRID_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (index, letter) ->
                        ChoiceButton(
                            letter = letter,
                            color = buttonColors[index],
                            dimmed = letter.id in wrongIds,
                            shakeSignal = shakes[letter.id] ?: 0,
                            highlighted = solved && letter in round.letters,
                            enabled = !solved,
                            onClick = { choose(letter) },
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                        )
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
            if (maxWidth <= maxHeight) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    title()
                    Spacer(Modifier.height(16.dp))
                    wordCard(Modifier.weight(1f).fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                    letterGrid(Modifier.widthIn(max = 560.dp).fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                }
            } else {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        title()
                        Spacer(Modifier.height(12.dp))
                        wordCard(Modifier.weight(1f).fillMaxWidth())
                    }
                    Spacer(Modifier.width(24.dp))
                    letterGrid(Modifier.weight(1f).padding(end = 56.dp))
                }
            }
        }
        if (solved) Confetti(Modifier.fillMaxSize())
    }
}

/** White card with the word's picture and its letters: grey until found, then colored. */
@Composable
private fun WordCard(
    round: WordRound,
    found: Int,
    hideLetters: Boolean,
    slotColors: List<Color>,
    celebrating: Boolean,
    restartSignal: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(restartSignal) { if (restartSignal > 0) shake.shake(amplitude = 20f) }
    val transition = rememberInfiniteTransition(label = "card")
    val bounce = transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bounce",
    )
    val wiggle = transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(160), RepeatMode.Reverse),
        label = "wiggle",
    )
    val celebrateScale by animateFloatAsState(
        targetValue = if (celebrating) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow),
        label = "celebrate",
    )
    val shape = RoundedCornerShape(40.dp)

    BoxWithConstraints(
        modifier
            .graphicsLayer {
                val scale = bounce.value * celebrateScale
                scaleX = scale
                scaleY = scale
                rotationZ = if (celebrating) wiggle.value else 0f
                translationX = shake.value.dp.toPx()
            }
            .shadow(18.dp, shape)
            .clip(shape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val count = round.letters.size
        val gap = 10.dp
        val slotSize = min((maxWidth - 40.dp - gap * (count - 1)) / count, maxHeight * 0.4f).coerceAtMost(140.dp)
        val pictureSize = (maxHeight * 0.32f).coerceAtMost(160.dp)
        val pictureGap = maxHeight * 0.05f
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(round.word.emoji, fontSize = pictureSize.toSp(0.8f))
            Spacer(Modifier.height(pictureGap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                round.letters.forEachIndexed { index, letter ->
                    LetterSlot(
                        letter = letter,
                        isFound = index < found,
                        isCurrent = index == found,
                        hidden = hideLetters && index >= found,
                        color = slotColors[index],
                        size = slotSize,
                    )
                }
            }
        }
        Text(
            text = "🔊",
            fontSize = 26.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun LetterSlot(letter: Letter, isFound: Boolean, isCurrent: Boolean, hidden: Boolean, color: Color, size: Dp) {
    val scale by animateFloatAsState(
        targetValue = if (isFound) 1f else 0.9f,
        animationSpec = spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium),
        label = "slotScale",
    )
    val textColor by animateColorAsState(if (isFound) color else PendingLetterColor, label = "slotText")
    val background by animateColorAsState(
        if (isFound) lerp(color, Color.White, 0.85f) else PendingSlotColor,
        label = "slotBackground",
    )
    val pulse = rememberInfiniteTransition(label = "current").animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulse",
    )
    val shape = RoundedCornerShape(size * 0.25f)
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .then(if (isCurrent) Modifier.border(4.dp, KidColors.Purple.copy(alpha = pulse.value), shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (!hidden) Text(
            text = letter.upper,
            color = textColor,
            style = TextStyle(fontSize = size.toSp(0.62f), fontWeight = FontWeight.Black),
        )
    }
}

@Composable
private fun ChoiceButton(
    letter: Letter,
    color: Color,
    dimmed: Boolean,
    shakeSignal: Int,
    highlighted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeSignal) { if (shakeSignal > 0) shake.shake(amplitude = 12f) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            highlighted -> 1.1f
            pressed -> 0.85f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.4f),
        label = "choiceScale",
    )
    val alpha by animateFloatAsState(if (dimmed) 0.35f else 1f, label = "choiceAlpha")
    val shape = RoundedCornerShape(percent = 28)

    BoxWithConstraints(
        modifier
            .graphicsLayer {
                translationX = shake.value.dp.toPx()
                scaleX = scale
                scaleY = scale
            }
            .alpha(alpha)
            .shadow(if (dimmed) 0.dp else 6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.25f), color)))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                enabled = enabled && !dimmed,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter.upper,
            color = Color.White,
            style = TextStyle(
                fontSize = min(maxWidth, maxHeight).toSp(0.55f),
                fontWeight = FontWeight.Black,
                shadow = TextDropShadow,
            ),
        )
    }
}

/** Mistakes left before the word starts over: red hearts are left, white ones are used up. */
@Composable
private fun Hearts(total: Int, lost: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { index ->
            val alive = index < total - lost
            val scale by animateFloatAsState(
                targetValue = if (alive) 1f else 0.75f,
                animationSpec = spring(dampingRatio = 0.3f),
                label = "heart",
            )
            Text(
                text = if (alive) "❤️" else "🤍",
                fontSize = 26.sp,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
    }
}

/** Plays [items] and returns once they finished. Cancelling doesn't stop the speech. */
private suspend fun SpeechPlayer.playAndWait(items: List<SpeechItem>) {
    if (items.isEmpty()) return
    suspendCancellableCoroutine { cont -> play(items) { if (cont.isActive) cont.resume(Unit) } }
}

private suspend fun Animatable<Float, *>.shake(amplitude: Float) {
    repeat(3) {
        animateTo(amplitude, tween(50))
        animateTo(-amplitude, tween(50))
    }
    animateTo(0f, tween(50))
}

/** A faint lock in the corner: holding it for [PARENT_HOLD_MS] dismisses the lock screen. */
@Composable
private fun ParentExitButton(modifier: Modifier, onExit: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnExit by rememberUpdatedState(onExit)
    Box(
        modifier
            .padding(12.dp)
            .size(52.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.15f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val hold = scope.launch {
                        progress.animateTo(1f, tween(PARENT_HOLD_MS, easing = LinearEasing))
                        currentOnExit()
                    }
                    waitForUpOrCancellation()
                    hold.cancel()
                    scope.launch { progress.snapTo(0f) }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (progress.value > 0f) {
            CircularProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.fillMaxSize(),
                color = Color.White,
                strokeWidth = 4.dp,
                trackColor = Color.Transparent,
            )
        }
        Text("🔒", fontSize = 22.sp, modifier = Modifier.alpha(0.5f))
    }
}

@Composable
private fun Dp.toSp(fraction: Float) = with(LocalDensity.current) { (this@toSp * fraction).toSp() }

package com.decio.plaza

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Stable
class FullscreenSliders(context: Context) {
    enum class Kind { Brightness, Volume }

    private val activity = context as? Activity
    private val audio = context.getSystemService(AudioManager::class.java)
    private val maxVolume = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1

    var active by mutableStateOf<Kind?>(null)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    var touchedAt by mutableStateOf(0L)
        private set
    var shown by mutableStateOf<Kind?>(null)
        private set

    fun begin(kind: Kind): Boolean {
        if (kind == Kind.Volume && (audio == null || audio.isVolumeFixed)) return false
        level = when (kind) {
            Kind.Brightness -> currentBrightness()
            Kind.Volume -> audio!!.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
        }
        active = kind
        shown = kind
        touchedAt = System.nanoTime()
        return true
    }

    fun move(fraction: Float) {
        val kind = active ?: return
        level = (level + fraction).coerceIn(0f, 1f)
        touchedAt = System.nanoTime()
        when (kind) {
            Kind.Brightness -> setBrightness(level)
            Kind.Volume -> {
                val step = (level * maxVolume).roundToInt()
                if (step != audio?.getStreamVolume(AudioManager.STREAM_MUSIC)) audio?.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
            }
        }
    }

    fun end() {
        if (active == Kind.Volume) level = (audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0).toFloat() / maxVolume
        active = null
        touchedAt = System.nanoTime()
    }

    fun hide() { if (active == null) shown = null }

    private fun currentBrightness(): Float {
        val own = activity?.window?.attributes?.screenBrightness ?: -1f
        if (own >= 0f) return toSlider(own)
        val system = runCatching { Settings.System.getInt(activity?.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
        return toSlider(((system - 1) / 254f).coerceIn(0f, 1f))
    }

    private fun setBrightness(slider: Float) {
        val window = activity?.window ?: return
        window.attributes = window.attributes.apply { screenBrightness = fromSlider(slider).coerceAtLeast(0.002f) }
    }

    fun releaseBrightness() {
        val window = activity?.window ?: return
        window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
    }
}

private const val CurveR = 0.5f
private const val CurveA = 0.17883277f
private const val CurveB = 0.28466892f
private const val CurveC = 0.55991073f

internal fun toSlider(linear: Float): Float {
    val n = linear.coerceIn(0f, 1f) * 12f
    val g = if (n <= 1f) sqrt(n) * CurveR else CurveA * ln(n - CurveB) + CurveC
    return g.coerceIn(0f, 1f)
}

internal fun fromSlider(slider: Float): Float {
    val g = slider.coerceIn(0f, 1f)
    val n = if (g <= CurveR) (g / CurveR) * (g / CurveR) else exp((g - CurveC) / CurveA) + CurveB
    return (n / 12f).coerceIn(0f, 1f)
}

private const val SwipeRangeShare = 0.4f
private const val SideShare = 0.25f
private val EdgeGuard = 28.dp
private const val ExitDistancePx = 120f
private const val ExitFlick = 1400f

@Composable
fun rememberFullscreenSliders(): FullscreenSliders {
    val context = LocalContext.current
    val sliders = remember(context) { FullscreenSliders(context) }
    DisposableEffect(sliders) { onDispose { sliders.releaseBrightness() } }
    LaunchedEffect(sliders.touchedAt, sliders.active) {
        if (sliders.active == null && sliders.shown != null) { delay(700); sliders.hide() }
    }
    return sliders
}

fun Modifier.fullscreenGestures(
    sliders: FullscreenSliders,
    onPull: (Float) -> Unit,
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit = {},
) = pointerInput(sliders) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val guard = EdgeGuard.toPx()
        if (down.position.y < guard || down.position.y > size.height - guard) return@awaitEachGesture
        val x = down.position.x / size.width
        val kind = when {
            x < SideShare -> FullscreenSliders.Kind.Brightness
            x > 1f - SideShare -> FullscreenSliders.Kind.Volume
            else -> null
        }
        var over = 0f
        val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop -> change.consume(); over = overSlop } ?: return@awaitEachGesture
        val range = (size.height * SwipeRangeShare).coerceAtLeast(1f)
        if (kind != null && sliders.begin(kind)) {
            sliders.move(-over / range)
            try {
                verticalDrag(start.id) { change -> sliders.move(-change.positionChange().y / range); change.consume() }
            } finally {
                sliders.end()
            }
        } else {
            val tracker = VelocityTracker()
            tracker.addPosition(start.uptimeMillis, start.position)
            var pulled = over.coerceAtLeast(0f)
            var total = over
            onPull(pulled)
            val finished = verticalDrag(start.id) { change ->
                tracker.addPosition(change.uptimeMillis, change.position)
                total += change.positionChange().y
                pulled = (pulled + change.positionChange().y).coerceAtLeast(0f)
                onPull(pulled)
                change.consume()
            }
            onPull(0f)
            if (finished) {
                val velocity = tracker.calculateVelocity().y
                if (pulled > ExitDistancePx || velocity > ExitFlick) onSwipeDown()
                else if (-total > ExitDistancePx || velocity < -ExitFlick) onSwipeUp()
            }
        }
    }
}

@Composable
fun BoxScope.SliderLevel(sliders: FullscreenSliders) {
    val reduced = rememberReducedMotion()
    val kind = sliders.shown
    val alpha by animateFloatAsState(
        if (kind != null) 1f else 0f,
        if (reduced) tween(0) else tween(if (kind != null) 120 else 260, easing = Motion.Emphasized),
        label = "sliderLevel",
    )
    var side by remember { mutableStateOf(FullscreenSliders.Kind.Brightness) }
    if (kind != null) side = kind
    if (alpha <= 0f) return
    val level = sliders.level
    val icon = when (side) {
        FullscreenSliders.Kind.Brightness -> when {
            level < 0.34f -> Icons.Rounded.BrightnessLow
            level < 0.67f -> Icons.Rounded.BrightnessMedium
            else -> Icons.Rounded.BrightnessHigh
        }
        FullscreenSliders.Kind.Volume -> when {
            level <= 0f -> Icons.AutoMirrored.Rounded.VolumeOff
            level < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
            else -> Icons.AutoMirrored.Rounded.VolumeUp
        }
    }
    Column(
        Modifier
            .align(if (side == FullscreenSliders.Kind.Brightness) Alignment.CenterStart else Alignment.CenterEnd)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = 40.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.width(6.dp).height(132.dp).drawBehind {
                val r = androidx.compose.ui.geometry.CornerRadius(size.width / 2f)
                drawRoundRect(Color.White.copy(alpha = 0.28f), cornerRadius = r)
                val h = size.height * level
                drawRoundRect(Color.White, topLeft = Offset(0f, size.height - h), size = Size(size.width, h), cornerRadius = r)
            },
        )
        Spacer(Modifier.height(10.dp))
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

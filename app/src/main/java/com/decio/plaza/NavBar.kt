package com.decio.plaza

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

internal val NavHeight = 62.dp
internal val NavWidth = 328.dp
private fun selectedTabWeight(tabs: Int) = if (tabs > 4) 3.5f else 2.2f
internal val PlaySlotWidth = 102.dp
internal val SeekSlotWidth = 51.dp
internal val BarPadding = 6.dp
internal val PlayerBarPadding = 5.dp
private val BarGap = 4.dp
internal val PlayerBarGap = 5.dp
internal val CompactBarWidth = PlayerBarPadding * 2 + SideSlotWidth * 2 + SeekSlotWidth * 2 + PlaySlotWidth + PlayerBarGap * 4
internal val PlayerRowHeight = 67.dp
internal val PlayerProgressRoom = 8.dp
internal val PlayerTopRoom = PlayerProgressRoom
internal val PlayerBarHeight = PlayerTopRoom + PlayerRowHeight + PlayerProgressRoom
internal val PlayerBarLift = 36.dp
internal val PlayerBarRaise = PlayerBarLift + PlayerBarHeight - NavHeight
private val PlayerIconSize = 26.dp

private const val TabExitStagger = 0.04f
private const val TabExitSpan = 0.25f
private const val PillTravelStart = 0.06f
private const val PillTravelEnd = 0.7f
private const val PlayEnterStart = 0.28f
private const val SeekEnterStart = 0.34f
private const val KeyEnterStart = 0.4f
private const val ControlEnterSpan = 0.45f
private const val NarrowStart = 0.1f
private const val NarrowEnd = 0.75f
private const val GrowStart = 0.2f
private const val GrowEnd = 0.85f
private const val LiftStart = 0.22f
private const val LiftEnd = 0.92f
private const val LiftOvershoot = 1.1f
private const val BarBurstWindowMs = 700L

@Composable
internal fun NavPill(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    player: PlayerState,
    morph: PlayerMorph,
    controlsActive: Boolean,
    bar: PlayerBarState,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    shorts: () -> Float = { 0f },
    tabsEnabled: Boolean = true,
) {
    val c = MaterialTheme.colorScheme
    val view = LocalView.current
    val reduced = rememberReducedMotion()
    SideEffect { bar.reduced = reduced }
    val density = LocalDensity.current
    val maxBarWidth = with(density) { (LocalConfiguration.current.screenWidthDp.dp - 32.dp).toPx() }
    val pip = LocalPictureInPicture.current
    val scope = rememberCoroutineScope()
    val gate = { barGate(morph.progress.value) }
    val onPick: (BarTool) -> Unit = { tool -> pickTool(tool, bar, player, pip, onFullscreen) }
    val tools = barTools(player, pip)
    val hasChapters = !player.details?.chapters.isNullOrEmpty()
    SideEffect { bar.tools = tools; bar.hasChapters = hasChapters }
    val sheets = rememberStoryboardSheets(player)
    val rowScale = with(density) { (maxBarWidth / CompactBarWidth.toPx()).coerceAtMost(1f) }
    val anchors = remember { BarAnchors() }
    val burst = remember { BarBurst() }
    val played = rememberPlayedFraction(player)
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale = animateFloatAsState(if (playPressed && !reduced) 0.94f else 1f, spring(dampingRatio = 0.6f, stiffness = 1400f), label = "playPress")

    val currentSelected by androidx.compose.runtime.rememberUpdatedState(selected)
    val currentOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
    Box(modifier.widthIn(max = NavWidth).height(NavHeight).fillMaxWidth().onPlaced { anchors.outer = it }) {
        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val full = constraints.maxWidth
                    val compact = CompactBarWidth.toPx().coerceAtMost(maxBarWidth)
                    val p = morph.progress.value
                    val t = FastOutSlowInEasing.transform(ramp(p, NarrowStart, NarrowEnd))
                    val restW = lerpF(full.toFloat(), compact, t)
                    val g = FastOutSlowInEasing.transform(ramp(p, GrowStart, GrowEnd))
                    val restH = lerpF(constraints.maxHeight.toFloat(), PlayerBarHeight.toPx(), g)
                    val size = playerBarSize(bar, player, restW, restH, maxBarWidth, barGate(p))
                    val w = size.width.roundToInt()
                    val h = size.height.roundToInt()
                    anchors.fullWidth = full
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    val below = playerBarBelow(bar, barGate(p)).roundToInt()
                    layout(full, constraints.maxHeight) { placeable.place((full - w) / 2, constraints.maxHeight - h + below) }
                }
                .graphicsLayer {
                    val p = morph.progress.value
                    translationY = -PlayerBarLift.toPx() * backOut(ramp(p, LiftStart, LiftEnd), LiftOvershoot) -
                        playerBarScrubLift(bar, barGate(p))
                    shape = playerBarShape(bar, size, barGate(p))
                    clip = true
                    shadowElevation = playerBarElevation(bar, barGate(p)) * (1f - shortsBarFade(shorts()))
                    ambientShadowColor = Color.Black
                    spotShadowColor = Color.Black
                }
                .drawBehind {
                    val shown = 1f - shortsBarFade(shorts())
                    drawRect(c.surfaceVariant, alpha = shown)
                }
                .playerBarGestures(bar, player, enabled = controlsActive, view = view, gate = gate, onPick = onPick),
        ) {
          CompositionLocalProvider(LocalContentColor provides c.onSurfaceVariant) {
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val below = playerBarBelow(bar, gate()).roundToInt()
                        val h = (constraints.maxHeight - below).coerceAtLeast(0)
                        val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, h))
                        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
                    }
                    .onPlaced { anchors.bar = it }
                    .drawBehind {
                        val p = morph.progress.value
                        if (p <= 0f) return@drawBehind
                        val rect = anchors.pillRect(selected, p, playScale.value) ?: return@drawBehind
                        val shown = 1f - ramp(bar.scrub.value, 0f, 0.3f)
                        if (shown <= 0f) return@drawBehind
                        drawRoundRect(c.primary, rect.topLeft, rect.size, CornerRadius(rect.height / 2f), alpha = shown)
                    },
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .layout { measurable, constraints ->
                            val full = anchors.fullWidth.coerceAtLeast(constraints.maxWidth)
                            val tabs = measurable.measure(Constraints.fixed(full, constraints.maxHeight))
                            layout(constraints.maxWidth, constraints.maxHeight) { tabs.place((constraints.maxWidth - full) / 2, 0) }
                        }
                        .padding(BarPadding),
                    horizontalArrangement = Arrangement.spacedBy(BarGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val shown = Tab.entries.filter { (it != Tab.Shorts || ShortsSetting.enabled) && (it != Tab.Search || !SearchPlacement.top) }
                    shown.forEachIndexed { i, t ->
                        val active = t == selected
                        val spec = if (reduced) snap<Float>()
                        else tween(260, easing = Motion.Emphasized)
                        val labelColor by animateColorAsState(
                            if (active) c.onPrimary else c.onSurfaceVariant,
                            if (reduced) snap() else tween(220, easing = Motion.Emphasized), label = "tabContent",
                        )
                        val pillColor by animateColorAsState(
                            if (active) c.primary else c.primary.copy(alpha = 0f),
                            if (reduced) snap() else tween(220, easing = Motion.Emphasized), label = "tabPill",
                        )
                        val weight by animateFloatAsState(if (active) selectedTabWeight(shown.size) else 1f, spec, label = "tabWeight")
                        val interaction = remember(t) { MutableInteractionSource() }
                        Box(
                            Modifier
                                .weight(weight.coerceAtLeast(0.75f))
                                .height(50.dp)
                                .onPlaced { anchors.tabs[t.ordinal] = it }
                                .graphicsLayer {
                                    val k = ramp(morph.progress.value, i * TabExitStagger, TabExitSpan + i * TabExitStagger)
                                    val sp = shorts()
                                    val d = shortsTabDrop(sp, i)
                                    alpha = (1f - k) * (if (i == 0) 1f - shortsHomeFade(sp) else 1f - d)
                                    translationY = 14.dp.toPx() * k + 16.dp.toPx() * d
                                    scaleX = (1f - 0.4f * k) * (1f - 0.15f * d)
                                    scaleY = scaleX
                                }
                                .then(
                                    if (controlsActive || !tabsEnabled) Modifier else Modifier.clickable(interactionSource = interaction, indication = null) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                        onSelect(t)
                                    },
                                )
                                .drawBehind {
                                    if (morph.progress.value <= 0f) drawRoundRect(pillColor, cornerRadius = CornerRadius(size.height / 2f))
                                },
                        ) {
                            CompositionLocalProvider(LocalContentColor provides labelColor) {
                                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (active) t.selectedIcon else t.icon, contentDescription = tr(t.label), modifier = Modifier.size(22.dp))
                                    AnimatedVisibility(
                                        visible = active,
                                        enter = if (reduced) fadeIn(snap()) else fadeIn(tween(160, easing = Motion.Emphasized)) + expandHorizontally(tween(200, easing = Motion.Emphasized)),
                                        exit = if (reduced) fadeOut(snap()) else fadeOut(tween(90)) + shrinkHorizontally(tween(160, easing = Motion.Emphasized)),
                                    ) {
                                        Text(tr(t.label), modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }

                val scrubFade = Modifier.graphicsLayer { alpha = 1f - ramp(bar.scrub.value, 0f, 0.45f) }
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = PlayerProgressRoom)
                        .requiredWidth(CompactBarWidth)
                        .heightIn(max = PlayerRowHeight)
                        .fillMaxHeight()
                        .graphicsLayer { scaleX = rowScale; scaleY = rowScale; transformOrigin = TransformOrigin(0.5f, 1f) }
                        .padding(PlayerBarPadding),
                    horizontalArrangement = Arrangement.spacedBy(PlayerBarGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BarAudioOnly(player, enabled = controlsActive, modifier = Modifier.barEnter(morph, KeyEnterStart).then(scrubFade))
                    SeekButton(-1, player, morph, anchors, burst, controlsActive, Modifier.width(SeekSlotWidth).then(scrubFade))
                    PlaySlot(player, morph, anchors, playInteraction, playScale, controlsActive, Modifier.width(PlaySlotWidth))
                    SeekButton(1, player, morph, anchors, burst, controlsActive, Modifier.width(SeekSlotWidth).then(scrubFade))
                    BarKey(bar, enabled = controlsActive, modifier = Modifier.barEnter(morph, KeyEnterStart).then(scrubFade))
                }
                BarProgress(bar, player, played, gate)
                if (bar.cardShown) BarCard(bar, player, gate, onPick)
                if (bar.panelShown) BarPanelContent(bar, player, gate, scope, sheets)
            }
          }
        }
        BurstBubble(burst, anchors)
        ScrubOverlay(bar, player, sheets, gate) { anchors.rect(anchors.bar, within = anchors.outer) }
    }
}

private class BarAnchors {
    var outer: LayoutCoordinates? = null
    var bar: LayoutCoordinates? = null
    var fullWidth = 0
    val tabs = arrayOfNulls<LayoutCoordinates>(Tab.entries.size)
    val controls = arrayOfNulls<LayoutCoordinates>(3)
    var playIcon: LayoutCoordinates? = null

    fun rect(child: LayoutCoordinates?, within: LayoutCoordinates? = bar): Rect? {
        val b = within ?: return null
        val c = child ?: return null
        if (!b.isAttached || !c.isAttached) return null
        return b.localBoundingBoxOf(c, clipBounds = false)
    }

    fun pillRect(selected: Tab, p: Float, pressScale: Float): Rect? {
        val from = rect(tabs[selected.ordinal]) ?: return null
        val to = rect(controls[1]) ?: return null
        val t = FastOutSlowInEasing.transform(ramp(p, PillTravelStart, PillTravelEnd))
        val r = lerpRect(from, to, t)
        val stretch = sin(PI * t).toFloat()
        val w = r.width * (1f + 0.14f * stretch) * pressScale
        val h = r.height * (1f - 0.08f * stretch) * pressScale
        return Rect(Offset(r.center.x - w / 2f, r.center.y - h / 2f), Size(w, h))
    }
}

@Composable
private fun rememberPlayedFraction(player: PlayerState): Animatable<Float, *> {
    val fraction = remember { Animatable(0f) }
    val reduced = rememberReducedMotion()
    LaunchedEffect(player) {
        snapshotFlow {
            if (player.durationMs > 0) (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f
        }.collect { target ->
            if (reduced || abs(target - fraction.value) < 0.01f) fraction.snapTo(target)
            else launch { fraction.animateTo(target, spring(dampingRatio = 0.8f, stiffness = 380f)) }
        }
    }
    return fraction
}

private fun Modifier.barEnter(morph: PlayerMorph, start: Float) = graphicsLayer {
    val p = morph.progress.value
    val e = Motion.Pop.transform(ramp(p, start, start + ControlEnterSpan))
    alpha = ramp(p, start, start + 0.18f)
    translationY = 16.dp.toPx() * (1f - e)
    scaleX = 0.6f + 0.4f * e
    scaleY = scaleX
}

@Composable
private fun PlaySlot(
    player: PlayerState,
    morph: PlayerMorph,
    anchors: BarAnchors,
    interaction: MutableInteractionSource,
    pressScale: androidx.compose.runtime.State<Float>,
    enabled: Boolean,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val view = LocalView.current
    val playing = player.isPlaying
    val painter = rememberVectorPainter(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow)
    val label = if (playing) tr("Pause") else tr("Play")
    Box(
        modifier
            .fillMaxHeight()
            .onPlaced { anchors.controls[1] = it }
            .then(
                if (!enabled) Modifier else Modifier.clickable(interactionSource = interaction, indication = null) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    player.togglePlay()
                },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(PlayerIconSize)
                .onPlaced { anchors.playIcon = it }
                .barEnter(morph, PlayEnterStart)
                .graphicsLayer { scaleX *= pressScale.value; scaleY *= pressScale.value }
                .squishOn(playing)
                .drawBehind { with(painter) { draw(size, colorFilter = ColorFilter.tint(c.onPrimary)) } },
        )
    }
}

@Composable
private fun SeekButton(
    side: Int,
    player: PlayerState,
    morph: PlayerMorph,
    anchors: BarAnchors,
    burst: BarBurst,
    enabled: Boolean,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    val spin = remember { Animatable(0f) }
    Box(
        modifier
            .fillMaxHeight()
            .onPlaced { anchors.controls[if (side < 0) 0 else 2] = it }
            .barEnter(morph, SeekEnterStart)
            .pressable(enabled = enabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                burst.tap(side, player.seekBy(side * 10_000L))
                if (!reduced) scope.launch { spin.animateTo(0f, keyframes { durationMillis = 420; side * 50f at 150 }) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (side < 0) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
            contentDescription = if (side < 0) "Back 10 seconds" else "Forward 10 seconds",
            tint = c.onSurface,
            modifier = Modifier.size(PlayerIconSize).graphicsLayer { rotationZ = spin.value },
        )
    }
}

@Stable
private class BarBurst {
    var side by mutableIntStateOf(0)
    var seconds by mutableIntStateOf(0)
    var taps by mutableIntStateOf(0)
    var active by mutableStateOf(false)

    fun tap(tappedSide: Int, movedMs: Long) {
        if (!active || side != tappedSide) { side = tappedSide; seconds = 0 }
        seconds += ((abs(movedMs) + 500) / 1000).toInt()
        taps++
        active = true
    }
}

@Composable
private fun BurstBubble(burst: BarBurst, anchors: BarAnchors) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    LaunchedEffect(burst.taps) {
        if (burst.taps == 0) return@LaunchedEffect
        delay(BarBurstWindowMs)
        burst.active = false
    }
    if (burst.side == 0) return
    val alpha by animateFloatAsState(
        if (burst.active) 1f else 0f,
        tween(if (reduced) 0 else if (burst.active) 140 else 220, easing = Motion.Emphasized), label = "burstAlpha",
    )
    val scale by animateFloatAsState(
        if (burst.active || reduced) 1f else 0.85f,
        if (burst.active) spring(dampingRatio = 0.5f, stiffness = 500f) else tween(220, easing = Motion.Emphasized), label = "burstScale",
    )
    val squish = remember { Animatable(1f) }
    LaunchedEffect(burst.taps) {
        if (burst.taps <= 1 || reduced) return@LaunchedEffect
        squish.animateTo(1f, keyframes { durationMillis = 420; 1.12f at 120; 0.97f at 270 })
    }
    val side = burst.side
    Row(
        Modifier
            .layout { measurable, _ ->
                val bubble = measurable.measure(Constraints())
                layout(0, 0) {
                    val button = anchors.rect(anchors.controls[if (side < 0) 0 else 2], within = anchors.outer)
                    val x = (button?.center?.x ?: 0f) - bubble.width / 2f
                    val top = (button?.top ?: 0f) - PlayerBarPadding.toPx()
                    bubble.place(x.roundToInt(), (top - bubble.height - 10.dp.toPx()).roundToInt())
                }
            }
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale * squish.value
                scaleY = scale * (2f - squish.value)
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            }
            .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.18f))
            .background(c.surfaceContainerHighest, CircleShape)
            .height(38.dp)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (side < 0) "−" else "+", color = c.primary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Spacer(Modifier.width(2.dp))
        RollingText("${burst.seconds}", c.onSurface, up = true, fontSize = 16.sp)
    }
}

private fun backOut(t: Float, tension: Float): Float {
    if (t <= 0f) return 0f
    if (t >= 1f) return 1f
    val u = t - 1f
    return 1f + u * u * ((tension + 1f) * u + tension)
}

private fun barGate(progress: Float) = ramp(progress, 0.85f, 1f)

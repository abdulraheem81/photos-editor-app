package com.example.photoeditor3dlut.desktop.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import kotlin.math.abs
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.photoeditor3dlut.desktop.Histogram
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// =====================================================================================
//  Palette & theme
// =====================================================================================

object Studio {
    val Bg = Color(0xFF06060B)
    val BgDeep = Color(0xFF030306)
    val Violet = Color(0xFF8B5CF6)
    val Indigo = Color(0xFF6366F1)
    val Cyan = Color(0xFF22D3EE)
    val Pink = Color(0xFFF472B6)
    val Amber = Color(0xFFFBBF24)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val GlassTop = Color.White.copy(alpha = 0.085f)
    val GlassBottom = Color.White.copy(alpha = 0.025f)

    val AccentBrush: Brush = Brush.linearGradient(listOf(Violet, Indigo, Cyan))
    val AccentBrushH: Brush = Brush.horizontalGradient(listOf(Violet, Indigo, Cyan))
    val HotBrush: Brush = Brush.linearGradient(listOf(Pink, Violet, Cyan))
    val GlassFill: Brush = Brush.verticalGradient(listOf(GlassTop, GlassBottom))
    val GlassStroke: Brush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.05f),
            Violet.copy(alpha = 0.25f)
        )
    )

    /** Track gradients for "physical" sliders. */
    val WarmthTrack: Brush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFFE5E7EB), Color(0xFFF59E0B)))
    val TintTrack: Brush = Brush.horizontalGradient(listOf(Color(0xFF22C55E), Color(0xFFE5E7EB), Color(0xFFD946EF)))
    val ExposureTrack: Brush = Brush.horizontalGradient(listOf(Color(0xFF111827), Color(0xFF9CA3AF), Color(0xFFFFFFFF)))
    val SaturationTrack: Brush = Brush.horizontalGradient(listOf(Color(0xFF9CA3AF), Color(0xFFF43F5E), Color(0xFFA855F7)))
    val HueTrack: Brush = Brush.horizontalGradient(
        listOf(Color(0xFFFF3B3B), Color(0xFFFFD43B), Color(0xFF3BFF6B), Color(0xFF3BE7FF), Color(0xFF3B5BFF), Color(0xFFE23BFF), Color(0xFFFF3B3B))
    )
}

@Composable
fun StudioTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Studio.Violet,
            onPrimary = Color.White,
            secondary = Studio.Cyan,
            tertiary = Studio.Pink,
            background = Studio.Bg,
            surface = Color(0xFF0E0E16),
            surfaceVariant = Color(0xFF17172A),
            onBackground = Studio.TextPrimary,
            onSurface = Studio.TextPrimary,
            onSurfaceVariant = Studio.TextSecondary,
            outline = Color.White.copy(alpha = 0.12f)
        ),
        typography = base.copy(
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            labelSmall = base.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
        ),
        content = content
    )
}

// =====================================================================================
//  Lighting & materials
// =====================================================================================

/** Living background: drifting aurora light sources over a fine dot grid with a soft floor shadow. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing)),
        label = "phase"
    )
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Studio.Bg, Studio.BgDeep)))
            .drawWithCache {
                val step = 26.dp.toPx()
                val dots = ArrayList<Offset>()
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) {
                        dots.add(Offset(x, y)); x += step
                    }
                    y += step
                }
                val dotWidth = 1.6.dp.toPx()
                onDrawBehind {
                    val w = size.width
                    val h = size.height
                    val m = max(w, h)
                    fun light(color: Color, cx: Float, cy: Float, radius: Float) {
                        val center = Offset(cx, cy)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(color, color.copy(alpha = color.alpha * 0.35f), Color.Transparent),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                    }
                    light(Studio.Violet.copy(alpha = 0.34f), w * (0.18f + 0.12f * sin(phase)), h * (0.12f + 0.08f * cos(phase * 2)), m * 0.60f)
                    light(Studio.Cyan.copy(alpha = 0.20f), w * (0.88f + 0.08f * cos(phase)), h * (0.38f + 0.12f * sin(phase)), m * 0.50f)
                    light(Studio.Pink.copy(alpha = 0.16f), w * (0.50f + 0.30f * sin(phase + 2f)), h * (0.98f + 0.04f * cos(phase * 3)), m * 0.62f)
                    light(Studio.Indigo.copy(alpha = 0.12f), w * (0.40f + 0.25f * cos(phase * 1.5f)), h * (0.55f + 0.10f * sin(phase * 0.5f)), m * 0.45f)
                    drawPoints(dots, PointMode.Points, Color.White.copy(alpha = 0.045f), strokeWidth = dotWidth, cap = StrokeCap.Round)
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                            startY = h * 0.45f,
                            endY = h
                        )
                    )
                }
            },
        content = content
    )
}

/** Soft neon halo drawn outside the element bounds. */
fun Modifier.neonGlow(
    color: Color,
    radius: Dp = 18.dp,
    corner: Dp = 24.dp,
    strength: Float = 1f
): Modifier = this.drawBehind {
    if (strength <= 0.01f || color.alpha <= 0.01f) return@drawBehind
    val r = radius.toPx()
    val cr = corner.toPx()
    val steps = 9
    for (i in steps downTo 1) {
        val f = i / steps.toFloat()
        val spread = r * f
        drawRoundRect(
            color = color.copy(alpha = (color.alpha * strength * (1f - f) * 0.20f).coerceIn(0f, 1f)),
            topLeft = Offset(-spread, -spread),
            size = Size(size.width + spread * 2, size.height + spread * 2),
            cornerRadius = CornerRadius(cr + spread, cr + spread)
        )
    }
}

/** Frosted glass material: translucent body, light-catching rim, specular top sheen. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), sheen: Boolean = true): Modifier =
    this
        .clip(shape)
        .background(Studio.GlassFill)
        .then(
            if (sheen) Modifier.drawBehind {
                val sheenH = min(size.height, 56.dp.toPx())
                drawRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), endY = sheenH),
                    size = Size(size.width, sheenH)
                )
            } else Modifier
        )
        .border(1.dp, Studio.GlassStroke, shape)

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    glow: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Column(
        modifier
            .neonGlow(glow, radius = 22.dp, corner = corner, strength = 0.8f)
            .glass(shape)
            .padding(contentPadding),
        content = content
    )
}

// =====================================================================================
//  Controls
// =====================================================================================

@Composable
fun GradientTitle(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.titleLarge) {
    Text(text, modifier = modifier, style = style.copy(brush = Studio.HotBrush), maxLines = 1)
}

@Composable
fun GlowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    primary: Boolean = true,
    loading: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.95f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    val shine by rememberInfiniteTransition(label = "shine").animateFloat(
        initialValue = -0.6f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "shineX"
    )
    val shape = RoundedCornerShape(18.dp)
    val contentAlpha = if (enabled) 1f else 0.38f
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            }
            .then(
                if (primary) Modifier.neonGlow(Studio.Violet, 16.dp, 18.dp, if (!enabled) 0f else if (pressed) 1.2f else 0.75f)
                else Modifier
            )
            .clip(shape)
            .background(if (primary) Studio.AccentBrush else Studio.GlassFill)
            .border(
                1.dp,
                if (primary) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.05f)))
                else Studio.GlassStroke,
                shape
            )
            .drawWithContent {
                drawContent()
                if (primary && enabled) {
                    val x = size.width * shine
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                            start = Offset(x - size.width * 0.35f, 0f),
                            end = Offset(x, size.height)
                        )
                    )
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                onClick = onClick
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun IconOrb(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 44.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.5f), label = "orb")
    val glowStrength by animateFloatAsState(if (active) 1f else 0f, tween(300), label = "orbGlow")
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.35f
            }
            .neonGlow(Studio.Violet, 14.dp, size / 2, glowStrength)
            .clip(CircleShape)
            .background(if (active) Studio.AccentBrush else Studio.GlassFill)
            .border(1.dp, Studio.GlassStroke, CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = if (active) Color.White else Studio.TextPrimary, modifier = Modifier.size(size * 0.46f))
    }
}

/** Orb that reports press & hold (e.g. "hold to see original"). */
@Composable
fun HoldOrb(
    icon: ImageVector,
    contentDescription: String?,
    onHoldChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 44.dp
) {
    var held by remember { mutableStateOf(false) }
    val onHold by rememberUpdatedState(onHoldChange)
    val scale by animateFloatAsState(if (held) 0.9f else 1f, spring(dampingRatio = 0.5f), label = "hold")
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.35f
            }
            .neonGlow(Studio.Cyan, 14.dp, size / 2, if (held) 1f else 0f)
            .clip(CircleShape)
            .background(if (held) Studio.AccentBrush else Studio.GlassFill)
            .border(1.dp, Studio.GlassStroke, CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onPress = {
                    held = true
                    onHold(true)
                    tryAwaitRelease()
                    held = false
                    onHold(false)
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = Studio.TextPrimary, modifier = Modifier.size(size * 0.46f))
    }
}

data class TabItem(val label: String, val icon: ImageVector? = null)

/** Glass pill tabs with a sliding, glowing light indicator. */
@Composable
fun SegmentedTabs(
    items: List<TabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    compact: Boolean = false
) {
    val shape = RoundedCornerShape(height / 2)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .glass(shape, sheen = false)
    ) {
        val itemWidth = maxWidth / items.size.coerceAtLeast(1)
        val indicatorX by animateDpAsState(
            itemWidth * selectedIndex,
            spring(dampingRatio = 0.72f, stiffness = 420f),
            label = "indicator"
        )
        Box(
            Modifier
                .offset(x = indicatorX)
                .width(itemWidth)
                .fillMaxHeight()
                .padding(4.dp)
                .neonGlow(Studio.Violet, 12.dp, height / 2, 0.9f)
                .clip(RoundedCornerShape(height / 2))
                .background(Studio.AccentBrush)
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.25f), Color.Transparent), endY = size.height * 0.6f)
                    )
                }
        )
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val tint = if (selected) Color.White else Studio.TextSecondary
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    if (compact && item.icon != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(item.icon, null, tint = tint, modifier = Modifier.size(17.dp))
                            Text(item.label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.icon != null) {
                                Icon(item.icon, null, tint = tint, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                item.label,
                                color = tint,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Neon slider: glowing light trail from the neutral point, luminous thumb,
 * tap to jump, drag to scrub, double-tap to reset.
 */
@Composable
fun NeonSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    defaultValue: Float = range.start,
    track: Brush? = null,
    format: (Float) -> String = { v -> formatSigned(v - defaultValue, range) }
) {
    val current by rememberUpdatedState(value)
    val onChange by rememberUpdatedState(onValueChange)
    var dragging by remember { mutableStateOf(false) }
    val thumbScale by animateFloatAsState(if (dragging) 1.35f else 1f, spring(dampingRatio = 0.5f), label = "thumb")
    val changed = value != defaultValue
    val span = (range.endInclusive - range.start).takeIf { it != 0f } ?: 1f

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Studio.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(
                format(value),
                color = if (changed) Studio.Cyan else Studio.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (changed) Studio.Cyan.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable { onChange(defaultValue) }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pointerInput(range, defaultValue) {
                    val pad = 12.dp.toPx()
                    fun toValue(x: Float): Float {
                        val frac = ((x - pad) / (size.width - pad * 2).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        return range.start + frac * span
                    }
                    detectTapGestures(
                        onDoubleTap = { onChange(defaultValue) },
                        onTap = { pos -> onChange(toValue(pos.x)) }
                    )
                }
                .pointerInput(range) {
                    val pad = 12.dp.toPx()
                    fun toValue(x: Float): Float {
                        val frac = ((x - pad) / (size.width - pad * 2).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        return range.start + frac * span
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false }
                    ) { change, _ ->
                        change.consume()
                        onChange(toValue(change.position.x))
                    }
                }
        ) {
            val pad = 12.dp.toPx()
            val cy = size.height / 2
            val trackW = size.width - pad * 2
            val th = 4.dp.toPx()
            val vFrac = ((current - range.start) / span).coerceIn(0f, 1f)
            val dFrac = ((defaultValue - range.start) / span).coerceIn(0f, 1f)
            val vx = pad + trackW * vFrac
            val dx = pad + trackW * dFrac

            // Base track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.09f),
                topLeft = Offset(pad, cy - th / 2),
                size = Size(trackW, th),
                cornerRadius = CornerRadius(th, th)
            )
            if (track != null) {
                drawRoundRect(
                    brush = track,
                    topLeft = Offset(pad, cy - th / 2),
                    size = Size(trackW, th),
                    cornerRadius = CornerRadius(th, th),
                    alpha = 0.55f
                )
            }
            // Neutral tick
            drawCircle(Color.White.copy(alpha = 0.35f), radius = 2.dp.toPx(), center = Offset(dx, cy))

            // Light trail with glow
            val left = min(vx, dx)
            val right = max(vx, dx)
            if (right - left > 0.5f) {
                for (i in 3 downTo 1) {
                    val gh = th + i * 3.dp.toPx()
                    drawRoundRect(
                        brush = Studio.AccentBrushH,
                        topLeft = Offset(left, cy - gh / 2),
                        size = Size(right - left, gh),
                        cornerRadius = CornerRadius(gh, gh),
                        alpha = 0.10f
                    )
                }
                drawRoundRect(
                    brush = Studio.AccentBrushH,
                    topLeft = Offset(left, cy - th / 2),
                    size = Size(right - left, th),
                    cornerRadius = CornerRadius(th, th)
                )
            }
            // Thumb: halo, glass body, core light
            val r = 9.dp.toPx() * thumbScale
            val center = Offset(vx, cy)
            drawCircle(
                Brush.radialGradient(listOf(Studio.Violet.copy(alpha = 0.55f), Color.Transparent), center = center, radius = r * 2.4f),
                radius = r * 2.4f,
                center = center
            )
            drawCircle(Color.White, radius = r, center = center)
            drawCircle(
                Brush.radialGradient(listOf(Studio.Cyan, Studio.Violet), center = center, radius = r * 0.5f),
                radius = r * 0.42f,
                center = center
            )
        }
    }
}

fun formatSigned(delta: Float, range: ClosedFloatingPointRange<Float>): String {
    val span = range.endInclusive - range.start
    val pct = if (span <= 2.01f) (delta * 100f) else delta
    val rounded = kotlin.math.round(pct).toInt()
    return when {
        rounded > 0 -> "+$rounded"
        else -> "$rounded"
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(6.dp)
                .neonGlow(Studio.Cyan, 6.dp, 3.dp)
                .clip(CircleShape)
                .background(Studio.AccentBrush)
        )
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Studio.TextSecondary, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

// =====================================================================================
//  Looks
// =====================================================================================

/** Preset card with live thumbnail; the selected one gets an orbiting light border. */
@Composable
fun PresetCard(
    name: String,
    thumbnail: ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    locked: Boolean = false
) {
    val scale by animateFloatAsState(if (selected) 1.06f else 1f, spring(dampingRatio = 0.6f), label = "card")
    val angle by rememberInfiniteTransition(label = "orbit").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
        label = "angle"
    )
    val corner = 20.dp
    val shape = RoundedCornerShape(corner)
    Column(
        modifier
            .width(size + 8.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .neonGlow(Studio.Violet, 14.dp, corner, if (selected) 1f else 0f)
                .drawWithContent {
                    drawContent()
                    val stroke = if (selected) 2.5.dp.toPx() else 1.dp.toPx()
                    val cr = corner.toPx()
                    if (selected) {
                        val ring = Path().apply {
                            addRoundRect(RoundRect(Rect(Offset.Zero, this@drawWithContent.size), CornerRadius(cr, cr)))
                            addRoundRect(
                                RoundRect(
                                    Rect(stroke, stroke, this@drawWithContent.size.width - stroke, this@drawWithContent.size.height - stroke),
                                    CornerRadius(cr - stroke, cr - stroke)
                                )
                            )
                            fillType = PathFillType.EvenOdd
                        }
                        clipPath(ring) {
                            rotate(angle) {
                                val rad = this@drawWithContent.size.maxDimension
                                drawCircle(
                                    Brush.sweepGradient(listOf(Studio.Violet, Studio.Cyan, Studio.Pink, Studio.Amber, Studio.Violet)),
                                    radius = rad
                                )
                            }
                        }
                    } else {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.14f),
                            cornerRadius = CornerRadius(cr, cr),
                            style = Stroke(stroke)
                        )
                    }
                }
                .clip(shape)
                .background(Color(0xFF14141F))
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.25f))
                        )
                    )
            )
            if (locked) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .border(1.dp, Studio.Amber.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, "Pro look", tint = Studio.Amber, modifier = Modifier.size(11.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            name,
            color = if (selected) Studio.TextPrimary else Studio.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// =====================================================================================
//  Stage: before / after viewer with zoom & split compare
// =====================================================================================

/** Zoom & pan of the photo viewer, hoisted so it survives switching looks, tools, modes and photos. */
@Stable
class ViewerState(initialScale: Float = 1f, initialX: Float = 0f, initialY: Float = 0f) {
    var scale by mutableFloatStateOf(initialScale)
    var offset by mutableStateOf(Offset(initialX, initialY))

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    companion object {
        val Saver: Saver<ViewerState, List<Float>> = Saver(
            save = { listOf(it.scale, it.offset.x, it.offset.y) },
            restore = { ViewerState(it[0], it[1], it[2]) }
        )
    }
}

@Composable
fun rememberViewerState(): ViewerState = rememberSaveable(saver = ViewerState.Saver) { ViewerState() }

/** Normalized crop rectangle (0..1) in the oriented photo frame. */
@Immutable
data class CropBox(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f)

/**
 * The stage: shows the edited photo with zoom & pan ([state]), split before/after compare,
 * hold-to-see-original, and an interactive crop frame when [cropMode] is on.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CompareViewer(
    before: ImageBitmap?,
    after: ImageBitmap?,
    modifier: Modifier = Modifier,
    compare: Boolean = false,
    showOriginal: Boolean = false,
    busy: Boolean = false,
    @Suppress("UNUSED_PARAMETER") resetKey: Any? = null,
    state: ViewerState = rememberViewerState(),
    cropMode: Boolean = false,
    crop: CropBox = CropBox(),
    cropAspect: Float = 0f,
    onCropChange: (CropBox) -> Unit = {},
    emptyContent: @Composable BoxScope.() -> Unit = {}
) {
    var split by remember { mutableFloatStateOf(0.5f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val appear by animateFloatAsState(if (after != null) 1f else 0f, tween(700), label = "appear")
    val busyAlpha by animateFloatAsState(if (busy) 1f else 0f, tween(250), label = "busy")
    val sweep by rememberInfiniteTransition(label = "busySweep").animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )
    val shape = RoundedCornerShape(28.dp)
    val zoomEnabled = after != null && !compare && !cropMode

    Box(
        modifier
            .neonGlow(Studio.Violet.copy(alpha = 0.6f), 26.dp, 28.dp, 0.35f + 0.65f * appear)
            .clip(shape)
            .background(Brush.radialGradient(listOf(Color(0xFF15152A), Color(0xFF07070D))))
            .border(1.dp, Studio.GlassStroke, shape)
            .onSizeChanged { boxSize = it }
            .then(
                if (after != null && compare && !cropMode) Modifier.pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { pos -> split = (pos.x / size.width).coerceIn(0f, 1f) }
                    ) { change, _ ->
                        change.consume()
                        split = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                } else Modifier
            )
            .then(
                if (zoomEnabled) Modifier
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            state.scale = (state.scale * zoom).coerceIn(1f, 6f)
                            state.offset = if (state.scale > 1.001f) state.offset + pan else Offset.Zero
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            if (state.scale > 1.05f) {
                                state.reset()
                            } else {
                                state.scale = 2.5f
                            }
                        })
                    }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Scroll) {
                                    val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                    if (dy != 0f) {
                                        state.scale = (state.scale * (if (dy > 0) 0.9f else 1.1f)).coerceIn(1f, 6f)
                                        if (state.scale <= 1.001f) state.offset = Offset.Zero
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (after == null) {
            emptyContent()
        } else {
            // In crop mode the whole frame is shown unzoomed so the crop handles line up;
            // the zoom is kept and comes back when you leave the crop tool.
            val layer = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = if (cropMode) 1f else state.scale
                    scaleX = s
                    scaleY = s
                    translationX = if (cropMode) 0f else state.offset.x
                    translationY = if (cropMode) 0f else state.offset.y
                    alpha = appear
                }
            Image(after, contentDescription = "Edited photo", modifier = layer, contentScale = ContentScale.Fit)
            if (before != null && !cropMode && (compare || showOriginal)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            if (showOriginal) drawContent()
                            else clipRect(right = size.width * split) { this@drawWithContent.drawContent() }
                        }
                ) {
                    Image(before, contentDescription = "Original photo", modifier = layer, contentScale = ContentScale.Fit)
                }
            }
            if (cropMode && boxSize.width > 0 && boxSize.height > 0) {
                CropOverlay(
                    imageWidth = after.width,
                    imageHeight = after.height,
                    boxSize = boxSize,
                    crop = crop,
                    aspect = cropAspect,
                    onChange = onCropChange
                )
                GlassChip("DRAG CORNERS TO CROP", Modifier.align(Alignment.BottomStart).padding(14.dp), accent = true)
            }
            if (compare && !showOriginal && !cropMode) {
                Canvas(Modifier.fillMaxSize()) {
                    val x = size.width * split
                    for (i in 3 downTo 1) {
                        drawLine(
                            Studio.Cyan.copy(alpha = 0.12f),
                            Offset(x, 0f),
                            Offset(x, size.height),
                            strokeWidth = (2 + i * 4).dp.toPx()
                        )
                    }
                    drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                    val c = Offset(x, size.height / 2)
                    val r = 18.dp.toPx()
                    drawCircle(Brush.radialGradient(listOf(Studio.Violet.copy(alpha = 0.6f), Color.Transparent), c, r * 2.2f), r * 2.2f, c)
                    drawCircle(Color.Black.copy(alpha = 0.55f), r, c)
                    drawCircle(Color.White, r, c, style = Stroke(2.dp.toPx()))
                    val a = 5.dp.toPx()
                    val gap = 5.dp.toPx()
                    val left = Path().apply {
                        moveTo(c.x - gap, c.y - a); lineTo(c.x - gap - a, c.y); lineTo(c.x - gap, c.y + a); close()
                    }
                    val right = Path().apply {
                        moveTo(c.x + gap, c.y - a); lineTo(c.x + gap + a, c.y); lineTo(c.x + gap, c.y + a); close()
                    }
                    drawPath(left, Color.White)
                    drawPath(right, Color.White)
                }
                GlassChip("BEFORE", Modifier.align(Alignment.TopStart).padding(14.dp))
                GlassChip("AFTER", Modifier.align(Alignment.TopEnd).padding(14.dp))
            }
            if (showOriginal && !cropMode) {
                GlassChip("ORIGINAL", Modifier.align(Alignment.TopCenter).padding(14.dp), accent = true)
            }
            if (state.scale > 1.01f && !cropMode) {
                GlassChip(
                    "${(kotlin.math.round(state.scale * 10f) / 10f)}×",
                    Modifier.align(Alignment.BottomCenter).padding(14.dp)
                )
            }
        }
        // Processing light sweep along the top edge
        if (busyAlpha > 0.01f) {
            Canvas(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                val x = size.width * sweep
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Studio.Cyan, Studio.Violet, Color.Transparent),
                        startX = x - size.width * 0.3f,
                        endX = x + size.width * 0.3f
                    ),
                    alpha = busyAlpha
                )
            }
        }
    }
}

/**
 * Crop frame drawn over the fitted photo: dimmed outside, rule-of-thirds grid,
 * corner handles (drag to resize, aspect kept when [aspect] > 0), edges (free mode) and drag-inside to move.
 */
@Composable
private fun CropOverlay(
    imageWidth: Int,
    imageHeight: Int,
    boxSize: IntSize,
    crop: CropBox,
    aspect: Float,
    onChange: (CropBox) -> Unit
) {
    val current by rememberUpdatedState(crop)
    val change by rememberUpdatedState(onChange)
    val bw = boxSize.width.toFloat()
    val bh = boxSize.height.toFloat()
    val ia = imageWidth.toFloat() / imageHeight.coerceAtLeast(1)
    val (fw, fh) = if (bw / bh > ia) (bh * ia) to bh else bw to (bw / ia)
    val fx = (bw - fw) / 2f
    val fy = (bh - fh) / 2f
    // aspect in normalized units: (w * imgW) / (h * imgH) = aspect  →  h = w * ia / aspect
    val normAspect = if (aspect > 0f) aspect / ia else 0f
    val minSize = 0.08f

    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(imageWidth, imageHeight, boxSize, aspect) {
                val grab = 30.dp.toPx()
                var mode = 0 // 0 move, 1..4 corners (TL, TR, BR, BL), 5..8 edges (L, T, R, B)
                detectDragGestures(
                    onDragStart = { p ->
                        val c = current
                        val l = fx + c.left * fw
                        val t = fy + c.top * fh
                        val r = fx + c.right * fw
                        val b = fy + c.bottom * fh
                        fun near(x: Float, y: Float) = abs(p.x - x) < grab && abs(p.y - y) < grab
                        mode = when {
                            near(l, t) -> 1
                            near(r, t) -> 2
                            near(r, b) -> 3
                            near(l, b) -> 4
                            normAspect == 0f && abs(p.x - l) < grab && p.y in t..b -> 5
                            normAspect == 0f && abs(p.y - t) < grab && p.x in l..r -> 6
                            normAspect == 0f && abs(p.x - r) < grab && p.y in t..b -> 7
                            normAspect == 0f && abs(p.y - b) < grab && p.x in l..r -> 8
                            else -> 0
                        }
                    }
                ) { ch, drag ->
                    ch.consume()
                    val dx = drag.x / fw
                    val dy = drag.y / fh
                    var (l, t, r, b) = current
                    when (mode) {
                        0 -> {
                            val w = r - l
                            val h = b - t
                            l = (l + dx).coerceIn(0f, 1f - w); r = l + w
                            t = (t + dy).coerceIn(0f, 1f - h); b = t + h
                        }
                        5 -> l = (l + dx).coerceIn(0f, r - minSize)
                        6 -> t = (t + dy).coerceIn(0f, b - minSize)
                        7 -> r = (r + dx).coerceIn(l + minSize, 1f)
                        8 -> b = (b + dy).coerceIn(t + minSize, 1f)
                        else -> {
                            val moveLeft = mode == 1 || mode == 4
                            val moveTop = mode == 1 || mode == 2
                            if (moveLeft) l = (l + dx).coerceIn(0f, r - minSize) else r = (r + dx).coerceIn(l + minSize, 1f)
                            if (normAspect > 0f) {
                                // keep the ratio: height follows width, anchored at the opposite corner
                                var w = r - l
                                var h = w / normAspect
                                val maxH = if (moveTop) b else 1f - t
                                if (h > maxH) {
                                    h = maxH
                                    w = h * normAspect
                                    if (moveLeft) l = r - w else r = l + w
                                }
                                if (moveTop) t = b - h else b = t + h
                            } else {
                                if (moveTop) t = (t + dy).coerceIn(0f, b - minSize) else b = (b + dy).coerceIn(t + minSize, 1f)
                            }
                        }
                    }
                    change(CropBox(l, t, r, b))
                }
            }
    ) {
        val l = fx + crop.left * fw
        val t = fy + crop.top * fh
        val r = fx + crop.right * fw
        val b = fy + crop.bottom * fh
        val dim = Color.Black.copy(alpha = 0.6f)
        // dim everything outside the crop
        drawRect(dim, topLeft = Offset(fx, fy), size = Size(fw, t - fy))
        drawRect(dim, topLeft = Offset(fx, b), size = Size(fw, fy + fh - b))
        drawRect(dim, topLeft = Offset(fx, t), size = Size(l - fx, b - t))
        drawRect(dim, topLeft = Offset(r, t), size = Size(fx + fw - r, b - t))
        // rule of thirds
        val grid = Color.White.copy(alpha = 0.35f)
        for (i in 1..2) {
            val gx = l + (r - l) * i / 3f
            val gy = t + (b - t) * i / 3f
            drawLine(grid, Offset(gx, t), Offset(gx, b), strokeWidth = 1.dp.toPx())
            drawLine(grid, Offset(l, gy), Offset(r, gy), strokeWidth = 1.dp.toPx())
        }
        // frame with a soft glow
        drawRect(Studio.Cyan.copy(alpha = 0.25f), topLeft = Offset(l, t), size = Size(r - l, b - t), style = Stroke(5.dp.toPx()))
        drawRect(Color.White, topLeft = Offset(l, t), size = Size(r - l, b - t), style = Stroke(1.5.dp.toPx()))
        // corner handles
        val len = 20.dp.toPx()
        val sw = 3.5.dp.toPx()
        val corners = listOf(Offset(l, t) to Offset(1f, 1f), Offset(r, t) to Offset(-1f, 1f), Offset(r, b) to Offset(-1f, -1f), Offset(l, b) to Offset(1f, -1f))
        for ((p, d) in corners) {
            drawLine(Color.White, p, Offset(p.x + d.x * len, p.y), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(Color.White, p, Offset(p.x, p.y + d.y * len), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun GlassChip(text: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Text(
        text,
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (accent) Studio.AccentBrush else Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.40f))))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

/** Pulsing light orb shown on an empty stage. */
@Composable
fun EmptyStageHint(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "pulseT"
    )
    Column(
        modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = center
                for (k in 0..2) {
                    val p = (t + k / 3f) % 1f
                    drawCircle(
                        color = Studio.Violet.copy(alpha = (1f - p) * 0.5f),
                        radius = size.minDimension * (0.22f + 0.28f * p),
                        center = c,
                        style = Stroke(1.5.dp.toPx())
                    )
                }
                drawCircle(
                    Brush.radialGradient(listOf(Studio.Violet.copy(alpha = 0.45f), Color.Transparent), c, size.minDimension * 0.5f),
                    size.minDimension * 0.5f,
                    c
                )
            }
            Box(
                Modifier
                    .size(68.dp)
                    .neonGlow(Studio.Violet, 18.dp, 34.dp)
                    .clip(CircleShape)
                    .background(Studio.AccentBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, color = Studio.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = Studio.TextSecondary, fontSize = 13.sp)
    }
}

// =====================================================================================
//  Data displays
// =====================================================================================

/** Additive RGB histogram with luma outline. */
@Composable
fun HistogramView(histogram: Histogram?, modifier: Modifier = Modifier) {
    val curves = remember(histogram) {
        histogram?.let { h ->
            val peak = h.peak.toFloat()
            fun norm(a: IntArray) = FloatArray(256) { i -> sqrt((a[i] / peak).coerceIn(0f, 1f)) }
            listOf(norm(h.red), norm(h.green), norm(h.blue), norm(h.luma))
        }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // grid
        for (i in 1..3) {
            val x = w * i / 4f
            drawLine(Color.White.copy(alpha = 0.06f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
        }
        val c = curves ?: return@Canvas
        fun path(values: FloatArray, closed: Boolean): Path = Path().apply {
            moveTo(0f, h)
            for (i in 0..255) lineTo(w * i / 255f, h - values[i] * h * 0.95f)
            lineTo(w, h)
            if (closed) close()
        }
        val colors = listOf(Color(0xFFFF4D6D), Color(0xFF4ADE80), Color(0xFF60A5FA))
        for (k in 0..2) {
            drawPath(path(c[k], true), colors[k].copy(alpha = 0.45f), blendMode = BlendMode.Plus)
        }
        drawPath(path(c[3], false), Color.White.copy(alpha = 0.75f), style = Stroke(1.2.dp.toPx()))
    }
}

@Composable
fun GlowProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(350), label = "progress")
    Canvas(
        modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val h = size.height
        drawRoundRect(Color.White.copy(alpha = 0.08f), cornerRadius = CornerRadius(h, h))
        val w = size.width * p
        if (w > 0.5f) {
            drawRoundRect(
                Studio.AccentBrushH,
                size = Size(w, h),
                cornerRadius = CornerRadius(h, h)
            )
            val c = Offset(w, h / 2)
            drawCircle(Brush.radialGradient(listOf(Studio.Cyan.copy(alpha = 0.9f), Color.Transparent), c, h * 2.2f), h * 2.2f, c)
            drawCircle(Color.White, h * 0.35f, c)
        }
    }
}

/** Floating glass toast that slides in from the top. */
@Composable
fun StatusToast(message: String?, modifier: Modifier = Modifier) {
    var last by remember { mutableStateOf("") }
    SideEffect { if (message != null) last = message }
    val shown = message ?: last
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = fadeIn(tween(250)) + slideInVertically(tween(350)) { -it },
        exit = fadeOut(tween(250)) + slideOutVertically(tween(300)) { -it }
    ) {
        Row(
            Modifier
                .neonGlow(Studio.Violet, 16.dp, 22.dp, 0.6f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xE6111120))
                .border(1.dp, Studio.GlassStroke, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .neonGlow(Studio.Cyan, 8.dp, 4.dp)
                    .clip(CircleShape)
                    .background(Studio.AccentBrush)
            )
            Spacer(Modifier.width(10.dp))
            Text(shown, color = Studio.TextPrimary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// =====================================================================================
//  Adjustment catalogue shared by both screens
// =====================================================================================

enum class ToolCategory(val label: String) { LOOKS("Looks"), CROP("Crop"), LIGHT("Light"), COLOR("Color"), EFFECTS("Effects"), LENS("Lens") }

@file:Suppress("DEPRECATION") // Classic Unity Ads banner API: deprecated in 4.19, supported until 5.0.

package com.example.photoeditor3dlut.ads

import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.photoeditor3dlut.ui.studio.GlowButton
import com.example.photoeditor3dlut.ui.studio.Studio
import com.example.photoeditor3dlut.ui.studio.neonGlow
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize
import kotlinx.coroutines.delay

/**
 * Unity banner (320×50). Takes no space until an ad is actually attached,
 * so a missing ad never leaves an empty gap.
 */
@Composable
fun UnityBanner(modifier: Modifier = Modifier, enabled: Boolean = true) {
    val activity = LocalContext.current.findActivity() ?: return
    if (!enabled) return
    var hasAd by remember { mutableStateOf(false) }
    val banner = remember(activity) { BannerView(activity, AdConfig.BANNER, UnityBannerSize(320, 50)) }

    DisposableEffect(banner) {
        banner.load()
        onDispose { banner.destroy() }
    }
    // The classic banner API reports loads through a 5-method listener; checking for the
    // attached ad view is simpler and works across SDK versions.
    LaunchedEffect(banner) {
        while (true) {
            hasAd = banner.childCount > 0
            delay(if (hasAd) 5_000L else 1_000L)
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .animateContentSize()
            .then(if (hasAd) Modifier.height(50.dp) else Modifier.height(1.dp)),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    (banner.parent as? android.view.ViewGroup)?.removeView(banner)
                    addView(banner, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Glass card offering to unlock the 100 subject looks with a rewarded video.
 */
@Composable
fun ProUnlockDialog(
    visible: Boolean,
    lookName: String?,
    adReady: Boolean,
    onWatch: () -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(visible = visible, enter = scaleIn(initialScale = 0.9f) + fadeIn(), exit = scaleOut() + fadeOut()) {
                val shape = RoundedCornerShape(28.dp)
                Column(
                    Modifier
                        .padding(28.dp)
                        .widthIn(max = 420.dp)
                        .neonGlow(Studio.Violet, 24.dp, 28.dp, 0.9f)
                        .clip(shape)
                        .background(Color(0xF2111122))
                        .border(1.dp, Studio.GlassStroke, shape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .neonGlow(Studio.Violet, 16.dp, 32.dp)
                            .clip(CircleShape)
                            .background(Studio.AccentBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.LockOpen, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Unlock 100 Pro looks", color = Studio.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        (if (lookName != null) "“$lookName” is a Pro look. " else "") +
                            "Watch a short video to unlock every Portrait, Landscape, Street, Night, Food, Wedding, " +
                            "Travel, Nature, Architecture and B&W look for 24 hours.",
                        color = Studio.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    GlowButton(
                        text = if (adReady) "Watch video" else "Unlock",
                        icon = Icons.Rounded.PlayCircle,
                        onClick = onWatch,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Not now",
                            color = Studio.TextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

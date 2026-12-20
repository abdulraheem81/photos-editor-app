package com.example.photoeditor3dlut.desktop.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Developer contact details shown in the About card. */
object DeveloperInfo {
    const val NAME = "عبد الرحيم محمد المعلمي"
    const val EMAIL = "rheem.ai.24@gmail.com"
    const val PHONE = "+966 59 740 4989"

    /** Phone number without spaces, for tel: links. */
    val phoneDigits: String get() = PHONE.filter { it.isDigit() || it == '+' }
}

/**
 * "About" card: app identity, version and developer contact (email + phone).
 * The platform decides what "open" means (mail app / dialer, or desktop mail client).
 */
@Composable
fun AboutPanel(
    visible: Boolean,
    version: String,
    onEmail: () -> Unit,
    onPhone: () -> Unit,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit,
    phoneActionLabel: String = "Call"
) {
    val clipboard = LocalClipboardManager.current
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = visible,
                enter = scaleIn(initialScale = 0.9f) + fadeIn(),
                exit = scaleOut(targetScale = 0.95f) + fadeOut()
            ) {
                val shape = RoundedCornerShape(28.dp)
                Column(
                    Modifier
                        .padding(24.dp)
                        .widthIn(max = 440.dp)
                        .neonGlow(Studio.Violet, 24.dp, 28.dp, 0.9f)
                        .clip(shape)
                        .background(Color(0xF2111122))
                        .border(1.dp, Studio.GlassStroke, shape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // App identity
                    Box(
                        Modifier
                            .size(72.dp)
                            .neonGlow(Studio.Violet, 18.dp, 22.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Studio.AccentBrush)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    GradientTitle("LUT Studio")
                    Text("Version $version", color = Studio.TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "3D LUT photo editor with cinematic light, film and lens effects.",
                        color = Studio.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(20.dp))
                    SectionLabel("Developer")
                    Spacer(Modifier.height(10.dp))
                    ContactRow(Icons.Rounded.Person, "Name", DeveloperInfo.NAME)
                    Spacer(Modifier.height(10.dp))
                    ContactRow(
                        icon = Icons.Rounded.Email,
                        label = "Email",
                        value = DeveloperInfo.EMAIL,
                        actionLabel = "Email",
                        onAction = onEmail,
                        onCopy = {
                            clipboard.setText(AnnotatedString(DeveloperInfo.EMAIL))
                            onCopied("Email copied")
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    ContactRow(
                        icon = Icons.Rounded.Call,
                        label = "Phone",
                        value = DeveloperInfo.PHONE,
                        actionLabel = phoneActionLabel,
                        onAction = onPhone,
                        onCopy = {
                            clipboard.setText(AnnotatedString(DeveloperInfo.PHONE))
                            onCopied("Phone number copied")
                        }
                    )

                    Spacer(Modifier.height(22.dp))
                    GlowButton(text = "Close", onClick = onDismiss, primary = false, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ContactRow(
    icon: ImageVector,
    label: String,
    value: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Studio.GlassFill)
            .border(1.dp, Studio.GlassStroke, shape)
            .then(if (onAction != null) Modifier.clickable(onClick = onAction) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Studio.Violet.copy(alpha = 0.18f))
                .border(1.dp, Studio.Violet.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Studio.Cyan, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Studio.TextMuted, fontSize = 11.sp)
            Text(value, color = Studio.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        if (onCopy != null) {
            Icon(
                Icons.Rounded.ContentCopy,
                "Copy $label",
                tint = Studio.TextSecondary,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCopy)
                    .padding(8.dp)
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(4.dp))
            SmallPill(actionLabel, onAction)
        }
    }
}

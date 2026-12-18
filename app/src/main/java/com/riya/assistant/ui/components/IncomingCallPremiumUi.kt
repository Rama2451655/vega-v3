package com.riya.assistant.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.riya.assistant.core.model.AssistantState
import com.riya.assistant.ui.theme.NeonCyan
import com.riya.assistant.ui.theme.NeonPurple
import com.riya.assistant.ui.theme.NeonViolet

/**
 * Premium Siri-inspired incoming call overlay card for Vega.
 * Displays animated SiriOrb, caller name/number, live voice-prompt hint ("answer" / "reject" / "silent"),
 * and tactile Decline, Silence, and Answer controls.
 */
@Composable
fun IncomingCallPremiumCard(
    callerName: String,
    callerSubtitle: String,
    assistantName: String,
    onAnswer: () -> Unit,
    onReject: () -> Unit,
    onSilence: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTr = rememberInfiniteTransition(label = "incoming_call_pulse")
    val ringScale by pulseTr.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring_scale"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 18.dp),
        shape = RoundedCornerShape(32.dp),
        color = Color(0xF5070B18),
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.horizontalGradient(
                listOf(NeonCyan.copy(0.85f), NeonViolet.copy(0.85f), NeonPurple.copy(0.85f))
            )
        ),
        shadowElevation = 24.dp
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF151E3D).copy(0.92f), Color(0xFF060913).copy(0.98f))
                    )
                )
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .graphicsLayer { scaleX = ringScale; scaleY = ringScale }
                        .clip(CircleShape)
                        .background(Color(0xFF34D399))
                )
                Text(
                    text = "$assistantName CALL ANNOUNCER",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                    color = NeonCyan
                )
            }

            Spacer(Modifier.height(16.dp))

            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(104.dp)
                        .graphicsLayer { scaleX = ringScale; scaleY = ringScale }
                        .clip(CircleShape)
                        .background(NeonCyan.copy(alpha = 0.14f))
                )
                SiriOrb(
                    state = AssistantState.SPEAKING,
                    reducedMotion = false,
                    size = 86.dp,
                    onClick = onAnswer
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = callerName.ifBlank { "Incoming Call" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = callerSubtitle.ifBlank { "Say \"answer\", \"reject\", or \"silent\"" },
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallActionCircle(
                    label = "Decline",
                    bg = Color(0xFFEF4444),
                    icon = Icons.Default.CallEnd,
                    onClick = onReject
                )
                CallActionCircle(
                    label = "Silent",
                    bg = Color(0xFF334155),
                    icon = Icons.Default.NotificationsOff,
                    onClick = onSilence
                )
                CallActionCircle(
                    label = "Answer",
                    bg = Color(0xFF10B981),
                    icon = Icons.Default.Call,
                    onClick = onAnswer
                )
            }
        }
    }
}

@Composable
private fun CallActionCircle(
    label: String,
    bg: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

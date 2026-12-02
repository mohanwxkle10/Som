package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Gold400
import com.example.ui.theme.Gold500
import com.example.ui.theme.LocalSomChatColors

@Composable
fun SomChatLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Emerald background badge
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Emerald800, Emerald600),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
            size = Size(w, h)
        )

        // Subtle gold border ring
        drawRoundRect(
            color = Gold500.copy(alpha = 0.55f),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
            size = Size(w, h),
            style = Stroke(width = w * 0.035f)
        )

        // Crisp white chat bubble silhouette
        val bubbleLeft = w * 0.20f
        val bubbleTop = h * 0.22f
        val bubbleW = w * 0.60f
        val bubbleH = h * 0.46f
        val corner = w * 0.16f

        val bubblePath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = bubbleLeft,
                    top = bubbleTop,
                    right = bubbleLeft + bubbleW,
                    bottom = bubbleTop + bubbleH,
                    cornerRadius = CornerRadius(corner, corner)
                )
            )
            // Tail
            moveTo(w * 0.30f, bubbleTop + bubbleH - w * 0.02f)
            lineTo(w * 0.24f, h * 0.80f)
            lineTo(w * 0.44f, bubbleTop + bubbleH - w * 0.02f)
            close()
        }
        drawPath(path = bubblePath, color = Color.White)

        // Subtle gold arc / spark inside bubble
        val arcPath = Path().apply {
            moveTo(w * 0.32f, h * 0.49f)
            quadraticTo(w * 0.34f, h * 0.31f, w * 0.66f, h * 0.34f)
        }
        drawPath(
            path = arcPath,
            color = Gold500,
            style = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
        )

        // Gold accent dot
        drawCircle(
            color = Gold400,
            radius = w * 0.045f,
            center = Offset(w * 0.64f, h * 0.48f)
        )
    }
}

@Composable
fun UserAvatar(
    displayName: String,
    photoUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    showOnlineDot: Boolean = false,
    isOnline: Boolean = false
) {
    val extendedColors = LocalSomChatColors.current
    val initials = displayName.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "S" }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                )
                .border(1.5.dp, extendedColors.goldAccent.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp
            )
            if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (showOnlineDot && isOnline) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .clip(CircleShape)
                    .background(extendedColors.onlineIndicator)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

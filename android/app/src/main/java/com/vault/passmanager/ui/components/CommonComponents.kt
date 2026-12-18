package com.vault.passmanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vault.passmanager.crypto.TotpGenerator
import com.vault.passmanager.ui.theme.VaultBorder
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultTextPrimary
import com.vault.passmanager.ui.theme.VaultTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.abs

private val AvatarPalette = listOf(
    Color(0xFF1A73E8),
    Color(0xFF1E8E3E),
    Color(0xFFD93025),
    Color(0xFFF29900),
    Color(0xFF9334E6),
    Color(0xFF007B83),
)

@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFF7FAFF),
                        Color(0xFFFFFFFF),
                        Color(0xFFEEF4FF),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(1200f, 2200f),
                ),
            ),
        content = content,
    )
}

@Composable
fun LetterAvatar(
    name: String,
    size: Dp = 46.dp,
) {
    val letter = name.trim().firstOrNull()?.uppercaseChar() ?: '?'
    val color = AvatarPalette[abs(name.hashCode()) % AvatarPalette.size]
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.22f),
                        color.copy(alpha = 0.10f),
                    ),
                ),
            )
            .border(1.dp, color.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter.toString(),
            color = color,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun VaultCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.White.copy(alpha = 0.78f),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0xFF1A73E8).copy(alpha = 0.10f),
                spotColor = Color(0xFF1A73E8).copy(alpha = 0.10f),
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.92f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun TotpLiveRow(
    secret: String,
    onCopy: (String) -> Unit,
) {
    var totp by remember(secret) { mutableStateOf(TotpGenerator.generate(secret)) }

    LaunchedEffect(secret) {
        while (true) {
            totp = TotpGenerator.generate(secret)
            delay(1000L)
        }
    }

    val formatted = if (totp.code.length == 6) {
        "${totp.code.substring(0, 3)} ${totp.code.substring(3)}"
    } else {
        totp.code
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A73E8).copy(alpha = 0.08f))
            .border(1.dp, Color(0xFF1A73E8).copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "2FA Verification Code",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSecondary,
            )
            Text(
                text = formatted,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = VaultPrimary,
                letterSpacing = 1.5.sp,
            )
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
            CircularProgressIndicator(
                progress = { totp.remainingSeconds / totp.periodSeconds.toFloat() },
                modifier = Modifier.size(36.dp),
                color = VaultPrimary,
                trackColor = VaultBorder,
                strokeWidth = 3.dp,
            )
            Text(
                text = "${totp.remainingSeconds}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = VaultTextPrimary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        androidx.compose.material3.TextButton(
            onClick = { onCopy(totp.code) },
            modifier = Modifier.size(width = 64.dp, height = 48.dp),
        ) {
            Text("Copy")
        }
    }
}

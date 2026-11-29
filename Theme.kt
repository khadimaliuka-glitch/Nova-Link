package com.novalink.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object N {
    val Bg = Color(0xFF05070F)
    val Card = Color(0xFF101A36)
    val Card2 = Color(0xFF16224A)
    val Line = Color(0x2E78A0FF)
    val Blue = Color(0xFF2F8BFF)
    val Cyan = Color(0xFF19E3FF)
    val Violet = Color(0xFF8B5CF6)
    val Ok = Color(0xFF35E0A1)
    val Bad = Color(0xFFFF6B81)
    val Text = Color(0xFFE8EFFF)
    val Muted = Color(0xFF8DA0CF)
    val Grad = Brush.horizontalGradient(listOf(Blue, Violet))
    val GradDanger = Brush.horizontalGradient(listOf(Color(0xFFFF4D6D), Color(0xFFC9184A)))
}

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = N.Blue, secondary = N.Violet, tertiary = N.Cyan,
            background = N.Bg, surface = N.Card, onBackground = N.Text, onSurface = N.Text,
            surfaceVariant = N.Card2, onSurfaceVariant = N.Muted, error = N.Bad, outline = N.Line
        ),
        content = content
    )
}

@Composable
fun Glass(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(N.Card)
            .border(1.dp, N.Line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        content = content
    )
}

@Composable
fun GradientButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, danger: Boolean = false, ghost: Boolean = false
) {
    val bg = Modifier.clip(RoundedCornerShape(12.dp)).let {
        if (ghost) it.background(N.Card2).border(BorderStroke(1.dp, N.Line), RoundedCornerShape(12.dp))
        else it.background(if (danger) N.GradDanger else N.Grad)
    }
    Box(
        modifier.then(bg).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (enabled) Color.White else Color.White.copy(alpha = 0.45f), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Avatar(name: String, size: Int = 44) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(N.Grad),
        contentAlignment = Alignment.Center
    ) { Text(name.firstOrNull()?.uppercase() ?: "?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2.2f).sp) }
}

@Composable
fun Dot(on: Boolean) {
    Box(Modifier.size(9.dp).clip(CircleShape).background(if (on) N.Ok else N.Muted.copy(alpha = 0.5f)))
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, color = N.Muted, fontSize = 13.sp, modifier = modifier)
}

@Composable
fun ScreenTitle(title: String, sub: String? = null) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = N.Text)
        if (sub != null) Muted(sub)
    }
}

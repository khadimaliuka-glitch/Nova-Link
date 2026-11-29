package com.novalink.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SplashScreen() {
    val t = rememberInfiniteTransition(label = "splash")
    val r1 by t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "r1")
    val r2 by t.animateFloat(360f, 0f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "r2")
    Box(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0xFF14124A), N.Bg))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(130.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().rotate(r1)) {
                    drawArc(N.Cyan, 0f, 250f, false, Offset(14f, 14f), Size(size.width - 28f, size.height - 28f), style = Stroke(5f, cap = StrokeCap.Round))
                }
                Canvas(Modifier.fillMaxSize(0.72f).rotate(r2)) {
                    drawArc(N.Violet, 0f, 250f, false, Offset(0f, 0f), size, style = Stroke(5f, cap = StrokeCap.Round))
                }
                Canvas(Modifier.size(18.dp)) { drawCircle(N.Blue) }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "NOVA LINK",
                style = TextStyle(
                    brush = Brush.horizontalGradient(listOf(N.Cyan, N.Blue, N.Violet)),
                    fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp
                )
            )
            Spacer(Modifier.height(6.dp))
            Text("Message without internet", color = N.Muted, fontSize = 13.sp)
        }
    }
}

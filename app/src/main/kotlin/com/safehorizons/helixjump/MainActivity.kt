package com.safehorizons.helixjump

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HelixJumpGame()
        }
    }
}

@Composable
fun HelixJumpGame() {
    var gameState by remember { mutableStateOf(GameState()) }
    var rotation by remember { mutableFloatStateOf(0f) }
    
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(16)
            gameState = gameState.update(0.016f, rotation)
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0F1428),
                    Color(0xFF1E2841),
                    Color(0xFF0A0F1E)
                )
            ))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    rotation += dragAmount.x * 0.01f
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawGame(gameState, rotation)
        }
        
        // HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "${gameState.score}",
                color = Color.White,
                fontSize = 48.sp
            )
        }
    }
}

data class GameState(
    val score: Int = 0,
    val ballY: Float = 0.25f,
    val ballVelocity: Float = 0f,
    val rings: List<Ring> = List(20) { Ring(it) }
) {
    fun update(dt: Float, rotation: Float): GameState {
        val gravity = 1800f
        val newVelocity = ballVelocity + gravity * dt
        val newBallY = ballY + newVelocity * dt
        
        return copy(
            ballVelocity = newVelocity,
            ballY = newBallY
        )
    }
}

data class Ring(
    val index: Int,
    val y: Float = 0.45f + index * 0.12f,
    val gapAngle: Float = (0..360).random().toFloat(),
    val color: Color = listOf(
        Color(0xFFE8B86D),
        Color(0xFFFF6B9D),
        Color(0xFF9D7FFF),
        Color(0xFF50E6D2)
    )[index % 4]
)

fun DrawScope.drawGame(state: GameState, rotation: Float) {
    // Draw tower
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF323C5A), Color(0xFF8C97B8))
        ),
        topLeft = Offset(size.width * 0.47f, 0f),
        size = androidx.compose.ui.geometry.Size(size.width * 0.06f, size.height)
    )
    
    // Draw rings
    state.rings.forEach { ring ->
        drawRing3D(ring, rotation)
    }
    
    // Draw ball
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFF50E6D2))
        ),
        radius = 30f,
        center = Offset(size.width * 0.5f, size.height * state.ballY)
    )
}

fun DrawScope.drawRing3D(ring: Ring, rotation: Float) {
    val centerX = size.width * 0.5f
    val centerY = size.height * ring.y
    val radius = size.width * 0.36f
    val thickness = 40f
    
    // Draw full 360° ring
    for (i in 0 until 60) {
        val angle1 = (i.toFloat() / 60f) * 360f + rotation
        val angle2 = ((i + 1).toFloat() / 60f) * 360f + rotation
        
        val rad1 = Math.toRadians(angle1.toDouble()).toFloat()
        val rad2 = Math.toRadians(angle2.toDouble()).toFloat()
        
        val x1 = centerX + cos(rad1) * radius
        val y1 = centerY + sin(rad1) * radius * 0.25f
        val x2 = centerX + cos(rad2) * radius
        val y2 = centerY + sin(rad2) * radius * 0.25f
        
        drawLine(
            color = ring.color,
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = thickness
        )
    }
}

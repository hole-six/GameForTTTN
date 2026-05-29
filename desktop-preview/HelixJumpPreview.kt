import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Helix Jump Pro",
        state = rememberWindowState(width = 430.dp, height = 760.dp)
    ) {
        MaterialTheme {
            HelixJumpGame()
        }
    }
}

@Composable
fun HelixJumpGame() {
    var gameState by remember { mutableStateOf(GameState()) }
    var rotation by remember { mutableStateOf(0f) }
    var lastDragX by remember { mutableStateOf(0f) }
    
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(16)
            gameState = gameState.update(0.016f, rotation)
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F1428),
                        Color(0xFF1E2841),
                        Color(0xFF0A0F1E)
                    )
                )
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { lastDragX = it.x },
                    onDrag = { change, _ ->
                        val delta = change.position.x - lastDragX
                        rotation += delta * 0.01f
                        lastDragX = change.position.x
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawGame(gameState, rotation)
        }
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = "${gameState.score}",
                color = Color.White,
                fontSize = 56.sp,
                style = MaterialTheme.typography.h1
            )
            Text(
                text = "BEST ${gameState.best}",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.End)
            )
        }
        
        if (gameState.firePierce > 0) {
            Text(
                text = "🔥 LỬA x${gameState.firePierce} 🔥",
                color = Color(0xFFFFDC64),
                fontSize = 24.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 120.dp)
            )
        }
    }
}

data class GameState(
    val score: Int = 0,
    val best: Int = 0,
    val combo: Int = 0,
    val firePierce: Int = 0,
    val ballY: Float = 0.25f,
    val ballVelocity: Float = 0f,
    val rings: List<Ring> = List(20) { Ring(it, 0) }
) {
    fun update(dt: Float, rotation: Float): GameState {
        val gravity = 1800f + score * 12f + if (firePierce > 0) 800f else 0f
        val newVelocity = ballVelocity + gravity * dt
        var newBallY = ballY + newVelocity * dt
        var newScore = score
        var newCombo = combo
        var newFirePierce = firePierce
        var newRings = rings
        
        // Collision detection
        if (newVelocity > 0) {
            rings.firstOrNull { ring ->
                ballY + 0.02f <= ring.y && newBallY + 0.02f >= ring.y
            }?.let { ring ->
                val ballAngle = normalizeAngle(-rotation)
                val inGap = isInArc(ballAngle, ring.gapAngle, ring.gapSize)
                val inDanger = ring.dangerSize > 0 && isInArc(ballAngle, ring.dangerAngle, ring.dangerSize)
                
                when {
                    inGap -> {
                        newCombo++
                        newScore++
                        if (newCombo >= 5 && newFirePierce == 0) {
                            newFirePierce = 5
                        }
                        newRings = rings.filter { it != ring }
                    }
                    newFirePierce > 0 -> {
                        newFirePierce--
                        newScore++
                        newRings = rings.filter { it != ring }
                        if (newFirePierce == 0) newCombo = 0
                    }
                    inDanger -> {
                        // Game over - reset
                        return GameState(best = maxOf(best, score))
                    }
                    else -> {
                        newBallY = ring.y - 0.02f
                        return copy(
                            ballY = newBallY,
                            ballVelocity = -900f,
                            combo = 0
                        )
                    }
                }
            }
        }
        
        // Keep ball in view
        if (newBallY < 0.25f) {
            val delta = 0.25f - newBallY
            newBallY += delta
            newRings = rings.map { it.copy(y = it.y + delta) }
        }
        
        // Remove off-screen rings and add new ones
        newRings = newRings.filter { it.y > -0.24f }
        while (newRings.size < 20) {
            val lastY = newRings.lastOrNull()?.y ?: 0.45f
            newRings = newRings + Ring(newRings.size, newScore, lastY + 0.12f)
        }
        
        return copy(
            score = newScore,
            best = maxOf(best, newScore),
            combo = newCombo,
            firePierce = newFirePierce,
            ballY = newBallY,
            ballVelocity = newVelocity,
            rings = newRings
        )
    }
}

data class Ring(
    val index: Int,
    val scoreAtCreation: Int,
    val y: Float = 0.45f + index * 0.12f,
    val gapAngle: Float = (0..360).random().toFloat(),
    val gapSize: Float = 1.1f + (0..30).random() / 100f,
    val dangerAngle: Float = gapAngle + (if ((0..1).random() == 0) 1f else -1f) * (130f + (0..60).random()),
    val dangerSize: Float = if (index < 2) 0f else 0.5f + minOf(0.3f, scoreAtCreation * 0.01f) + (0..20).random() / 100f,
    val color: Color = listOf(
        Color(0xFFE8B86D),
        Color(0xFFFF6B9D),
        Color(0xFF9D7FFF),
        Color(0xFF50E6D2)
    )[index % 4]
)

fun DrawScope.drawGame(state: GameState, rotation: Float) {
    val centerX = size.width * 0.5f
    
    // Draw tower
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF323C5A), Color(0xFF8C97B8)),
            startX = centerX - size.width * 0.05f,
            endX = centerX + size.width * 0.05f
        ),
        topLeft = Offset(centerX - size.width * 0.03f, 0f),
        size = androidx.compose.ui.geometry.Size(size.width * 0.06f, size.height)
    )
    
    // Draw rings
    state.rings.forEach { ring ->
        if (ring.y * size.height < size.height + 100) {
            drawRing3D(ring, rotation)
        }
    }
    
    // Draw fire trail
    if (state.firePierce > 0) {
        val ballY = size.height * state.ballY
        val flameHeight = 40f * (2.5f + state.firePierce * 0.3f)
        drawCircle(
            color = Color(0xFFFF9632).copy(alpha = 0.9f),
            radius = 20f,
            center = Offset(centerX, ballY - 20f - flameHeight * 0.4f)
        )
    }
    
    // Draw ball
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White,
                if (state.firePierce > 0) Color(0xFFFFC864) else Color(0xFF50E6D2)
            )
        ),
        radius = 30f,
        center = Offset(centerX, size.height * state.ballY)
    )
    
    // Glow
    drawCircle(
        color = Color(0xFF50E6D2).copy(alpha = 0.3f),
        radius = 75f,
        center = Offset(centerX, size.height * state.ballY)
    )
}

fun DrawScope.drawRing3D(ring: Ring, rotation: Float) {
    val centerX = size.width * 0.5f
    val centerY = size.height * ring.y
    val radius = size.width * 0.36f
    val thickness = 50f
    val segments = 60
    
    for (i in 0 until segments) {
        val angle1 = (i.toFloat() / segments) * 360f
        val angle2 = ((i + 1).toFloat() / segments) * 360f
        val worldAngle1 = angle1 + rotation
        val worldAngle2 = angle2 + rotation
        
        // Check if in gap
        if (isInArc(worldAngle1, ring.gapAngle, ring.gapSize) && 
            isInArc(worldAngle2, ring.gapAngle, ring.gapSize)) continue
        
        val rad1 = Math.toRadians(angle1.toDouble()).toFloat()
        val rad2 = Math.toRadians(angle2.toDouble()).toFloat()
        
        val x1 = centerX + sin(rad1) * radius
        val y1 = centerY - cos(rad1) * radius * 0.25f
        val x2 = centerX + sin(rad2) * radius
        val y2 = centerY - cos(rad2) * radius * 0.25f
        
        // Determine color
        val isDanger = ring.dangerSize > 0 && 
            (isInArc(worldAngle1, ring.dangerAngle, ring.dangerSize) ||
             isInArc(worldAngle2, ring.dangerAngle, ring.dangerSize))
        
        val color = if (isDanger) Color(0xFFFF5064) else ring.color
        
        // Shading based on Z position
        val brightness = 0.5f + cos(rad1) * 0.5f
        val shadedColor = Color(
            red = (color.red * brightness).coerceIn(0f, 1f),
            green = (color.green * brightness).coerceIn(0f, 1f),
            blue = (color.blue * brightness).coerceIn(0f, 1f)
        )
        
        drawLine(
            color = shadedColor,
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = thickness,
            cap = StrokeCap.Round
        )
    }
    
    // Center pole
    drawCircle(
        color = Color.White.copy(alpha = 0.9f),
        radius = radius * 0.09f,
        center = Offset(centerX, centerY)
    )
}

fun isInArc(angle: Float, center: Float, size: Float): Boolean {
    val normalizedAngle = normalizeAngle(angle)
    val normalizedCenter = normalizeAngle(center)
    val start = normalizeAngle(normalizedCenter - size * 0.5f)
    val end = normalizeAngle(normalizedCenter + size * 0.5f)
    
    return if (start <= end) {
        normalizedAngle in start..end
    } else {
        normalizedAngle >= start || normalizedAngle <= end
    }
}

fun normalizeAngle(angle: Float): Float {
    var a = angle % 360f
    if (a < 0) a += 360f
    return a
}

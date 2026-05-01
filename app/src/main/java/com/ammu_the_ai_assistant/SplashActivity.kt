package com.ammu_the_ai_assistant

import android.content.Intent
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SplashScreen() }

        // Increase delay to 3 seconds to let the premium animation complete
        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, 3000)
    }
}

@Composable
fun SplashScreen() {
    // PREMIUM EFFECT 1: Multi-Stop Ocean Deep Gradient (Procedural Background)
    // Darkest top, deepest blue center, near-black bottom.
    val backgroundGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF020611), // Top: Almost Black
            Color(0xFF061A3A), // Center: Deep Dark Cobalt
            Color(0xFF000000), // Bottom: Pure Black (matches OLED bars)
        ),
        startY = 0f,
        endY = Float.POSITIVE_INFINITY
    )

    // Fade-in animation state for the logo block
    val alphaAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alphaAnim.animateTo(1f, animationSpec = tween(1500, easing = LinearOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundGradient), // Dynamic Background
        contentAlignment = Alignment.Center
    ) {
        // --- Optional Shimmer Layer ---
        // Simulates caustic light like the water splash in Image 2.
        CausticLights()

        // --- 2. Premium Logo and Typography ---
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.alpha(alphaAnim.value) // Fade-in the whole logo block
        ) {
            // PREMIUM EFFECT 2: The Refined 3D Fluid Glass Logo
            FluidGlassLogo()

            Spacer(Modifier.height(40.dp))

            // PREMIUM EFFECT 3: Refined Luxury Typography
            Text(
                "AMMU",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraLight, // Elegant weight
                letterSpacing = 10.sp // Luxury wide spacing
            )
            Text(
                "THE AI ASSISTANT",
                color = Color(0xFFAAAAAA), // Mid-gray for readability on deep blue
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.sp // Premium tight-knit subtitle spacing
            )
        }
    }
}

@Composable
fun FluidGlassLogo() {
    // Complex colors to simulate depth
    val logoAccent = Color(0xFF7C5CBF) // Your original accent
    val logoAccentHighlight = Color(0xFFA685DF) // Lighter version for the "glass" rim
    val logoAccentShadow = Color(0xFF4A3870) // Deep, rich purple shadow

    Surface(
        modifier = Modifier
            .size(90.dp) // Refined size
            .clip(CircleShape)
            // Add a subtle bloom effect or inner shadow simulation
            .drawWithContent {
                drawContent()
                // Highlight rim (Specular lighting)
                drawCircle(
                    color = logoAccentHighlight,
                    radius = size.minDimension / 2,
                    style = Stroke(width = 1.dp.toPx()),
                    alpha = 0.6f
                )
            },
        color = Color.Transparent, // We are drawing the content manually for control
    ) {
        // --- Internal Logo Canvas (Procedural 3D Volume) ---
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            // 1. Base Layer (Volumetric Radial Gradient)
            // Simulates a spherical shape, darker at the edge.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(logoAccentShadow, logoAccent),
                    center = Offset(canvasWidth / 2, canvasHeight / 2),
                    radius = canvasWidth * 0.8f
                ),
                radius = canvasWidth / 2
            )
        }

        Box(contentAlignment = Alignment.Center) {
            // "Premium" Typography for the central 'A'
            Text(
                "A",
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold, // Very heavy weight for logo impact
                modifier = Modifier.offset(y = (-2).dp) // Visual centering adjustment
            )
        }
    }
}

@Composable
fun CausticLights() {
    // Slower, subtle shimmering light that drifts. Simulates water light lines.
    val infiniteTransition = rememberInfiniteTransition()
    val offsetX by infiniteTransition.animateFloat(
        initialValue = -300f,
        targetValue = 300f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    // Draws subtle light trails (alpha 0.08 is extremely faint, just a suggestion)
    Canvas(modifier = Modifier.fillMaxSize().alpha(0.08f)) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Cyan.copy(alpha = 0.3f), Color.Transparent),
                center = Offset(size.width / 2 + offsetX, size.height * 0.3f),
                radius = size.width * 0.8f
            )
        )
    }
}
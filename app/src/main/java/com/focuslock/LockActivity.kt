package com.focuslock

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin

private const val EXIT_SENTENCE = "I choose to give up my focus time and waste my day on my phone"

private val LockBgTop = Color(0xFF060812)
private val LockBgBottom = Color(0xFF0C1226)
private val RingTrack = Color(0xFF1A223E)
private val GlowCyan = Color(0xFF22D3EE)
private val GlowIndigo = Color(0xFF6366F1)
private val GlowViolet = Color(0xFF818CF8)
private val LockCardBg = Color(0xFF11172B)
private val LockCardBorder = Color(0xFF1E294B)
private val TextMain = Color(0xFFF8FAFC)
private val TextMuted = Color(0xFF94A3B8)
private val ExitRose = Color(0xFFFB7185)

class LockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = GlowIndigo,
                    secondary = GlowCyan,
                    background = LockBgTop,
                    surface = LockCardBg,
                    onBackground = TextMain,
                    onSurface = TextMain
                )
            ) {
                Screen()
            }
        }
    }

    private fun endSession() {
        Store.stop(this)
        stopService(Intent(this, LockService::class.java))
        finish()
    }

    @Composable
    private fun Screen() {
        BackHandler { /* back is disabled while locked */ }

        var left by remember { mutableLongStateOf((Store.end(this) - System.currentTimeMillis()).coerceAtLeast(0L)) }
        val totalMs = remember { Store.totalMs(this).coerceAtLeast(1L) }
        var excusesLeft by remember { mutableIntStateOf(Store.excusesLeft(this)) }
        var showExcuseDialog by remember { mutableStateOf(false) }
        var showExit by remember { mutableStateOf(false) }
        var typed by remember { mutableStateOf("") }

        LaunchedEffect(Unit) {
            while (true) {
                if (Store.isInExcuse(this@LockActivity) || !Store.active(this@LockActivity)) {
                    finish()
                    break
                }
                left = (Store.end(this@LockActivity) - System.currentTimeMillis()).coerceAtLeast(0L)
                excusesLeft = Store.excusesLeft(this@LockActivity)
                if (left <= 0L) {
                    finish()
                    break
                }
                delay(250)
            }
        }

        val rawProgress = (left.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        val animatedProgress by animateFloatAsState(
            targetValue = rawProgress,
            animationSpec = tween(durationMillis = 400, easing = LinearEasing),
            label = "ringProgress"
        )

        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val pulseAlpha by infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotPulse"
        )

        val endTimeText = remember(left / 60_000L) {
            DateFormat.getTimeFormat(this@LockActivity).format(Date(Store.end(this@LockActivity)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(LockBgTop, LockBgBottom)))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = LockCardBg,
                border = BorderStroke(1.dp, LockCardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(GlowCyan.copy(alpha = pulseAlpha), CircleShape)
                    )
                    Text(
                        "FOCUS LOCK ACTIVE",
                        color = TextMain,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Aesthetic Glowing Circular Progress Ring
            Box(
                modifier = Modifier.size(276.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 12.dp.toPx()
                    val diameter = size.minDimension - strokePx * 2
                    val topLeft = Offset(strokePx, strokePx)
                    val arcSize = Size(diameter, diameter)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = diameter / 2f

                    // Ambient glow behind ring
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                GlowIndigo.copy(alpha = 0.16f),
                                GlowCyan.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension / 1.85f
                        ),
                        radius = size.minDimension / 1.85f,
                        center = center
                    )

                    // Background track
                    drawArc(
                        color = RingTrack,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    val sweep = 360f * animatedProgress
                    if (sweep > 0.5f) {
                        // Rotate -90 deg so sweepGradient starts at 12 o'clock
                        rotate(degrees = -90f, pivot = center) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    0.0f to GlowCyan,
                                    0.5f to GlowIndigo,
                                    1.0f to GlowViolet,
                                    center = center
                                ),
                                startAngle = 0f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }

                        // Glowing tip dot
                        val tipAngleRad = Math.toRadians((sweep - 90f).toDouble())
                        val tipX = center.x + radius * cos(tipAngleRad).toFloat()
                        val tipY = center.y + radius * sin(tipAngleRad).toFloat()
                        drawCircle(
                            color = GlowCyan.copy(alpha = 0.35f),
                            radius = strokePx * 0.9f,
                            center = Offset(tipX, tipY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = strokePx * 0.38f,
                            center = Offset(tipX, tipY)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val s = (left / 1000L).coerceAtLeast(0L)
                    val hrs = s / 3600
                    val mins = (s % 3600) / 60
                    val secs = s % 60
                    val timeText = if (hrs > 0) {
                        "%02d:%02d:%02d".format(hrs, mins, secs)
                    } else {
                        "%02d:%02d".format(mins, secs)
                    }
                    Text(
                        text = timeText,
                        color = TextMain,
                        fontSize = if (hrs > 0) 44.sp else 54.sp,
                        fontWeight = FontWeight.Light,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Unlocks at $endTimeText",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // Excuse & Info Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (excusesLeft > 0) {
                    OutlinedButton(
                        onClick = { showExcuseDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, GlowCyan.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = LockCardBg
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Take Excuse · 10 min",
                                color = GlowCyan,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = GlowCyan.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    "$excusesLeft left",
                                    color = GlowCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        "No excuses remaining",
                        color = TextMuted.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                }

                Text(
                    "Calls and notifications still reach you.\nPull down the notification bar to read them.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )

                if (Store.allowExit(this@LockActivity)) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showExit = !showExit }) {
                        Text(
                            if (showExit) "Hide emergency exit" else "Emergency exit",
                            color = ExitRose.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    }
                    if (showExit) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LockCardBg,
                            border = BorderStroke(1.dp, ExitRose.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Type exactly to unlock:\n$EXIT_SENTENCE",
                                    color = TextMain,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                                OutlinedTextField(
                                    value = typed,
                                    onValueChange = {
                                        typed = it
                                        if (it == EXIT_SENTENCE) endSession()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = TextMain,
                                        unfocusedTextColor = TextMain,
                                        focusedBorderColor = ExitRose,
                                        unfocusedBorderColor = LockCardBorder
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showExcuseDialog) {
            AlertDialog(
                onDismissRequest = { showExcuseDialog = false },
                containerColor = LockCardBg,
                titleContentColor = TextMain,
                textContentColor = TextMuted,
                title = {
                    Text("Use 10-minute excuse?", fontWeight = FontWeight.SemiBold)
                },
                text = {
                    Text(
                        "Your phone will unlock for 10 minutes and the main focus timer will pause. After 10 minutes, the lock will automatically resume.\n\nExcuses remaining: $excusesLeft"
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showExcuseDialog = false
                            if (Store.takeExcuse(this@LockActivity)) {
                                ContextCompat.startForegroundService(
                                    this@LockActivity,
                                    Intent(this@LockActivity, LockService::class.java)
                                )
                                finish()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GlowIndigo)
                    ) {
                        Text("Start 10m Break", color = TextMain)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExcuseDialog = false }) {
                        Text("Stay Locked", color = TextMuted)
                    }
                }
            )
        }
    }
}

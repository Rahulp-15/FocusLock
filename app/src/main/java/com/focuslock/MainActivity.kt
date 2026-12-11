package com.focuslock

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val BgTop = Color(0xFF070913)
private val BgBottom = Color(0xFF0D1224)
private val CardBg = Color(0xFF11172B)
private val CardBorder = Color(0xFF1E294B)
private val CyanAccent = Color(0xFF22D3EE)
private val IndigoAccent = Color(0xFF6366F1)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFF94A3B8)

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = IndigoAccent,
                    secondary = CyanAccent,
                    background = BgTop,
                    surface = CardBg,
                    onBackground = TextPrimary,
                    onSurface = TextPrimary
                )
            ) {
                Home()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Store.active(this)) {
            startActivity(Intent(this, LockActivity::class.java))
            finish()
        } else {
            tick++
        }
    }

    private fun a11yOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val c = ComponentName(this, BlockerService::class.java)
        return s.contains(c.flattenToString()) || s.contains(c.flattenToShortString())
    }

    @Composable
    private fun Home() {
        val inExcuse = remember(tick) { Store.isInExcuse(this@MainActivity) }
        if (inExcuse) {
            ExcuseBreakScreen()
        } else {
            SetupScreen()
        }
    }

    @Composable
    private fun ExcuseBreakScreen() {
        var breakLeft by remember { mutableLongStateOf(Store.excuseEnd(this@MainActivity) - System.currentTimeMillis()) }
        val pausedRem = remember { Store.pausedRemaining(this@MainActivity) }
        val excusesLeft = remember { Store.excusesLeft(this@MainActivity) }

        LaunchedEffect(Unit) {
            while (true) {
                if (!Store.isInExcuse(this@MainActivity)) {
                    if (Store.active(this@MainActivity)) {
                        startActivity(Intent(this@MainActivity, LockActivity::class.java))
                        finish()
                    } else {
                        tick++
                    }
                    break
                }
                breakLeft = (Store.excuseEnd(this@MainActivity) - System.currentTimeMillis()).coerceAtLeast(0L)
                delay(250)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CardBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CyanAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            "EXCUSE BREAK ACTIVE",
                            color = CyanAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    val bs = (breakLeft / 1000L).coerceAtLeast(0L)
                    Text(
                        "%02d:%02d".format(bs / 60, bs % 60),
                        color = TextPrimary,
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Light,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )

                    val ps = (pausedRem / 1000L).coerceAtLeast(0L)
                    Text(
                        "Main timer paused (${ps / 60}m ${ps % 60}s left)\n$excusesLeft excuses remaining",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = {
                            Store.endExcuseEarly(this@MainActivity)
                            ContextCompat.startForegroundService(
                                this@MainActivity,
                                Intent(this@MainActivity, LockService::class.java)
                            )
                            startActivity(Intent(this@MainActivity, LockActivity::class.java))
                            finish()
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoAccent)
                    ) {
                        Text("Resume Focus Lock Now", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    }
                }
            }
        }
    }

    @Composable
    private fun SetupScreen() {
        var minutes by remember { mutableFloatStateOf(60f) }
        var excuses by remember { mutableIntStateOf(3) }
        var allowOpen by remember { mutableStateOf(false) }
        var allowExit by remember { mutableStateOf(true) }
        val enabled = remember(tick) { a11yOn() }
        val presets = listOf(25, 45, 60, 90, 120)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Focus Lock",
                    color = TextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Lock distractions away and stay on track",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }

            // Duration Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lock Duration", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        val mins = minutes.toInt()
                        val label = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "$mins min"
                        Text(label, color = CyanAccent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Slider(
                        value = minutes,
                        onValueChange = { minutes = it },
                        valueRange = 5f..240f,
                        steps = 46,
                        colors = SliderDefaults.colors(
                            thumbColor = CyanAccent,
                            activeTrackColor = IndigoAccent,
                            inactiveTrackColor = CardBorder
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val selected = minutes.toInt() == preset
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) IndigoAccent.copy(alpha = 0.28f) else BgTop,
                                border = BorderStroke(1.dp, if (selected) CyanAccent else CardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { minutes = preset.toFloat() }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (preset >= 60 && preset % 60 == 0) "${preset / 60}h" else "${preset}m",
                                        color = if (selected) TextPrimary else TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Excuses Card (1-10)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Excuses Allowed", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("10-min break per excuse · pauses lock timer", color = TextSecondary, fontSize = 12.sp)
                        }
                        Surface(
                            shape = CircleShape,
                            color = IndigoAccent.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.6f))
                        ) {
                            Text(
                                "$excuses",
                                color = CyanAccent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StepButton("-") { if (excuses > 1) excuses-- }
                        Slider(
                            value = excuses.toFloat(),
                            onValueChange = { excuses = it.roundToInt().coerceIn(1, 10) },
                            valueRange = 1f..10f,
                            steps = 8,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = CyanAccent,
                                activeTrackColor = IndigoAccent,
                                inactiveTrackColor = CardBorder
                            )
                        )
                        StepButton("+") { if (excuses < 10) excuses++ }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("1 excuse", color = TextSecondary, fontSize = 11.sp)
                        Text("10 excuses", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }

            // Options Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Allow WhatsApp & SMS", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("Notifications arrive either way", color = TextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = allowOpen,
                            onCheckedChange = { allowOpen = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = TextPrimary, checkedTrackColor = IndigoAccent)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Emergency Exit", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("Type a long sentence to quit early", color = TextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = allowExit,
                            onCheckedChange = { allowExit = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = TextPrimary, checkedTrackColor = IndigoAccent)
                        )
                    }
                }
            }

            if (!enabled) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1F1629),
                    border = BorderStroke(1.dp, Color(0xFF4C1D95)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Enable Accessibility Service",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Turn on Focus Lock in Accessibility settings. On Android 13+, if greyed out: App info > ⋮ > Allow restricted settings.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        OutlinedButton(
                            onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                            border = BorderStroke(1.dp, CyanAccent),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Open Accessibility Settings", color = CyanAccent)
                        }
                    }
                }
            }

            Button(
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = IndigoAccent,
                    disabledContainerColor = CardBorder
                ),
                onClick = {
                    Store.start(this@MainActivity, minutes.toInt(), excuses, allowOpen, allowExit)
                    ContextCompat.startForegroundService(
                        this@MainActivity,
                        Intent(this@MainActivity, LockService::class.java)
                    )
                    startActivity(Intent(this@MainActivity, LockActivity::class.java))
                    finish()
                }
            ) {
                Text(
                    "Start Focus Lock",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) TextPrimary else TextSecondary
                )
            }
        }
    }

    @Composable
    private fun StepButton(label: String, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(BgTop)
                .border(1.dp, CardBorder, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        }
    }
}

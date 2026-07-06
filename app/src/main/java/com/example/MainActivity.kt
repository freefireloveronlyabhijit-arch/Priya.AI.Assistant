package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.session.LiveSession
import com.example.session.SessionState
import com.example.tool.ToolManager
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private var liveSession: LiveSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Create the LiveSession using the activity lifecycle coroutine scope
        liveSession = LiveSession(applicationContext, lifecycleScope)

        setContent {
            MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF050505) // Frosted glass dark base
                ) {
                    PriyaMainScreen(liveSession = liveSession!!)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        liveSession?.release()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriyaMainScreen(liveSession: LiveSession) {
    val context = LocalContext.current
    
    // UI State collections
    val sessionState by liveSession.sessionState.collectAsState()
    val micAmplitude by liveSession.micAmplitude.collectAsState()
    val speakerAmplitude by liveSession.speakerAmplitude.collectAsState()
    val diagnosticLog by liveSession.diagnosticLog.collectAsState()
    val showMemoryHub by liveSession.showMemoryHubState.collectAsState()

    var showDiagnostics by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showMapsSheet by remember { mutableStateOf(false) }

    // Audio recording permission check
    val hasAudioPermission = remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission.value = isGranted
        if (isGranted) {
            liveSession.startSession()
        } else {
            Toast.makeText(context, "Microphone access is required to talk to Priya.", Toast.LENGTH_LONG).show()
        }
    }

    // Modern Frosted glass dark ambient gradient
    val dynamicBgBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF050505),
            Color(0xFF0A0B10),
            Color(0xFF050505)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(dynamicBgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Glowing Ambient Decorative Orbs matching the tailwind fuchsia/indigo ambient lights
        Box(
            modifier = Modifier
                .size(350.dp)
                .align(Alignment.TopStart)
                .offset(x = (-120).dp, y = (-80).dp)
                .blur(120.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF4F46E5).copy(alpha = 0.20f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(350.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 120.dp, y = 80.dp)
                .blur(120.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFD946EF).copy(alpha = 0.20f), Color.Transparent)
                    )
                )
        )

        // Main layout arrangement
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            
            // 1. TOP HEADER: Premium centered typography with dynamic state indicator
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Text(
                    text = "Priya",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.5).sp,
                    fontFamily = FontFamily.SansSerif
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val activeColor = when (sessionState) {
                        SessionState.DISCONNECTED -> Color(0xFF64748B) // Slate
                        SessionState.CONNECTING -> Color(0xFFFBBF24) // Amber
                        SessionState.LISTENING -> Color(0xFF22D3EE) // Cyan
                        SessionState.SPEAKING -> Color(0xFFD946EF) // Fuchsia
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(activeColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (sessionState) {
                            SessionState.DISCONNECTED -> "OFFLINE"
                            SessionState.CONNECTING -> "LINKING..."
                            SessionState.LISTENING -> "LISTENING"
                            SessionState.SPEAKING -> "TALKING"
                        },
                        color = activeColor.copy(alpha = 0.9f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.5.sp
                    )
                }
            }

            // 2. CENTRAL REGION: Frosted Glass Core and Concentric Breathing Rings
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                // Outer Concentric Orbits (From HTML styling)
                Box(
                    modifier = Modifier
                        .scale(1.1f)
                        .size(288.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .scale(1.25f)
                        .size(288.dp)
                        .border(1.dp, Color(0xFF6366F1).copy(alpha = 0.08f), CircleShape)
                )

                // Radial Glow Backdrop under core
                Box(
                    modifier = Modifier
                        .size(224.dp)
                        .blur(32.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF4F46E5).copy(alpha = 0.25f),
                                    Color(0xFF06B6D4).copy(alpha = 0.25f)
                                )
                            ),
                            shape = CircleShape
                        )
                )

                // Frosted Glass Ring
                Box(
                    modifier = Modifier
                        .size(224.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.04f))
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Inner directional lighting overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent)
                                )
                            )
                    )

                    // Core pulsing button
                    val coreBg = when (sessionState) {
                        SessionState.DISCONNECTED -> Color(0xFF4F46E5) // Indigo-500 style
                        SessionState.CONNECTING -> Color(0xFFD97706) // Amber-600
                        SessionState.LISTENING -> Color(0xFF06B6D4) // Cyan-500
                        SessionState.SPEAKING -> Color(0xFFD946EF) // Fuchsia-500
                    }

                    val coreShadowColor = when (sessionState) {
                        SessionState.DISCONNECTED -> Color(0xFF6366F1)
                        SessionState.CONNECTING -> Color(0xFFFBBF24)
                        SessionState.LISTENING -> Color(0xFF22D3EE)
                        SessionState.SPEAKING -> Color(0xFFD946EF)
                    }

                    val pulseTransition = rememberInfiniteTransition(label = "core_pulse")
                    val pulseScale by pulseTransition.animateFloat(
                        initialValue = 0.96f,
                        targetValue = 1.04f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1500, easing = EaseInOutSine),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulse_anim"
                    )

                    val amplitude = if (sessionState == SessionState.SPEAKING) speakerAmplitude else micAmplitude
                    val finalScale = (pulseScale + amplitude * 0.4f).coerceIn(0.85f, 1.8f)

                    Box(
                        modifier = Modifier
                            .scale(finalScale)
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(coreBg, coreBg.copy(alpha = 0.85f))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .clickable {
                                if (sessionState == SessionState.DISCONNECTED) {
                                    if (hasAudioPermission.value) {
                                        liveSession.startSession()
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                } else {
                                    liveSession.stopSession()
                                }
                            }
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(coreShadowColor.copy(alpha = 0.45f), Color.Transparent)
                                    ),
                                    radius = size.minDimension * 1.3f
                                )
                            }
                            .testTag("action_mic_orb"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (sessionState) {
                                SessionState.DISCONNECTED -> Icons.Default.PowerSettingsNew
                                SessionState.CONNECTING -> Icons.Default.HourglassEmpty
                                SessionState.LISTENING -> Icons.Outlined.Mic
                                SessionState.SPEAKING -> Icons.Default.VolumeUp
                            },
                            contentDescription = "Priya Voice Action Button",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            // 3. MID-BOTTOM: Animated responsive hint and visualizer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                // Interactive Status description text
                Text(
                    text = when (sessionState) {
                        SessionState.DISCONNECTED -> "\"Tap the glowing core to start talking.\""
                        SessionState.CONNECTING -> "\"Setting up secure audio-to-audio channel...\""
                        SessionState.LISTENING -> "\"I'm all ears! Go ahead, ask me anything or tell me a joke.\""
                        SessionState.SPEAKING -> "\"Priya is speaking. Speak to interrupt at any time.\""
                    },
                    color = Color(0xFF94A3B8),
                    fontStyle = FontStyle.Italic,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                // High fidelity bar waveform visualizer responsive to live amplitude
                FrostedGlassWaveform(
                    activeState = sessionState,
                    amplitude = if (sessionState == SessionState.SPEAKING) speakerAmplitude else micAmplitude,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                )
            }

            // 4. DIAGNOSTICS LOG PANEL (When active)
            if (showDiagnostics) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("diagnostics_panel"),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0x1A1E293B)
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SYSTEM LOGS / TOOL CALLS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF22D3EE),
                            letterSpacing = 1.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = diagnosticLog.ifEmpty { "Idle. No event logged yet." },
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f),
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 5. BOTTOM GLASS ACCESS BAR
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.06f)
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(28.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // SETTINGS
                    BottomBarButton(
                        icon = Icons.Default.Settings,
                        label = "Settings",
                        isActive = showSettingsSheet,
                        onClick = { showSettingsSheet = true }
                    )

                    // SEARCH
                    BottomBarButton(
                        icon = Icons.Default.Search,
                        label = "Search",
                        isActive = showSearchSheet,
                        onClick = { showSearchSheet = true }
                    )

                    // MEMORY
                    BottomBarButton(
                        icon = Icons.Default.Psychology,
                        label = "Memory",
                        isActive = showMemoryHub,
                        onClick = { liveSession.setShowMemoryHub(true) }
                    )

                    // MAPS
                    BottomBarButton(
                        icon = Icons.Default.Map,
                        label = "Maps",
                        isActive = showMapsSheet,
                        onClick = { showMapsSheet = true }
                    )

                    // LOGS TOGGLE
                    BottomBarButton(
                        icon = Icons.Default.History,
                        label = "Logs",
                        isActive = showDiagnostics,
                        onClick = { showDiagnostics = !showDiagnostics }
                    )
                }
            }

            // Elegant Android bottom bar notch/handle representation
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .padding(bottom = 2.dp)
            )
        }

        // Popup Dialogs implementing the high-fidelity frosted glass theme
        if (showSettingsSheet) {
            FrostedGlassDialog(
                title = "Priya Settings",
                onDismissRequest = { showSettingsSheet = false }
            ) {
                Text(
                    text = "Gemini Live API Channel",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Priya communicates securely through Gemini's low-latency, bidirectional audio websocket. This enables lightning-fast voice-to-voice conversation.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.6f),
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Credential Authentication Status",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                val apiKey = BuildConfig.GEMINI_API_KEY
                val isKeyActive = apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY_DEFAULT_VALUE" && apiKey != "MY_GEMINI_API_KEY"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isKeyActive) Color(0xFF00FFCC) else Color(0xFFFF3366))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isKeyActive) "GEMINI_API_KEY is active and loaded" else "GEMINI_API_KEY is missing!",
                        fontSize = 12.sp,
                        color = if (isKeyActive) Color(0xFF00FFCC) else Color(0xFFFF3366),
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "API keys are securely configured using the Secrets Panel in the AI Studio editor. They are loaded at build time without exposing them in public repositories.",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.45f),
                    lineHeight = 15.sp
                )
            }
        }

        if (showSearchSheet) {
            var query by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()
            val toolManager = remember { ToolManager(context, liveSession.memoryRepository) }

            FrostedGlassDialog(
                title = "Instant Search",
                onDismissRequest = { showSearchSheet = false }
            ) {
                Text(
                    text = "Type a search query below to launch an instant search using Priya's web tool.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("E.g., Latest tech news", color = Color.White.copy(alpha = 0.35f)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.White.copy(alpha = 0.04f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                        focusedBorderColor = Color(0xFF22D3EE),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        cursorColor = Color(0xFF22D3EE)
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (query.isNotBlank()) {
                            scope.launch {
                                toolManager.executeTool("searchGoogle", JSONObject().put("query", query).toString())
                                showSearchSheet = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6366F1)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Search Google", color = Color.White)
                }
            }
        }

        if (showMapsSheet) {
            var location by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()
            val toolManager = remember { ToolManager(context, liveSession.memoryRepository) }

            FrostedGlassDialog(
                title = "Maps & Navigation",
                onDismissRequest = { showMapsSheet = false }
            ) {
                Text(
                    text = "Search for cities, landmarks, or addresses to open navigation and maps instantly.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    placeholder = { Text("E.g., Central Park, NY", color = Color.White.copy(alpha = 0.35f)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.White.copy(alpha = 0.04f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                        focusedBorderColor = Color(0xFF22D3EE),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        cursorColor = Color(0xFF22D3EE)
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (location.isNotBlank()) {
                            scope.launch {
                                toolManager.executeTool("openMaps", JSONObject().put("query", location).toString())
                                showMapsSheet = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6366F1)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Explore Location", color = Color.White)
                }
            }
        }

        if (showMemoryHub) {
            PriyaMemoryHub(
                liveSession = liveSession,
                onDismissRequest = { liveSession.setShowMemoryHub(false) }
            )
        }
    }
}

@Composable
fun BottomBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tint = if (isActive) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.5f)
    val bgModifier = if (isActive) {
        Modifier.background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
    } else Modifier

    Column(
        modifier = Modifier
            .size(width = 60.dp, height = 52.dp)
            .then(bgModifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null, // ripple handled globally or disabled for pristine look
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label.uppercase(),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = tint,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun FrostedGlassWaveform(
    activeState: SessionState,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val barCount = 12
    val infiniteTransition = rememberInfiniteTransition(label = "waveform_anim")
    
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeState == SessionState.DISCONNECTED) {
            repeat(barCount) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(4.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                )
            }
        } else {
            repeat(barCount) { index ->
                val waveFactor = sin((index.toFloat() / barCount.toFloat()) * PI.toFloat()).toFloat()
                val phaseOffset by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 2 * PI.toFloat(),
                    animationSpec = infiniteRepeatable(
                        animation = tween(1200 + index * 80, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "bar_phase_$index"
                )
                
                val noise = sin(phaseOffset).toFloat() * 0.15f
                val scale = (amplitude * waveFactor * 1.6f + noise).coerceIn(0.1f, 1.0f)
                val targetHeight = (8.dp + (32.dp * scale))

                val barColor = when (activeState) {
                    SessionState.LISTENING -> {
                        if (index % 3 == 0) Color(0xFF22D3EE)
                        else if (index % 3 == 1) Color(0xFF6366F1)
                        else Color.White
                    }
                    SessionState.SPEAKING -> {
                        if (index % 3 == 0) Color(0xFFD946EF)
                        else if (index % 3 == 1) Color(0xFF6366F1)
                        else Color.White
                    }
                    else -> Color.White.copy(alpha = 0.3f)
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(4.dp)
                        .height(targetHeight)
                        .clip(RoundedCornerShape(2.dp))
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
fun FrostedGlassDialog(
    title: String,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        confirmButton = {},
        dismissButton = {},
        shape = RoundedCornerShape(28.dp),
        containerColor = Color.Transparent,
        title = null,
        text = {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0x1E10121C)
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                shape = RoundedCornerShape(28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(onClick = onDismissRequest) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    content()
                }
            }
        }
    )
}

@Composable
fun GlowingHalo(
    color: Color,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val breatheProgress by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val scaleFactor = (breatheProgress + (amplitude * 0.4f)).coerceIn(0.8f, 2.0f)

    Box(
        modifier = modifier
            .scale(scaleFactor)
            .size(190.dp)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.25f), color.copy(alpha = 0.05f), Color.Transparent)
                    ),
                    radius = size.minDimension / 1.1f
                )
            }
    )

    // Animated secondary ripple ring expanding outwards
    val rippleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseOutQuad),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple"
    )

    val rippleScale = (1.0f + rippleProgress * 0.8f)
    Box(
        modifier = modifier
            .scale(rippleScale)
            .size(180.dp)
            .drawBehind {
                drawCircle(
                    color = color.copy(alpha = (1f - rippleProgress) * 0.3f),
                    radius = size.minDimension / 2.2f,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
    )
}

@Composable
fun CircularOrbitingRing(
    color: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "rotation")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    Box(
        modifier = modifier
            .size(200.dp)
            .drawBehind {
                // Orbit trace
                drawCircle(
                    color = color.copy(alpha = 0.12f),
                    radius = size.minDimension / 2.2f,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Orbiting node calculations
                val radius = size.minDimension / 2.2f
                val radian = angle * (PI / 180f)
                val nodeX = (size.width / 2f) + radius * kotlin.math.cos(radian).toFloat()
                val nodeY = (size.height / 2f) + radius * sin(radian).toFloat()

                // Draw glowing node
                drawCircle(
                    color = color,
                    radius = 8.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.5f), Color.Transparent)
                    ),
                    radius = 20.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
            }
    )
}

@Composable
fun LiveWaveformVisualizer(
    activeState: SessionState,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val phaseOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerY = height / 2

        if (activeState == SessionState.DISCONNECTED) {
            // Draw flat line with subtle static noise
            val path = Path()
            path.moveTo(0f, centerY)
            for (x in 0..width.toInt() step 10) {
                path.lineTo(x.toFloat(), centerY)
            }
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.15f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            return@Canvas
        }

        // Ambient Voice Wave (Reactive to audio capture)
        val activeAmplitude = (amplitude * 0.7f).coerceIn(0.04f, 1.0f)

        // Wave 1 - Primary Cyan Glow
        val path1 = Path()
        path1.moveTo(0f, centerY)
        for (x in 0..width.toInt() step 6) {
            val progress = x.toFloat() / width
            // Attenuate waves at the edge so it enters and exits flat
            val edgeEnvelope = sin(progress * PI.toFloat())
            val radian = progress * 2 * PI.toFloat() * 3.5f // 3.5 wave cycles
            val phase = phaseOffset * (PI.toFloat() / 180f)
            val y = centerY + sin(radian - phase) * (height / 2.2f) * activeAmplitude * edgeEnvelope
            path1.lineTo(x.toFloat(), y)
        }
        drawPath(
            path = path1,
            color = Color(0xFF00F0FF),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        // Wave 2 - Orchid Purple Overlay
        val path2 = Path()
        path2.moveTo(0f, centerY)
        for (x in 0..width.toInt() step 6) {
            val progress = x.toFloat() / width
            val edgeEnvelope = sin(progress * PI.toFloat())
            val radian = progress * 2 * PI.toFloat() * 4.5f // 4.5 wave cycles
            val phase = (phaseOffset + 120f) * (PI.toFloat() / 180f)
            val y = centerY + sin(radian + phase) * (height / 2.8f) * activeAmplitude * 0.8f * edgeEnvelope
            path2.lineTo(x.toFloat(), y)
        }
        drawPath(
            path = path2,
            color = Color(0xFFD000FF),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        )

        // Wave 3 - Gentle White Spark Line
        val path3 = Path()
        path3.moveTo(0f, centerY)
        for (x in 0..width.toInt() step 6) {
            val progress = x.toFloat() / width
            val edgeEnvelope = sin(progress * PI.toFloat())
            val radian = progress * 2 * PI.toFloat() * 2.5f // 2.5 cycles
            val phase = (phaseOffset - 60f) * (PI.toFloat() / 180f)
            val y = centerY + sin(radian + phase) * (height / 3.2f) * activeAmplitude * 0.6f * edgeEnvelope
            path3.lineTo(x.toFloat(), y)
        }
        drawPath(
            path = path3,
            color = Color.White.copy(alpha = 0.5f),
            style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriyaMemoryHub(
    liveSession: LiveSession,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val allFacts by liveSession.memoryRepository.allFactsFlow.collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    
    // Add Memory Form state
    var showAddDialog by remember { mutableStateOf(false) }
    var addCategory by remember { mutableStateOf("preference") }
    var addTag by remember { mutableStateOf("") }
    var addText by remember { mutableStateOf("") }
    var addImportance by remember { mutableIntStateOf(3) }

    // Edit Memory state
    var editingFact by remember { mutableStateOf<com.example.database.MemoryFact?>(null) }
    var editCategory by remember { mutableStateOf("") }
    var editTag by remember { mutableStateOf("") }
    var editText by remember { mutableStateOf("") }
    var editImportance by remember { mutableIntStateOf(3) }

    // Import State
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }

    val categories = listOf("All", "identity", "preference", "personality", "relationship", "project", "knowledge", "note", "reminder")

    val filteredFacts = allFacts.filter { fact ->
        val matchesCategory = selectedCategory == "All" || fact.category.lowercase() == selectedCategory.lowercase()
        val matchesSearch = searchQuery.isBlank() || 
                fact.category.contains(searchQuery, ignoreCase = true) ||
                fact.tag.contains(searchQuery, ignoreCase = true) ||
                fact.text.contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesSearch
    }

    FrostedGlassDialog(
        title = "Priya's Memory Hub",
        onDismissRequest = onDismissRequest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
        ) {
            Text(
                text = "Priya continuously learns details about you during conversations. Here, you can visually browse, edit, delete, export, or import her stored memories.",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.5f),
                lineHeight = 15.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            // EXPORT / IMPORT / CLEAR ALL buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Export Button
                Button(
                    onClick = {
                        coroutineScope.launch {
                            val json = liveSession.memoryRepository.exportMemoriesToJsonString()
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("Priya Memories", json)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Memories exported and copied to clipboard!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export", fontSize = 11.sp, color = Color.White)
                }

                // Import Button
                Button(
                    onClick = { showImportDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import", fontSize = 11.sp, color = Color.White)
                }

                // Clear All Button
                Button(
                    onClick = {
                        coroutineScope.launch {
                            liveSession.memoryRepository.clearAllFacts()
                            Toast.makeText(context, "Wiped all memories completely.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0x33EF4444)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFEF4444))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear All", fontSize = 11.sp, color = Color(0xFFEF4444))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Bar & Add Button row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search memories...", color = Color.White.copy(alpha = 0.35f), fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.White.copy(alpha = 0.03f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                        focusedBorderColor = Color(0xFF22D3EE),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                        cursorColor = Color(0xFF22D3EE)
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        addCategory = "preference"
                        addTag = ""
                        addText = ""
                        addImportance = 3
                        showAddDialog = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFF6366F1), RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Custom Memory", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Categories horizontal scroll list
            ScrollableTabRow(
                selectedTabIndex = categories.indexOf(selectedCategory).coerceAtLeast(0),
                edgePadding = 0.dp,
                containerColor = Color.Transparent,
                contentColor = Color.White,
                indicator = {},
                divider = {}
            ) {
                categories.forEach { cat ->
                    val isSelected = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected) Color(0xFF22D3EE).copy(alpha = 0.15f)
                                else Color.White.copy(alpha = 0.03f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.05f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cat.replaceFirstChar { it.uppercase() },
                            color = if (isSelected) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Empty state check
            if (filteredFacts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (searchQuery.isBlank()) "No memories in this category yet." else "No memories match your search.",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.35f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(filteredFacts) { fact ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.04f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Category Tag
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF22D3EE).copy(alpha = 0.1f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = fact.category.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF22D3EE),
                                            letterSpacing = 0.5.sp
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // Importance stars
                                        repeat(fact.importance) {
                                            Text("★", color = Color(0xFFFFB000), fontSize = 11.sp)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        
                                        // Edit button
                                        IconButton(
                                            onClick = {
                                                editingFact = fact
                                                editCategory = fact.category
                                                editTag = fact.tag
                                                editText = fact.text
                                                editImportance = fact.importance
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit memory",
                                                tint = Color.White.copy(alpha = 0.5f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))

                                        // Delete button
                                        IconButton(
                                            onClick = {
                                                coroutineScope.launch {
                                                    liveSession.memoryRepository.deleteFactById(fact.id)
                                                    Toast.makeText(context, "Memory deleted.", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete memory",
                                                tint = Color(0xFFEF4444).copy(alpha = 0.6f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "[${fact.tag}]",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.4f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = fact.text,
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- MANUAL ADD MEMORY DIALOG ---
    if (showAddDialog) {
        FrostedGlassDialog(
            title = "Add Custom Memory",
            onDismissRequest = { showAddDialog = false }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Category", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                OutlinedTextField(
                    value = addCategory,
                    onValueChange = { addCategory = it },
                    placeholder = { Text("E.g., preference, identity, relationship", color = Color.White.copy(alpha = 0.35f)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF22D3EE), unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("Memory Descriptor Tag (snake_case)", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                OutlinedTextField(
                    value = addTag,
                    onValueChange = { addTag = it },
                    placeholder = { Text("E.g., favorite_color, birthday, dog_name", color = Color.White.copy(alpha = 0.35f)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF22D3EE), unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("Fact / Memory Statement", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                OutlinedTextField(
                    value = addText,
                    onValueChange = { addText = it },
                    placeholder = { Text("The user loves playing basketball on weekends.", color = Color.White.copy(alpha = 0.35f)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF22D3EE), unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("Importance: $addImportance/5", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                Slider(
                    value = addImportance.toFloat(),
                    onValueChange = { addImportance = it.toInt() },
                    valueRange = 1f..5f,
                    steps = 3,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF22D3EE), activeTrackColor = Color(0xFF22D3EE))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (addCategory.isNotBlank() && addTag.isNotBlank() && addText.isNotBlank()) {
                            coroutineScope.launch {
                                liveSession.memoryRepository.insertFact(addCategory, addTag, addText, addImportance)
                                showAddDialog = false
                                Toast.makeText(context, "Memory added!", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, "All fields are required.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE))
                ) {
                    Text("Add Memory", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // --- MANUAL EDIT MEMORY DIALOG ---
    if (editingFact != null) {
        FrostedGlassDialog(
            title = "Edit Memory",
            onDismissRequest = { editingFact = null }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Category", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                OutlinedTextField(
                    value = editCategory,
                    onValueChange = { editCategory = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF22D3EE), unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("Memory Descriptor Tag (snake_case)", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                OutlinedTextField(
                    value = editTag,
                    onValueChange = { editTag = it },
                    enabled = false, // tag is primary identifier for edits
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        disabledTextColor = Color.White.copy(alpha = 0.4f),
                        disabledBorderColor = Color.White.copy(alpha = 0.05f)
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("Fact / Memory Statement", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF22D3EE), unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("Importance: $editImportance/5", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                Slider(
                    value = editImportance.toFloat(),
                    onValueChange = { editImportance = it.toInt() },
                    valueRange = 1f..5f,
                    steps = 3,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF22D3EE), activeTrackColor = Color(0xFF22D3EE))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (editCategory.isNotBlank() && editText.isNotBlank()) {
                            coroutineScope.launch {
                                liveSession.memoryRepository.insertManualFact(
                                    editingFact!!.copy(
                                        category = editCategory,
                                        text = editText,
                                        importance = editImportance,
                                        updatedTime = System.currentTimeMillis()
                                    )
                                )
                                editingFact = null
                                Toast.makeText(context, "Memory updated!", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, "Category and statement cannot be empty.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE))
                ) {
                    Text("Save Changes", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // --- MANUAL IMPORT MEMORIES DIALOG ---
    if (showImportDialog) {
        FrostedGlassDialog(
            title = "Import Memories (JSON)",
            onDismissRequest = { showImportDialog = false }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Paste the JSON array of exported memories below, then click Import. This will merge them with your existing local database.",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.5f),
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = importJsonText,
                    onValueChange = { importJsonText = it },
                    placeholder = { Text("Paste exported JSON array here...", color = Color.White.copy(alpha = 0.3f), fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF22D3EE), unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (importJsonText.isNotBlank()) {
                            coroutineScope.launch {
                                val success = liveSession.memoryRepository.importMemoriesFromJsonString(importJsonText)
                                if (success) {
                                    showImportDialog = false
                                    Toast.makeText(context, "Memories imported and merged successfully!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to import. Invalid JSON format.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE))
                ) {
                    Text("Verify & Import", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


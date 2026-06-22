package com.example

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalEmerald
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

// Mock Target Class for the Arena
data class PracticeTarget(
    val id: Int,
    var rx: Float, // Relative X (0.1 to 0.9)
    var ry: Float, // Relative Y (0.1 to 0.9)
    var vx: Float, // Velocity X
    var vy: Float, // Velocity Y
    var isHeader: Boolean = false,
    var label: String = "Bot",
    var lastHitTime: Long = 0,
    var selectionProgress: Float = 0f
)

class MainActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = getSharedPreferences("stealth_prefs", Context.MODE_PRIVATE)

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    StealthAppMain(
                        modifier = Modifier.padding(innerPadding),
                        prefs = prefs,
                        activity = this
                    )
                }
            }
        }
    }
}

@Composable
fun StealthAppMain(
    modifier: Modifier = Modifier,
    prefs: SharedPreferences,
    activity: MainActivity
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Acceptance state
    var acceptedDisclaimer by remember {
        mutableStateOf(prefs.getBoolean("accepted_disclaimer_v2", false))
    }

    // Active screen navigation
    // 0 = Dashboard/Arena, 1 = Config/Terminal, 2 = Help/ToS
    var currentTab by remember { mutableStateOf(0) }

    // Settings State
    val settings by StealthStateController.settings.collectAsState()
    val isOverlayActive by StealthStateController.isServiceRunning.collectAsState()
    val isEngineActive by StealthStateController.isDetectionActive.collectAsState()
    val lockedTargetName by StealthStateController.targetLocked.collectAsState()
    val aimOffset by StealthStateController.currentAimOffset.collectAsState()
    val logs by StealthStateController.logsList.collectAsState()
    val measuredFps by StealthStateController.engineFps.collectAsState()
    val measuredDelay by StealthStateController.simulatedLatency.collectAsState()

    // Mock targets database
    val targetList = remember {
        mutableStateListOf(
            PracticeTarget(1, 0.2f, 0.4f, 0.005f, 0.003f, true, "Ranger_Bot"),
            PracticeTarget(2, 0.7f, 0.3f, -0.004f, 0.006f, false, "Assault_Bot"),
            PracticeTarget(3, 0.5f, 0.7f, 0.006f, -0.004f, true, "Specter_Bot")
        )
    }

    // Hit coordinates for splash animation
    var hitIndicator by remember { mutableStateOf<Pair<Offset, Boolean>?>(null) } // true = hit, false = miss

    // Game Practice Loop
    LaunchedEffect(isEngineActive, settings) {
        var tickCounter = 0L
        while (true) {
            // Update enemy positions
            targetList.forEach { target ->
                target.rx += target.vx
                target.ry += target.vy

                // Bounce boundaries
                if (target.rx <= 0.1f || target.rx >= 0.9f) {
                    target.vx = -target.vx
                    target.rx = target.rx.coerceIn(0.1f, 0.9f)
                }
                if (target.ry <= 0.1f || target.ry >= 0.9f) {
                    target.vy = -target.vy
                    target.ry = target.ry.coerceIn(0.1f, 0.9f)
                }
            }

            // AI Simulator Engine inside App
            if (isEngineActive) {
                tickCounter++
                
                // Emulate irregular randomized tick rates (150ms to 400ms)
                val randomizedTickLimit = Random.nextInt(2, 5)
                if (tickCounter % randomizedTickLimit == 0L) {
                    
                    // Search for first target within simulated crop window (center 60% of screen)
                    val candidate = targetList.firstOrNull { t ->
                        t.rx in 0.22f..0.78f && t.ry in 0.22f..0.78f
                    }

                    if (candidate != null) {
                        // confidence calculation
                        val confidence = Random.nextFloat() * 0.35f + 0.65f // 0.65 to 1.00
                        
                        if (confidence >= settings.confidenceThreshold) {
                            // Target Locked! Calculate locked coordinate with human-noise
                            val priorityItem = if (settings.focusPriority == FocusPriority.HEAD) "HEAD" else "CHEST"
                            
                            // Human Aim offset noise
                            val maxNoise = settings.aimOffsetNoise
                            val finalNoiseX = (Random.nextFloat() * 2f - 1f) * maxNoise
                            val finalNoiseY = (Random.nextFloat() * 2f - 1f) * maxNoise
                            
                            StealthStateController.setTargetLocked(candidate.label, Pair(finalNoiseX, finalNoiseY))
                            
                            // Shoot delay simulation (Variable reaction: e.g. 200-500ms)
                            val variableDelay = Random.nextRangeInt(settings.variableShootDelayMin, settings.variableShootDelayMax)
                            delay(variableDelay.toLong() / 4) // scaled simulation time
                            
                            // Miss simulator rate check
                            val isMiss = Random.nextFloat() < settings.missSimulationRate
                            
                            // Visual splash indicator offset
                            val arenaTargetX = candidate.rx
                            val arenaTargetY = if (settings.focusPriority == FocusPriority.HEAD) candidate.ry - 0.05f else candidate.ry
                            
                            if (isMiss) {
                                hitIndicator = Pair(Offset(arenaTargetX + 0.04f, arenaTargetY + 0.03f), false)
                                StealthStateController.addLog("LOCK: Locked ${candidate.label} but misdirection applied [Miss rate triggered]")
                            } else {
                                candidate.lastHitTime = System.currentTimeMillis()
                                hitIndicator = Pair(Offset(arenaTargetX + (finalNoiseX/1000f), arenaTargetY + (finalNoiseY/1000f)), true)
                                StealthStateController.addLog("SHOOT: Fired at ${candidate.label} $priorityItem (Conf: ${String.format("%.2f", confidence)}) in burst limit")
                            }
                        } else {
                            StealthStateController.addLog("DET: Detected ${candidate.label} below threshold density (${String.format("%.2f", confidence)})")
                            StealthStateController.setTargetLocked(null)
                        }
                    } else {
                        StealthStateController.setTargetLocked(null)
                    }
                }
            } else {
                StealthStateController.setTargetLocked(null)
            }

            // Clear hit splash after 150ms
            if (hitIndicator != null) {
                delay(120)
                hitIndicator = null
            }

            // Control simulation FPS rate
            delay(33) // ~30fps visual tick rate
        }
    }

    if (!acceptedDisclaimer) {
        // Render Disclaimer Shield (Crucial Goal Requirement)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, TacticalCrimson.copy(alpha = 0.5f)),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Security Alert",
                                tint = TacticalCrimson,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "STRICT DISCLAIMER",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalCrimson,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                            )
                        }

                        Divider(color = Color(0xFF24303F), modifier = Modifier.padding(vertical = 12.dp))

                        Text(
                            text = "This application, \"FF Stealth Panel\", is created exclusively as an educational practice helper, offline trainer, and behavioral research modeling instrument.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            lineHeight = 22.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "RULES OF RECONSTRUCTION:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TacticalAmber,
                            fontFamily = FontFamily.Monospace
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val bulletStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                        Text("• Offline practicing and local single-player training simulation ONLY.", style = bulletStyle)
                        Text("• Using overlays or click tools in competitive networks/ranked multiplayer violates Terms of Service and results in irreversible bans.", style = bulletStyle)
                        Text("• The developer takes absolutely no responsibility for third party accounts or actions.", style = bulletStyle)
                        Text("• No guarantee of undetectability. Modern anti-cheat engines utilize behavioral analysis (aim speed, click periodicity, snap mechanics) which will flag non-human inputs easily.", style = bulletStyle)

                        Spacer(modifier = Modifier.height(16.dp))

                        var checkedAccept by remember { mutableStateOf(false) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { checkedAccept = !checkedAccept }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = checkedAccept,
                                onCheckedChange = { checkedAccept = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = TacticalCrimson,
                                    uncheckedColor = Color.White.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.testTag("disclaimer_checkbox")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "I explicitly acknowledge understanding all legal liabilities, rules and risks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = {
                                if (checkedAccept) {
                                    prefs.edit().putBoolean("accepted_disclaimer_v2", true).apply()
                                    acceptedDisclaimer = true
                                    StealthStateController.addLog("SYS: User unlocked security shield successfully")
                                }
                            },
                            enabled = checkedAccept,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TacticalCrimson,
                                disabledContainerColor = Color.Gray.copy(alpha = 0.4f),
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("unlock_panels_button")
                        ) {
                            Text(
                                "UNLOCK SECURE PANELS",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    } else {
        // App Unlocked Screen
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0F141C))
        ) {
            // Header Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B0E14))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LogoBlock()

                    // Quick reset button
                    IconButton(
                        onClick = {
                            prefs.edit().putBoolean("accepted_disclaimer_v2", false).apply()
                            acceptedDisclaimer = false
                            StealthStateController.setServiceRunning(false)
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock Panels",
                            tint = TacticalAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Main Content Area with Bottom Navigation
            Box(
                modifier = Modifier
                    .weight(1.5f)
                    .fillMaxWidth()
            ) {
                when (currentTab) {
                    0 -> DashboardAndArena(
                        targetList = targetList,
                        hitIndicator = hitIndicator,
                        settings = settings,
                        isOverlayActive = isOverlayActive,
                        isEngineActive = isEngineActive,
                        lockedTargetName = lockedTargetName,
                        measuredFps = measuredFps,
                        measuredDelay = measuredDelay,
                        context = context
                    )
                    1 -> TuningTerminalConsole(
                        settings = settings,
                        logs = logs
                    )
                    2 -> HelpGuideToS()
                }
            }

            // Premium Draggable Navigation Selector
            NavigationBar(
                containerColor = Color(0xFF0F141C),
                tonalElevation = 8.dp,
                modifier = Modifier.height(72.dp)
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.Build, "Arena & Control") },
                    label = { Text("Practice Arena", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TacticalCyan,
                        selectedTextColor = TacticalCyan,
                        unselectedIconColor = Color.White.copy(alpha = 0.5f),
                        unselectedTextColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("nav_arena_tab")
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.Settings, "Tuning Terminal") },
                    label = { Text("Stealth Tuning", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TacticalCyan,
                        selectedTextColor = TacticalCyan,
                        unselectedIconColor = Color.White.copy(alpha = 0.5f),
                        unselectedTextColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("nav_tuning_tab")
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.Info, "Ethics Guide") },
                    label = { Text("Disclaimer Guide", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TacticalCyan,
                        selectedTextColor = TacticalCyan,
                        unselectedIconColor = Color.White.copy(alpha = 0.5f),
                        unselectedTextColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("nav_help_tab")
                )
            }
        }
    }
}

// Custom formatted Logo heading
@Composable
fun LogoBlock() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(TacticalCyan, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "FF",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = Color.Black,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                "STEALTH PANEL",
                fontSize = 14.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(6.dp).background(TacticalEmerald, CircleShape))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    "SECURE EDUCATIONAL MODE",
                    fontSize = 8.sp,
                    color = TacticalEmerald,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

// Tab 0: Game Arena and Main controllers
@Composable
fun DashboardAndArena(
    targetList: List<PracticeTarget>,
    hitIndicator: Pair<Offset, Boolean>?,
    settings: StealthSettings,
    isOverlayActive: Boolean,
    isEngineActive: Boolean,
    lockedTargetName: String?,
    measuredFps: Int,
    measuredDelay: Int,
    context: Context
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Main Activators Card
        Surface(
            color = Color(0xFF161F2C),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF283446))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "ACTIVE SYSTEM SERVICE BACKBONE",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = TacticalCyan,
                    letterSpacing = 1.sp
                )
                
                Divider(color = Color(0xFF24303F), modifier = Modifier.padding(vertical = 10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Interactive Overlay Panel", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                        Text(
                            "Draws the real floating trigger bubble on top of other applications",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }

                    Switch(
                        checked = isOverlayActive,
                        onCheckedChange = { active ->
                            if (active) {
                                // Request overlay permission safely
                                if (!Settings.canDrawOverlays(context)) {
                                    val overlayIntent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    ).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(overlayIntent)
                                    StealthStateController.addLog("SYS: Requested window overlay permission")
                                } else {
                                    try {
                                        Intent(context, StealthOverlayService::class.java).also {
                                            context.startForegroundService(it)
                                        }
                                        StealthStateController.addLog("SYS: Flying overlay initialized")
                                    } catch (e: Exception) {
                                        StealthStateController.addLog("ERR: Start failed: ${e.localizedMessage}")
                                    }
                                }
                            } else {
                                try {
                                    Intent(context, StealthOverlayService::class.java).also {
                                        context.stopService(it)
                                    }
                                    StealthStateController.addLog("SYS: Stopped floating overlay window")
                                } catch (e: Exception) {
                                    StealthStateController.addLog("ERR: Stop failed: ${e.localizedMessage}")
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = TacticalCyan
                        ),
                        modifier = Modifier.testTag("overlay_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Detection Engine Logic", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                        Text(
                            "Toggles target coordinates tracking and simulation calculations",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }

                    Switch(
                        checked = isEngineActive,
                        onCheckedChange = { active ->
                            StealthStateController.setDetectionActive(active)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = TacticalCrimson
                        ),
                        modifier = Modifier.testTag("detection_switch")
                    )
                }
            }
        }

        // Live Mock Aim Arena Component
        Text(
            text = "OFFLINE TARGET DISPATCH PRACTICE ARENA",
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 1.sp
        )

        Surface(
            color = Color(0xFF0F141C),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(2.dp, if (isEngineActive) TacticalCrimson.copy(alpha = 0.6f) else Color(0xFF283446)),
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val arenaWidth = constraints.maxWidth.toFloat()
                val arenaHeight = constraints.maxHeight.toFloat()

                // Capture tap manually inside the practicing field
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isEngineActive) {
                            detectTapGestures(
                                onTap = { offset ->
                                    // Manual Click tracking
                                    StealthStateController.addLog("MANUAL: Tapped arena at coordinate (x=${offset.x.toInt()}, y=${offset.y.toInt()})")
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // 1. Draw Simulated Capture grid crop overlay (Center search zone - requested)
                        val cropBoxW = arenaWidth * 0.6f
                        val cropBoxH = arenaHeight * 0.6f
                        val cropBoxX = (arenaWidth - cropBoxW) / 2
                        val cropBoxY = (arenaHeight - cropBoxH) / 2

                        drawRect(
                            color = if (isEngineActive) TacticalCrimson.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.02f),
                            topLeft = Offset(cropBoxX, cropBoxY),
                            size = Size(cropBoxW, cropBoxH)
                        )
                        drawRect(
                            color = if (isEngineActive) TacticalCrimson.copy(alpha = 0.3f) else Color(0xFF283446),
                            topLeft = Offset(cropBoxX, cropBoxY),
                            size = Size(cropBoxW, cropBoxH),
                            style = Stroke(
                                width = 2f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                            )
                        )

                        // Technical grid markings
                        drawCircle(
                            color = Color(0xFF283446).copy(alpha = 0.4f),
                            center = Offset(arenaWidth / 2, arenaHeight / 2),
                            radius = 40f,
                            style = Stroke(width = 1f)
                        )

                        // 2. Draw active targets
                        targetList.forEach { target ->
                            val tX = target.rx * arenaWidth
                            val tY = target.ry * arenaHeight

                            // Main body target capsule
                            drawRoundRect(
                                color = Color(0xFF1B2C3F),
                                topLeft = Offset(tX - 18f, tY - 10f),
                                size = Size(36f, 65f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
                            )
                            drawRoundRect(
                                color = if (target.label == lockedTargetName) TacticalCrimson else Color(0xFF455A64),
                                topLeft = Offset(tX - 18f, tY - 10f),
                                size = Size(36f, 65f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                                style = Stroke(width = 2f)
                            )

                            // Head hitbox prioritizing (yellow center)
                            val headY = tY - 24f
                            drawCircle(
                                color = if (target.label == lockedTargetName) TacticalCrimson else TacticalAmber,
                                radius = 12f,
                                center = Offset(tX, headY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 4f,
                                center = Offset(tX, headY)
                            )

                            // Locked text labeling
                            val ms = System.currentTimeMillis()
                            val wasHitJustNow = (ms - target.lastHitTime) < 300
                            if (wasHitJustNow) {
                                drawRect(
                                    color = TacticalEmerald.copy(alpha = 0.35f),
                                    topLeft = Offset(tX - 25f, tY - 45f),
                                    size = Size(50f, 10f)
                                )
                            }
                        }

                        // 3. Draw active AI target brackets lock visualizations (Tactical Noise!)
                        if (isEngineActive && lockedTargetName != null) {
                            val lockedTargetObj = targetList.firstOrNull { it.label == lockedTargetName }
                            if (lockedTargetObj != null) {
                                val tX = lockedTargetObj.rx * arenaWidth
                                // Prioritize Head locking offset vs Body
                                val targetFocusY = if (settings.focusPriority == FocusPriority.HEAD) {
                                    lockedTargetObj.ry * arenaHeight - 24f
                                } else {
                                    lockedTargetObj.ry * arenaHeight + 15f
                                }

                                val finalX = tX + (Random.nextFloat() * 2 - 1) * settings.aimOffsetNoise
                                val finalY = targetFocusY + (Random.nextFloat() * 2 - 1) * settings.aimOffsetNoise

                                // Draw locking brackets
                                drawArc(
                                    color = TacticalCrimson,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(finalX - 16f, finalY - 16f),
                                    size = Size(32f, 32f),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                drawLine(
                                    color = TacticalCrimson,
                                    start = Offset(finalX - 26f, finalY),
                                    end = Offset(finalX + 26f, finalY),
                                    strokeWidth = 1.dp.toPx()
                                )
                                drawLine(
                                    color = TacticalCrimson,
                                    start = Offset(finalX, finalY - 26f),
                                    end = Offset(finalX, finalY + 26f),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }

                        // 4. Draw Splash effects
                        if (hitIndicator != null) {
                            val splashPos = hitIndicator.first
                            val pxX = splashPos.x * arenaWidth
                            val pxY = splashPos.y * arenaHeight
                            val isSuccessfulHit = hitIndicator.second

                            drawCircle(
                                color = if (isSuccessfulHit) TacticalEmerald.copy(alpha = 0.6f) else TacticalAmber.copy(alpha = 0.6f),
                                radius = 18f,
                                center = Offset(pxX, pxY),
                                style = Stroke(width = 3f)
                            )
                            drawCircle(
                                color = if (isSuccessfulHit) TacticalEmerald else TacticalAmber,
                                radius = 4f,
                                center = Offset(pxX, pxY)
                            )
                        }
                    }

                    // Low-Res Crop Badge indicators
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Crop: ${settings.lowResCropPreset.resolution}",
                            fontSize = 9.sp,
                            color = TacticalCyan,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "PRACTICE MAP: LOW GRAPHICS PRESET",
                            fontSize = 8.sp,
                            color = Color.White.copy(alpha = 0.7f),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Live Real-Time telemetry stats card
        Surface(
            color = Color(0xFF101622),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFF1E2838))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("ENGINE TELEMETRY", fontSize = 10.sp, color = TacticalCyan, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isEngineActive) "Capturing: ${settings.lowResCropPreset.label}" else "Engine: Inactive standby",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("FPS LIMIT", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                        Text("${if (isEngineActive) measuredFps else 0}/${settings.fpsLimit}", fontSize = 14.sp, color = TacticalEmerald, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("LATENCY", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                        Text(if (isEngineActive) "${measuredDelay}ms" else "0ms", fontSize = 14.sp, color = TacticalCrimson, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

// Tab 1: Detailed Sliding Calibrators & Visual Terminal Emulator
@Composable
fun TuningTerminalConsole(
    settings: StealthSettings,
    logs: List<String>
) {
    val scrollState = rememberScrollState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "STEALTH LOCK TUNING ALIGNMENTS",
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 1.sp
        )

        // Configuration Card
        Surface(
            color = Color(0xFF161F2C),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF283446))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                
                // Confidence Threshold (0.60 to 0.99)
                Text(
                    text = "CONFIDENCE BARRIER: ${String.format("%.2f", settings.confidenceThreshold)}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = TacticalCyan
                )
                Slider(
                    value = settings.confidenceThreshold,
                    onValueChange = {
                        StealthStateController.updateSettings(settings.copy(confidenceThreshold = it))
                    },
                    valueRange = 0.60f..0.99f,
                    colors = SliderDefaults.colors(
                        thumbColor = TacticalCyan,
                        activeTrackColor = TacticalCyan
                    ),
                    modifier = Modifier.testTag("confidence_slider")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Priority Targeting toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Align Lock Target priority", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                StealthStateController.updateSettings(settings.copy(focusPriority = FocusPriority.HEAD))
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (settings.focusPriority == FocusPriority.HEAD) TacticalCrimson else Color(0xFF1E293B)
                            ),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("HEAD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (settings.focusPriority == FocusPriority.HEAD) Color.Black else Color.White)
                        }
                        Button(
                            onClick = {
                                StealthStateController.updateSettings(settings.copy(focusPriority = FocusPriority.BODY))
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (settings.focusPriority == FocusPriority.BODY) TacticalCrimson else Color(0xFF1E293B)
                            ),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("CHEST", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (settings.focusPriority == FocusPriority.BODY) Color.Black else Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Low Res capturing presets
                Text("CROP BOX CAPTURING MODE", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.White.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CropPreset.values().forEach { preset ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (settings.lowResCropPreset == preset) TacticalCyan else Color(0xFF283446),
                                    RoundedCornerShape(4.dp)
                                )
                                .background(if (settings.lowResCropPreset == preset) TacticalCyan.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable {
                                    StealthStateController.updateSettings(settings.copy(lowResCropPreset = preset))
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = preset.name.substringAfter("_"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (settings.lowResCropPreset == preset) TacticalCyan else Color.White
                                )
                                Text(preset.resolution, fontSize = 8.sp, color = Color.White.copy(alpha = 0.5f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Irregular intervals
                Text(
                    text = "IRREGULAR DETECTION INTERVALS: ${settings.irregularTimingMin}-${settings.irregularTimingMax}ms",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = TacticalAmber
                )
                Text(
                    "Randomizes model capture cycle times to bypass fixed loop anti-cheat detection",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.5f)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Human Offset Radius Aim Noise (0 - 15px)
                Text(
                    text = "HUMAN AIM SCATTER OFFSET: ${String.format("%.1f", settings.aimOffsetNoise)} px",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = TacticalCyan
                )
                Text(
                    "Prevents pixel-perfect locking snaps. Adds natural aim center-of-mass perturbations.",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.5f)
                )
                Slider(
                    value = settings.aimOffsetNoise,
                    onValueChange = {
                        StealthStateController.updateSettings(settings.copy(aimOffsetNoise = it))
                    },
                    valueRange = 0f..20f,
                    colors = SliderDefaults.colors(
                        thumbColor = TacticalCyan,
                        activeTrackColor = TacticalCyan
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Shoot Click Delay
                Text(
                    text = "VARIABLE TRIGGER SHOT DELAY: ${settings.variableShootDelayMin}-${settings.variableShootDelayMax}ms",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = TacticalCyan
                )
                Text(
                    "Adds human-like variable physical reaction latency delay before dispatching triggers.",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.5f)
                )
                
                Spacer(modifier = Modifier.height(12.dp))

                // Miss Simulator Rate
                Text(
                    text = "SAFETY OCCASIONAL MISS RATE: ${(settings.missSimulationRate * 100).toInt()}%",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = TacticalAmber
                )
                Text(
                    "Intentionally miss targets periodically to maintain human accuracy distribution metrics.",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.5f)
                )
                Slider(
                    value = settings.missSimulationRate,
                    onValueChange = {
                        StealthStateController.updateSettings(settings.copy(missSimulationRate = it))
                    },
                    valueRange = 0.0f..0.30f,
                    colors = SliderDefaults.colors(
                        thumbColor = TacticalAmber,
                        activeTrackColor = TacticalAmber
                    )
                )
            }
        }

        // Dedicated Simulation Terminal logs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "SECURED TACTICAL TERMINAL LOGS",
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 1.sp
            )

            TextButton(
                onClick = { StealthStateController.clearLogs() },
                modifier = Modifier.height(32.dp)
            ) {
                Text("CLEAR CONSOLE", fontSize = 11.sp, color = TacticalCrimson, fontFamily = FontFamily.Monospace)
            }
        }

        Surface(
            color = Color.Black,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color(0xFF1E2838)),
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
        ) {
            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "[CONSOLE IDLE... ENGAGE ENGINE TO CAPTURE FLOW]",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.3f),
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(logs) { log ->
                        Text(
                            text = log,
                            fontSize = 11.sp,
                            color = when {
                                log.contains("ERR") || log.contains("SYS") -> TacticalAmber
                                log.contains("LOCK") -> TacticalCrimson
                                log.contains("SHOOT") -> TacticalEmerald
                                else -> Color(0xFF81C784)
                            },
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

// Tab 2: Ethical disclaimer and help guide
@Composable
fun HelpGuideToS() {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "ETHICAL PRACTICE AND ANALYSIS PROTOCOLS",
            fontSize = 14.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 0.5.sp
        )

        Surface(
            color = Color(0xFF161F2C),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "HOW THE STEALTH DESIGN AVOIDS DETECTION",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = TacticalCyan
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Standard lock mechanics can be flagged easily by modern local anti-cheats (like Vanguard, Easy AntiCheat, or BattlEye) which screen memory or local directories. Our research panel minimizes footprints:",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Breakdown list
                BreakdownItem(
                    title = "MediaProjection Screen Crop",
                    body = "Instead of reading active local code memory blocks, the model parses purely pixel displays captured inside a very tiny crop box centered around crosshairs, compressing textures to ultra-low 240p/360p. This cuts overhead to zero lag."
                )
                BreakdownItem(
                    title = "Acyclic Jitter Calculations",
                    body = "Cycles are randomized in intervals between 150-400ms. If a sequence is fixed (exactly 100ms or 200ms every time), server-side AI pattern recognizers immediately tag and quarantine the user."
                )
                BreakdownItem(
                    title = "Gaussian Offset Jitter",
                    body = "No human snaps exactly to the absolute dead center pixel of a target head instantly every shot. High scatter aiming adjustments shift local targeting coordinate models slightly to match human error distribution arrays."
                )
                BreakdownItem(
                    title = "Accessibility Gestures vs Root/ADB",
                    body = "No root binary manipulation is triggered. In educational practices, android standard click gestures are injected through normal Accessibility APIs, which simulate normal finger touches completely inside high performance frameworks."
                )
            }
        }

        Surface(
            color = Color(0xFF1A1315),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalCrimson.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Build, null, tint = TacticalCrimson, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "ANTI-CHEAT WARNING WARNINGS",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TacticalCrimson
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Do NOT attempt to run this overlay tool in competitive gaming environments. Modern anti-cheat systems continuously upgrade server-side neural network behavioral analyses. Even with pixel-noise, human offsets, and variable delays, server telemetry systems will compare aim speed metrics over time. High performance practice should be kept local, single-player, or in training gyms.",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
fun BreakdownItem(title: String, body: String) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text("⚡", fontSize = 12.sp, color = TacticalCyan)
            Spacer(modifier = Modifier.width(6.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, fontFamily = FontFamily.Monospace)
        }
        Text(body, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(start = 18.dp), lineHeight = 16.sp)
    }
}

// Extension to safely obtain random values inside range
fun Random.nextRangeInt(min: Int, max: Int): Int {
    if (min >= max) return min
    return nextInt(min, max + 1)
}

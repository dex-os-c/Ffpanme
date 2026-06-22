package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalEmerald
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class StealthOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayContainer: FrameLayout
    private lateinit var composeView: ComposeView

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var params = WindowManager.LayoutParams()
    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var simulationJob: Job? = null

    private var previousX = 0f
    private var previousY = 0f

    // Overlay position memory
    private var currentX = 100
    private var currentY = 300

    // Auto-hide handler to minimize panel automatically after 7s of no interactions
    private val autoHideHandler = Handler(Looper.getMainLooper())
    private var isExpandedState = mutableStateOf(false)

    private val autoMinimizeRunnable = Runnable {
        isExpandedState.value = false
        updateOverlayDimensions()
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        overlayContainer = FrameLayout(this)

        // Setup custom layout parameters
        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = currentX
            y = currentY
        }

        composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@StealthOverlayService)
            setViewTreeViewModelStoreOwner(this@StealthOverlayService)
            setViewTreeSavedStateRegistryOwner(this@StealthOverlayService)
            setContent {
                MyApplicationTheme {
                    StealthOverlayLayout()
                }
            }
        }

        overlayContainer.addView(composeView)
        windowManager.addView(overlayContainer, params)

        startForegroundNotification()
        startTelemetrySimulation()
        StealthStateController.setServiceRunning(true)
        resetAutoHideTimer()
    }

    private fun startForegroundNotification() {
        val channelId = "stealth_notifications"
        val channelName = "Stealth Floating Panel Control"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chan = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_LOW)
            val service = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            service.createNotificationChannel(chan)
        }

        val stopIntent = Intent(this, StealthOverlayService::class.java).apply {
            action = "ACTION_STOP_SERVICE"
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
                .setContentTitle("FF Stealth Panel")
                .setContentText("Tactical Overlay running in high performance mode.")
                .setSmallIcon(android.R.drawable.presence_online)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Kill SW", stopPendingIntent)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("FF Stealth Panel")
                .setContentText("Tactical Overlay Running.")
                .setSmallIcon(android.R.drawable.presence_online)
                .setOngoing(true)
                .build()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1337, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1337, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ACTION_STOP_SERVICE") {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun resetAutoHideTimer() {
        autoHideHandler.removeCallbacks(autoMinimizeRunnable)
        if (isExpandedState.value) {
            autoHideHandler.postDelayed(autoMinimizeRunnable, 7000)
        }
    }

    private fun updateOverlayDimensions() {
        // Adjust layout parameters to avoid blocking other screen elements unnecessarily
        if (isExpandedState.value) {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
        } else {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
        }
        try {
            windowManager.updateViewLayout(overlayContainer, params)
        } catch (e: Exception) {
            // Ignore if layout is detached
        }
    }

    private fun startTelemetrySimulation() {
        simulationJob = serviceScope.launch {
            while (isActive) {
                val isDetecting = StealthStateController.isDetectionActive.value
                val settingsVal = StealthStateController.settings.value

                if (isDetecting) {
                    val delayVal = Random.nextInt(settingsVal.irregularTimingMin, settingsVal.irregularTimingMax + 1)
                    StealthStateController.setSimulatedLatency(delayVal)
                    StealthStateController.setEngineFps(Random.nextInt(settingsVal.fpsLimit - 4, settingsVal.fpsLimit + 1).coerceAtLeast(10))
                    
                    // Periodically add simulated detection logs inside the practice area console as well
                    if (Random.nextFloat() < 0.25f) {
                        val isHeadPriority = settingsVal.focusPriority == FocusPriority.HEAD
                        val partName = if (isHeadPriority) "HEAD" else "CHEST"
                        StealthStateController.addLog("DET: Running low-res crop capture: ${settingsVal.lowResCropPreset.resolution}")
                        
                        if (Random.nextFloat() < 0.70f) {
                            val noiseX = (Random.nextFloat() * 2 - 1) * settingsVal.aimOffsetNoise
                            val noiseY = (Random.nextFloat() * 2 - 1) * settingsVal.aimOffsetNoise
                            StealthStateController.addLog("LOCK: Lock-on frame optimized to $partName | Offset (dx=${String.format("%.1f", noiseX)}, dy=${String.format("%.1f", noiseY)})")
                            
                            val reactionDelay = Random.nextInt(settingsVal.variableShootDelayMin, settingsVal.variableShootDelayMax + 1)
                            delay(reactionDelay.toLong())
                            
                            val isMiss = Random.nextFloat() < settingsVal.missSimulationRate
                            if (isMiss) {
                                StealthStateController.addLog("SHOOT: Applied safety margin miss simulation (Aim slide offset)")
                            } else {
                                StealthStateController.addLog("SHOOT: Dispatched burst fire command. Interval delay: ${reactionDelay}ms")
                            }
                        }
                    }
                } else {
                    StealthStateController.setSimulatedLatency(0)
                    StealthStateController.setEngineFps(0)
                }
                delay(1200)
            }
        }
    }

    @Composable
    fun StealthOverlayLayout() {
        val isServiceActive by StealthStateController.isServiceRunning.collectAsState()
        val isDetectionActive by StealthStateController.isDetectionActive.collectAsState()
        val settings by StealthStateController.settings.collectAsState()
        val fps by StealthStateController.engineFps.collectAsState()
        val latency by StealthStateController.simulatedLatency.collectAsState()
        var expanded by isExpandedState

        // Standard infinite glowing scale animation for bubble
        val infiniteTransition = rememberInfiniteTransition(label = "glow")
        val breathScale by infiniteTransition.animateFloat(
            initialValue = 0.95f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )

        val bubbleBorderColor = when {
            isDetectionActive -> TacticalCrimson
            isServiceActive -> TacticalCyan
            else -> TacticalAmber
        }

        val pulseAlpha by infiniteTransition.animateFloat(
            initialValue = 0.3f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(4.dp)
        ) {
            // Drag-and-drop overlay point
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .scale(if (isDetectionActive) breathScale else 1f)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                resetAutoHideTimer()
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                currentX += dragAmount.x.toInt()
                                currentY += dragAmount.y.toInt()
                                params.x = currentX
                                params.y = currentY
                                try {
                                    windowManager.updateViewLayout(overlayContainer, params)
                                } catch (e: Exception) {
                                    // Ignore
                                }
                            }
                        )
                    }
                    .clickable {
                        resetAutoHideTimer()
                        expanded = !expanded
                        updateOverlayDimensions()
                    }
                    .background(Color(0xE00A0F1D), CircleShape)
                    .border(2.dp, bubbleBorderColor.copy(alpha = if (isDetectionActive) pulseAlpha else 0.8f), CircleShape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isDetectionActive) {
                    // Lock crosshair drawing
                    Box(modifier = Modifier.size(10.dp).background(TacticalCrimson, CircleShape))
                    Box(modifier = Modifier.width(22.dp).height(1.dp).background(TacticalCrimson.copy(alpha = 0.8f)))
                    Box(modifier = Modifier.width(1.dp).height(22.dp).background(TacticalCrimson.copy(alpha = 0.8f)))
                } else {
                    // Normal tactical crosshair indicator
                    Box(modifier = Modifier.size(8.dp).background(TacticalCyan, CircleShape))
                    Box(modifier = Modifier.width(16.dp).height(1.dp).background(TacticalCyan.copy(alpha = 0.7f)))
                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(TacticalCyan.copy(alpha = 0.7f)))
                }
            }

            AnimatedVisibility(visible = expanded) {
                Spacer(modifier = Modifier.width(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xF2121B2D)),
                    border = BorderStroke(1.dp, Color(0xFF283446)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .width(180.dp)
                        .clickable { resetAutoHideTimer() }
                ) {
                    Column(
                        modifier = Modifier
                            .padding(10.dp)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = "STEALTH ENGINE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalCyan,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 2.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isDetectionActive) "ACTIVE" else "STANDBY",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDetectionActive) TacticalCrimson else TacticalEmerald,
                                fontFamily = FontFamily.Monospace
                            )
                            // Simulated LED indicator
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        if (isDetectionActive) TacticalCrimson else TacticalEmerald,
                                        CircleShape
                                    )
                            )
                        }

                        Divider(color = Color(0xFF24303F), thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))

                        Text("Priority: ${settings.focusPriority.name}", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                        Text("FPS: ${if (isDetectionActive) fps else 0}/${settings.fpsLimit}", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                        Text("Lag: ${if (isDetectionActive) "$latency ms" else "N/A"}", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Button(
                                onClick = {
                                    resetAutoHideTimer()
                                    StealthStateController.setDetectionActive(!isDetectionActive)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.weight(1f).height(32.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDetectionActive) TacticalAmber else TacticalCyan,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (isDetectionActive) "PAUSE" else "START",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(6.dp))

                            IconButton(
                                onClick = {
                                    stopSelf()
                                },
                                modifier = Modifier.size(32.dp).background(Color(0xFF1F2936), RoundedCornerShape(6.dp)),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Disable Service",
                                    tint = TacticalCrimson,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        simulationJob?.cancel()
        autoHideHandler.removeCallbacks(autoMinimizeRunnable)
        try {
            windowManager.removeView(overlayContainer)
        } catch (e: Exception) {
            // Ignore
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        StealthStateController.setServiceRunning(false)
        StealthStateController.addLog("SYS: Floating service terminated safely")
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}

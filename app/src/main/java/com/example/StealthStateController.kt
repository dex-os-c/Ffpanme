package com.example

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StealthStateController {

    private val _settings = MutableStateFlow(StealthSettings())
    val settings: StateFlow<StealthSettings> = _settings.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isDetectionActive = MutableStateFlow(false)
    val isDetectionActive: StateFlow<Boolean> = _isDetectionActive.asStateFlow()

    private val _targetLocked = MutableStateFlow<String?>(null)
    val targetLocked: StateFlow<String?> = _targetLocked.asStateFlow()

    private val _simulatedLatency = MutableStateFlow(0)
    val simulatedLatency: StateFlow<Int> = _simulatedLatency.asStateFlow()

    private val _engineFps = MutableStateFlow(0)
    val engineFps: StateFlow<Int> = _engineFps.asStateFlow()

    private val _logsList = MutableStateFlow<List<String>>(emptyList())
    val logsList: StateFlow<List<String>> = _logsList.asStateFlow()

    private val _currentAimOffset = MutableStateFlow(Pair(0f, 0f))
    val currentAimOffset: StateFlow<Pair<Float, Float>> = _currentAimOffset.asStateFlow()

    private val dateFormat = SimpleDateFormat("HH:mm:ss.ms", Locale.US)

    fun updateSettings(newSettings: StealthSettings) {
        _settings.value = newSettings
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
        if (!running) {
            _isDetectionActive.value = false
            _targetLocked.value = null
            addLog("SYS: Kill-switch engaged or service disabled")
        } else {
            addLog("SYS: Stealth floating controller active")
        }
    }

    fun setDetectionActive(active: Boolean) {
        _isDetectionActive.value = active
        if (!active) {
            _targetLocked.value = null
        }
        addLog(if (active) "SYS: Detection engine engaged" else "SYS: Detection engine paused")
    }

    fun setTargetLocked(target: String?, offset: Pair<Float, Float> = Pair(0f, 0f)) {
        _targetLocked.value = target
        _currentAimOffset.value = offset
    }

    fun setSimulatedLatency(latency: Int) {
        _simulatedLatency.value = latency
    }

    fun setEngineFps(fps: Int) {
        _engineFps.value = fps
    }

    fun addLog(message: String) {
        val timeStamp = dateFormat.format(Date())
        val loggedMsg = "[$timeStamp] $message"
        val currentList = _logsList.value.toMutableList()
        currentList.add(0, loggedMsg)
        if (currentList.size > 20) {
            currentList.removeAt(currentList.size - 1)
        }
        _logsList.value = currentList
    }

    fun clearLogs() {
        _logsList.value = emptyList()
    }
}

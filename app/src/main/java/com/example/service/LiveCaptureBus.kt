package com.example.service

import com.example.model.LiveCaptureEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

object LiveCaptureBus {
    private val _events = MutableSharedFlow<LiveCaptureEvent>(
        replay = 25,
        extraBufferCapacity = 64
    )
    val events: SharedFlow<LiveCaptureEvent> = _events.asSharedFlow()

    private val _listenerConnected = MutableStateFlow(false)
    val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

    private val _lastHeartbeatTime = MutableStateFlow<Long?>(null)
    val lastHeartbeatTime: StateFlow<Long?> = _lastHeartbeatTime.asStateFlow()

    fun emitEvent(event: LiveCaptureEvent) {
        _events.tryEmit(event)
        _lastHeartbeatTime.value = System.currentTimeMillis()
    }

    fun setListenerConnected(connected: Boolean) {
        _listenerConnected.value = connected
        if (connected) {
            _lastHeartbeatTime.value = System.currentTimeMillis()
        }
    }
}

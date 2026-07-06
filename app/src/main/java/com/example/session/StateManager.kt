package com.example.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class StateManager {
    private val _currentState = MutableStateFlow(SessionState.DISCONNECTED)
    val currentState: StateFlow<SessionState> = _currentState.asStateFlow()

    fun transitionTo(newState: SessionState) {
        if (_currentState.value != newState) {
            _currentState.value = newState
        }
    }

    val isConnected: Boolean
        get() = _currentState.value != SessionState.DISCONNECTED && _currentState.value != SessionState.CONNECTING

    val isListening: Boolean
        get() = _currentState.value == SessionState.LISTENING

    val isSpeaking: Boolean
        get() = _currentState.value == SessionState.SPEAKING
}

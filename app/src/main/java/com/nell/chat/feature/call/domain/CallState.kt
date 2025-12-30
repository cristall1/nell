package com.nell.chat.feature.call.domain

/**
 * Represents the current state of a call.
 */
sealed class CallState {
    data object Idle : CallState()
    data object Connecting : CallState()
    data object Ringing : CallState()
    data object Connected : CallState()
    data object Ended : CallState()
    data object Declined : CallState()
    data class Error(val message: String) : CallState()
}

package com.nell.chat.feature.call.domain.model

data class Call(
    val callId: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val type: CallType = CallType.VIDEO,
    val status: CallStatus = CallStatus.RINGING,
    val offer: SessionDescription? = null,
    val answer: SessionDescription? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class SessionDescription(
    val type: String = "",
    val sdp: String = ""
)

data class IceCandidate(
    val candidate: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0
)

enum class CallType {
    AUDIO, VIDEO
}

enum class CallStatus {
    RINGING,   // Call initiated, waiting for answer
    ACTIVE,    // Call connected
    ENDED,     // Call ended normally
    DECLINED,  // Call was declined
    MISSED     // Call was not answered
}

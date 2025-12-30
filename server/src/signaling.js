/**
 * WebRTC Signaling Module for Video/Audio Calls
 * 
 * Handles real-time SDP and ICE candidate exchange for WebRTC connections.
 * Designed for ultra-low latency communication.
 * 
 * [DEBUG_SIGNAL] tags added for debugging signaling issues.
 */

// Active calls storage
const activeCalls = new Map(); // callId -> CallData

// User -> Socket mapping for call signaling
const callUsers = new Map(); // userId -> socketId

// Debug helper
function debugLog(tag, message, data = null) {
    const timestamp = new Date().toISOString();
    if (data) {
        console.log(`[DEBUG_SIGNAL] [${timestamp}] [${tag}] ${message}`, JSON.stringify(data, null, 2));
    } else {
        console.log(`[DEBUG_SIGNAL] [${timestamp}] [${tag}] ${message}`);
    }
}

function debugError(tag, message, data = null) {
    const timestamp = new Date().toISOString();
    if (data) {
        console.error(`[DEBUG_SIGNAL] [${timestamp}] [${tag}] ❌ ERROR: ${message}`, JSON.stringify(data, null, 2));
    } else {
        console.error(`[DEBUG_SIGNAL] [${timestamp}] [${tag}] ❌ ERROR: ${message}`);
    }
}

/**
 * Initialize signaling handlers for the Socket.IO server
 * @param {Server} io - Socket.IO server instance
 */
function initSignaling(io) {
    console.log('📞 Initializing WebRTC Signaling...');
    debugLog('INIT', 'WebRTC Signaling module starting...');

    io.on('connection', (socket) => {
        const userId = socket.userId;

        debugLog('CONNECT', `New socket connection`, {
            socketId: socket.id,
            userId: userId || 'NO_USER_ID',
            handshakeAuth: socket.handshake?.auth,
            transport: socket.conn?.transport?.name
        });

        // ===========================================
        // AUTO-REGISTER USER FOR CALLS ON CONNECT
        // ===========================================
        if (userId) {
            callUsers.set(userId, socket.id);
            debugLog('REGISTER', `User auto-registered for calls`, {
                userId,
                socketId: socket.id,
                totalRegisteredUsers: callUsers.size
            });
            console.log(`📞 User auto-registered for calls: ${userId}`);
        } else {
            debugError('CONNECT', 'Socket connected WITHOUT userId - authentication may have failed', {
                socketId: socket.id
            });
        }

        // Also support manual registration
        socket.on('user:register', (data) => {
            debugLog('REGISTER_MANUAL', 'Manual registration received', data);

            const uid = data?.userId || userId;
            if (uid) {
                callUsers.set(uid, socket.id);
                debugLog('REGISTER_MANUAL', `User manually registered`, {
                    userId: uid,
                    socketId: socket.id,
                    totalRegisteredUsers: callUsers.size
                });
                console.log(`📞 User registered for calls: ${uid}`);

                // Emit online status
                socket.broadcast.emit('user:online', { userId: uid, online: true });
            } else {
                debugError('REGISTER_MANUAL', 'Registration failed - no userId provided');
            }
        });

        // ===========================================
        // CALL CREATION (CALLER INITIATES)
        // ===========================================
        socket.on('call:created', (data) => {
            debugLog('CALL_CREATED', 'RAW RECEIVED call:created', data);
            try {
                const { callId, callerId, calleeId, type, offer, createdAt } = data;

                debugLog('CALL_CREATED', `Processing: ${callerId} -> ${calleeId}`, {
                    callId,
                    callerId,
                    calleeId,
                    type,
                    hasOffer: !!offer,
                    offerSdpLength: offer?.sdp?.length || 0
                });

                console.log(`📞 New call: ${callerId} -> ${calleeId} (${type})`);

                // Store the call
                activeCalls.set(callId, {
                    callId,
                    callerId,
                    calleeId,
                    type,
                    status: 'RINGING',
                    offer,
                    answer: null,
                    createdAt: createdAt || Date.now(),
                    callerCandidates: [],
                    calleeCandidates: []
                });

                debugLog('CALL_CREATED', `Call stored in activeCalls`, {
                    callId,
                    totalActiveCalls: activeCalls.size
                });

                // Get callee's socket
                const calleeSocketId = callUsers.get(calleeId);

                // DEBUG: List all registered users
                debugLog('CALL_CREATED', 'Looking up callee socket', {
                    calleeId,
                    calleeSocketId: calleeSocketId || 'NOT_FOUND',
                    allRegisteredUsers: Array.from(callUsers.keys()),
                    totalRegisteredUsers: callUsers.size
                });

                if (calleeSocketId) {
                    debugLog('CALL_CREATED', `Sending call:incoming to callee socket`, {
                        calleeId,
                        calleeSocketId
                    });

                    // Send incoming call to callee
                    io.to(calleeSocketId).emit('call:incoming', {
                        callId,
                        callerId,
                        calleeId,
                        type,
                        offer,
                        createdAt
                    });

                    debugLog('CALL_CREATED', `✅ call:incoming SENT to ${calleeId}`);
                    console.log(`📞 Incoming call notification sent to ${calleeId}`);
                } else {
                    debugError('CALL_CREATED', `Target user ${calleeId} NOT FOUND in registered users`, {
                        calleeId,
                        allRegisteredUsers: Array.from(callUsers.keys())
                    });
                    console.log(`📞 Callee ${calleeId} is offline`);

                    // Notify caller that callee is unavailable
                    socket.emit('call:update', {
                        callId,
                        status: 'MISSED'
                    });

                    // Send error to caller
                    socket.emit('error', {
                        type: 'user_offline',
                        message: `User ${calleeId} is offline or not connected`
                    });
                }
            } catch (error) {
                debugError('CALL_CREATED', 'Exception in call:created handler', {
                    error: error.message,
                    stack: error.stack
                });
                console.error('Error creating call:', error);
                socket.emit('error', { message: 'Failed to create call' });
            }
        });

        // ===========================================
        // CALL ANSWER (CALLEE ACCEPTS)
        // ===========================================
        socket.on('call:answer', (data) => {
            debugLog('CALL_ANSWER', 'RAW RECEIVED call:answer', data);

            try {
                const { callId, answer } = data;

                debugLog('CALL_ANSWER', `Processing answer for call ${callId}`, {
                    callId,
                    hasAnswer: !!answer,
                    answerSdpLength: answer?.sdp?.length || 0
                });

                const call = activeCalls.get(callId);
                if (!call) {
                    debugError('CALL_ANSWER', `Call ${callId} NOT FOUND in activeCalls`, {
                        callId,
                        allActiveCalls: Array.from(activeCalls.keys())
                    });
                    console.log(`📞 Call ${callId} not found`);
                    return;
                }

                // Update call with answer
                call.answer = answer;
                call.status = 'ACTIVE';
                activeCalls.set(callId, call);

                debugLog('CALL_ANSWER', `Call ${callId} marked as ACTIVE`);
                console.log(`📞 Call ${callId} answered`);

                // Send answer to caller
                const callerSocketId = callUsers.get(call.callerId);

                debugLog('CALL_ANSWER', 'Looking up caller socket', {
                    callerId: call.callerId,
                    callerSocketId: callerSocketId || 'NOT_FOUND'
                });

                if (callerSocketId) {
                    debugLog('CALL_ANSWER', `Sending call:answer to caller`, {
                        callerId: call.callerId,
                        callerSocketId
                    });

                    io.to(callerSocketId).emit('call:answer', {
                        callId,
                        answer
                    });

                    // Also send status update
                    io.to(callerSocketId).emit('call:update', {
                        callId,
                        status: 'ACTIVE'
                    });

                    debugLog('CALL_ANSWER', `✅ Answer SENT to caller ${call.callerId}`);
                } else {
                    debugError('CALL_ANSWER', `Caller ${call.callerId} socket NOT FOUND`);
                }
            } catch (error) {
                debugError('CALL_ANSWER', 'Exception in call:answer handler', {
                    error: error.message
                });
                console.error('Error answering call:', error);
            }
        });

        // ===========================================
        // CALL STATUS UPDATE
        // ===========================================
        socket.on('call:update', (data) => {
            try {
                const { callId, status } = data;

                const call = activeCalls.get(callId);
                if (!call) return;

                call.status = status;
                activeCalls.set(callId, call);

                // Notify both parties
                const callerSocketId = callUsers.get(call.callerId);
                const calleeSocketId = callUsers.get(call.calleeId);

                const updateData = { callId, status };

                if (callerSocketId) {
                    io.to(callerSocketId).emit('call:update', updateData);
                }
                if (calleeSocketId) {
                    io.to(calleeSocketId).emit('call:update', updateData);
                }

                console.log(`📞 Call ${callId} status: ${status}`);
            } catch (error) {
                console.error('Error updating call:', error);
            }
        });

        // ===========================================
        // ICE CANDIDATE EXCHANGE (TRICKLE ICE)
        // ===========================================
        socket.on('ice:candidate', (data) => {
            try {
                const { callId, candidate, isCaller } = data;

                // Log first candidate per call in detail
                const call = activeCalls.get(callId);
                if (!call) {
                    debugError('ICE_CANDIDATE', `Call ${callId} NOT FOUND for ICE candidate`, {
                        callId,
                        allActiveCalls: Array.from(activeCalls.keys())
                    });
                    console.log(`📞 Call ${callId} not found for ICE candidate`);
                    return;
                }

                // Store candidate
                if (isCaller) {
                    call.callerCandidates.push(candidate);
                } else {
                    call.calleeCandidates.push(candidate);
                }

                const totalCandidates = call.callerCandidates.length + call.calleeCandidates.length;

                // Log first 3 candidates in detail
                if (totalCandidates <= 3) {
                    debugLog('ICE_CANDIDATE', `ICE candidate #${totalCandidates}`, {
                        callId,
                        isCaller,
                        candidateSdpMid: candidate?.sdpMid,
                        candidateType: candidate?.candidate?.includes('typ host') ? 'host' :
                            candidate?.candidate?.includes('typ srflx') ? 'srflx' :
                                candidate?.candidate?.includes('typ relay') ? 'relay' : 'unknown'
                    });
                }

                // Forward to other party (immediately for low latency)
                let targetSocketId;
                let targetUserId;
                if (isCaller) {
                    // Caller sent candidate, forward to callee
                    targetUserId = call.calleeId;
                    targetSocketId = callUsers.get(call.calleeId);
                } else {
                    // Callee sent candidate, forward to caller
                    targetUserId = call.callerId;
                    targetSocketId = callUsers.get(call.callerId);
                }

                if (targetSocketId) {
                    io.to(targetSocketId).emit('ice:candidate', {
                        callId,
                        candidate,
                        isCaller
                    });

                    // Log forwarding for first 3
                    if (totalCandidates <= 3) {
                        debugLog('ICE_CANDIDATE', `✅ ICE candidate forwarded to ${targetUserId}`);
                    }
                } else {
                    debugError('ICE_CANDIDATE', `Target ${targetUserId} socket NOT FOUND for ICE forwarding`);
                }

                // Log every 10 candidates to reduce noise
                if (totalCandidates % 10 === 1) {
                    debugLog('ICE_CANDIDATE', `ICE candidates summary for ${callId}`, {
                        total: totalCandidates,
                        fromCaller: call.callerCandidates.length,
                        fromCallee: call.calleeCandidates.length
                    });
                    console.log(`📞 ICE candidates for ${callId}: ${totalCandidates}`);
                }
            } catch (error) {
                debugError('ICE_CANDIDATE', 'Exception in ice:candidate handler', {
                    error: error.message
                });
                console.error('Error handling ICE candidate:', error);
            }
        });

        // ===========================================
        // CALL END
        // ===========================================
        socket.on('call:end', (data) => {
            try {
                const { callId } = data;

                const call = activeCalls.get(callId);
                if (!call) return;

                console.log(`📞 Call ${callId} ended`);

                // Notify both parties
                const callerSocketId = callUsers.get(call.callerId);
                const calleeSocketId = callUsers.get(call.calleeId);

                const endData = { callId };

                if (callerSocketId) {
                    io.to(callerSocketId).emit('call:end', endData);
                }
                if (calleeSocketId) {
                    io.to(calleeSocketId).emit('call:end', endData);
                }

                // Clean up
                activeCalls.delete(callId);
            } catch (error) {
                console.error('Error ending call:', error);
            }
        });

        // ===========================================
        // CALL DECLINE
        // ===========================================
        socket.on('call:decline', (data) => {
            try {
                const { callId } = data;

                const call = activeCalls.get(callId);
                if (!call) return;

                console.log(`📞 Call ${callId} declined`);

                // Notify caller
                const callerSocketId = callUsers.get(call.callerId);
                if (callerSocketId) {
                    io.to(callerSocketId).emit('call:decline', { callId });
                }

                // Clean up
                activeCalls.delete(callId);
            } catch (error) {
                console.error('Error declining call:', error);
            }
        });

        // ===========================================
        // DISCONNECT HANDLER
        // ===========================================
        socket.on('disconnect', () => {
            // Remove user from call users map
            if (userId) {
                callUsers.delete(userId);
                console.log(`📞 User ${userId} disconnected from calls`);

                // End any active calls for this user
                for (const [callId, call] of activeCalls.entries()) {
                    if (call.callerId === userId || call.calleeId === userId) {
                        // Notify other party
                        const otherUserId = call.callerId === userId ? call.calleeId : call.callerId;
                        const otherSocketId = callUsers.get(otherUserId);

                        if (otherSocketId) {
                            io.to(otherSocketId).emit('call:end', { callId });
                        }

                        activeCalls.delete(callId);
                        console.log(`📞 Call ${callId} ended due to disconnect`);
                    }
                }

                // Broadcast offline status
                socket.broadcast.emit('user:online', { userId, online: false });
            }
        });
    });

    console.log('📞 WebRTC Signaling initialized successfully');
}

/**
 * Get active calls count
 */
function getActiveCallsCount() {
    return activeCalls.size;
}

/**
 * Get connected call users count
 */
function getConnectedUsersCount() {
    return callUsers.size;
}

module.exports = {
    initSignaling,
    getActiveCallsCount,
    getConnectedUsersCount
};

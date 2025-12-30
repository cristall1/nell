require('dotenv').config();
const express = require('express');
const http = require('http');
const cors = require('cors');
const { Server } = require('socket.io');
const path = require('path');

const authRoutes = require('./routes/auth');
const userRoutes = require('./routes/users');
const chatRoutes = require('./routes/chats');
const appRoutes = require('./routes/app');
const { authenticateSocket } = require('./middleware/auth');
const { initSignaling, getActiveCallsCount, getConnectedUsersCount } = require('./signaling');
const db = require('./db');
const { ensureLoginKeysTable } = require('./loginKeys');
const { startTelegramBot } = require('./bot/telegramBot');

const app = express();
const server = http.createServer(app);

// Socket.IO with optimized settings for low latency video/audio calls
const io = new Server(server, {
    cors: {
        origin: '*',
        methods: ['GET', 'POST']
    },
    // Websocket-only to reduce latency and handshake issues
    transports: ['websocket'],
    pingTimeout: 30000,
    pingInterval: 5000,
    upgradeTimeout: 10000,
    allowUpgrades: false,
    perMessageDeflate: {
        threshold: 1024
    }
});

// Middleware
app.use(cors());
app.use(express.json());
app.use('/uploads', express.static(path.join(__dirname, '../uploads')));

// Routes
app.use('/api/auth', authRoutes);
app.use('/api/users', userRoutes);
app.use('/api/chats', chatRoutes);
app.use('/api/app', appRoutes);

// Health check with call stats
app.get('/health', (req, res) => {
    res.json({
        status: 'ok',
        time: new Date().toISOString(),
        signaling: {
            activeCalls: getActiveCallsCount(),
            connectedUsers: getConnectedUsersCount()
        }
    });
});

// Socket.io for real-time messaging
const connectedUsers = new Map(); // userId -> socketId

io.use(authenticateSocket);

io.on('connection', (socket) => {
    const userId = socket.userId;
    console.log(`User connected: ${userId}`);

    connectedUsers.set(userId, socket.id);

    // Update user online status
    db.query('UPDATE users SET is_online = true WHERE id = $1', [userId]);

    // Join user's chat rooms
    socket.on('join_chat', (chatId) => {
        socket.join(`chat:${chatId}`);
        console.log(`User ${userId} joined chat ${chatId}`);
    });

    // Handle new message
    socket.on('send_message', async (data) => {
        const { chatId, text, mediaUrl, mediaType } = data;

        try {
            // Save message to database
            const result = await db.query(
                `INSERT INTO messages (chat_id, sender_id, text, media_url, media_type, status)
                 VALUES ($1, $2, $3, $4, $5, 'sent')
                 RETURNING *`,
                [chatId, userId, text, mediaUrl || null, mediaType || 'text']
            );

            const message = result.rows[0];

            // Broadcast to chat room
            io.to(`chat:${chatId}`).emit('new_message', {
                id: message.id,
                chatId: message.chat_id,
                senderId: message.sender_id,
                text: message.text,
                mediaUrl: message.media_url,
                mediaType: message.media_type,
                status: message.status,
                createdAt: message.created_at
            });

            // Update message status to delivered for other participants
            const participants = await db.query(
                'SELECT user_id FROM chat_participants WHERE chat_id = $1 AND user_id != $2',
                [chatId, userId]
            );

            for (const p of participants.rows) {
                if (connectedUsers.has(p.user_id)) {
                    await db.query(
                        'UPDATE messages SET status = $1 WHERE id = $2',
                        ['delivered', message.id]
                    );
                }
            }
        } catch (err) {
            console.error('Error sending message:', err);
            socket.emit('error', { message: 'Failed to send message' });
        }
    });

    // Handle typing indicator
    socket.on('typing', (chatId) => {
        socket.to(`chat:${chatId}`).emit('user_typing', { chatId, userId });
    });

    // Handle message read
    socket.on('message_read', async (data) => {
        const { messageId, chatId } = data;

        await db.query(
            'UPDATE messages SET status = $1 WHERE id = $2',
            ['read', messageId]
        );

        io.to(`chat:${chatId}`).emit('message_status', { messageId, status: 'read' });
    });

    socket.on('disconnect', async () => {
        console.log(`User disconnected: ${userId}`);
        connectedUsers.delete(userId);

        await db.query(
            'UPDATE users SET is_online = false, last_seen = NOW() WHERE id = $1',
            [userId]
        );
    });
});

// Make io accessible to routes
app.set('io', io);
app.set('connectedUsers', connectedUsers);

// Initialize WebRTC signaling for video/audio calls
initSignaling(io);

// Ensure login_keys table exists and start Telegram bot (if token provided)
ensureLoginKeysTable()
    .then(() => startTelegramBot())
    .catch((err) => console.error('Failed to init login keys or bot', err));

const PORT = process.env.PORT || 3000;
const HOST = process.env.HOST || '0.0.0.0';

server.listen(PORT, HOST, () => {
    console.log(`🚀 NellChat Server running on http://${HOST}:${PORT}`);
    console.log(`📞 WebRTC Signaling ready for video/audio calls`);
});


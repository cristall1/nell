const express = require('express');
const multer = require('multer');
const path = require('path');
const { v4: uuidv4 } = require('uuid');
const db = require('../db');
const { authenticateToken } = require('../middleware/auth');

const router = express.Router();

// File upload for messages
const storage = multer.diskStorage({
    destination: (req, file, cb) => {
        cb(null, path.join(__dirname, '../../uploads'));
    },
    filename: (req, file, cb) => {
        const ext = path.extname(file.originalname);
        cb(null, `${uuidv4()}${ext}`);
    }
});

const upload = multer({
    storage,
    limits: { fileSize: 10 * 1024 * 1024 }
});

// Get all chats for current user
router.get('/', authenticateToken, async (req, res) => {
    try {
        const result = await db.query(
            `SELECT c.id, c.created_at,
                    (SELECT json_build_object(
                        'id', u.id,
                        'username', u.username,
                        'displayName', u.display_name,
                        'avatarUrl', u.avatar_url,
                        'isOnline', u.is_online,
                        'lastSeen', u.last_seen
                    ) FROM users u 
                     JOIN chat_participants cp2 ON cp2.user_id = u.id 
                     WHERE cp2.chat_id = c.id AND cp2.user_id != $1 
                     LIMIT 1) as other_user,
                    (SELECT json_build_object(
                        'id', m.id,
                        'text', m.text,
                        'mediaType', m.media_type,
                        'senderId', m.sender_id,
                        'createdAt', m.created_at
                    ) FROM messages m 
                     WHERE m.chat_id = c.id 
                     ORDER BY m.created_at DESC 
                     LIMIT 1) as last_message,
                    (SELECT COUNT(*) FROM messages m 
                     WHERE m.chat_id = c.id 
                     AND m.sender_id != $1 
                     AND m.status != 'read') as unread_count
             FROM chats c
             JOIN chat_participants cp ON cp.chat_id = c.id
             WHERE cp.user_id = $1
             ORDER BY (SELECT MAX(created_at) FROM messages WHERE chat_id = c.id) DESC NULLS LAST`,
            [req.user.userId]
        );

        res.json(result.rows.map(chat => ({
            id: chat.id,
            createdAt: chat.created_at,
            otherUser: chat.other_user,
            lastMessage: chat.last_message,
            unreadCount: parseInt(chat.unread_count) || 0
        })));
    } catch (err) {
        console.error('Get chats error:', err);
        res.status(500).json({ error: 'Server error' });
    }
});

// Create or get existing chat with user
router.post('/', authenticateToken, async (req, res) => {
    try {
        const { userId } = req.body;
        const currentUserId = req.user.userId;

        if (!userId) {
            return res.status(400).json({ error: 'userId required' });
        }

        if (userId === currentUserId) {
            return res.status(400).json({ error: 'Cannot create chat with yourself' });
        }

        // Check if chat already exists
        const existingChat = await db.query(
            `SELECT c.id FROM chats c
             JOIN chat_participants cp1 ON cp1.chat_id = c.id AND cp1.user_id = $1
             JOIN chat_participants cp2 ON cp2.chat_id = c.id AND cp2.user_id = $2`,
            [currentUserId, userId]
        );

        if (existingChat.rows.length > 0) {
            return res.json({ id: existingChat.rows[0].id, isNew: false });
        }

        // Create new chat
        const chatResult = await db.query(
            'INSERT INTO chats DEFAULT VALUES RETURNING id'
        );
        const chatId = chatResult.rows[0].id;

        // Add participants
        await db.query(
            'INSERT INTO chat_participants (chat_id, user_id) VALUES ($1, $2), ($1, $3)',
            [chatId, currentUserId, userId]
        );

        res.status(201).json({ id: chatId, isNew: true });
    } catch (err) {
        console.error('Create chat error:', err);
        res.status(500).json({ error: 'Server error' });
    }
});

// Get chat by ID
router.get('/:id', authenticateToken, async (req, res) => {
    try {
        const { id } = req.params;

        // Verify user is participant
        const participant = await db.query(
            'SELECT 1 FROM chat_participants WHERE chat_id = $1 AND user_id = $2',
            [id, req.user.userId]
        );

        if (participant.rows.length === 0) {
            return res.status(403).json({ error: 'Not a participant' });
        }

        const result = await db.query(
            `SELECT c.id, c.created_at,
                    (SELECT json_build_object(
                        'id', u.id,
                        'username', u.username,
                        'displayName', u.display_name,
                        'avatarUrl', u.avatar_url,
                        'isOnline', u.is_online
                    ) FROM users u 
                     JOIN chat_participants cp2 ON cp2.user_id = u.id 
                     WHERE cp2.chat_id = c.id AND cp2.user_id != $2 
                     LIMIT 1) as other_user
             FROM chats c WHERE c.id = $1`,
            [id, req.user.userId]
        );

        if (result.rows.length === 0) {
            return res.status(404).json({ error: 'Chat not found' });
        }

        res.json(result.rows[0]);
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

// Get messages for chat
router.get('/:id/messages', authenticateToken, async (req, res) => {
    try {
        const { id } = req.params;
        const { limit = 50, before } = req.query;

        // Verify user is participant
        const participant = await db.query(
            'SELECT 1 FROM chat_participants WHERE chat_id = $1 AND user_id = $2',
            [id, req.user.userId]
        );

        if (participant.rows.length === 0) {
            return res.status(403).json({ error: 'Not a participant' });
        }

        let query = `
            SELECT m.id, m.chat_id, m.sender_id, m.text, m.media_url, m.media_type, m.status, m.created_at,
                   (m.sender_id = $2) as is_own
            FROM messages m
            WHERE m.chat_id = $1
        `;
        const params = [id, req.user.userId];

        if (before) {
            query += ` AND m.created_at < $3`;
            params.push(before);
        }

        query += ` ORDER BY m.created_at DESC LIMIT $${params.length + 1}`;
        params.push(parseInt(limit));

        const result = await db.query(query, params);

        // Mark messages as read
        await db.query(
            `UPDATE messages SET status = 'read' 
             WHERE chat_id = $1 AND sender_id != $2 AND status != 'read'`,
            [id, req.user.userId]
        );

        res.json(result.rows.reverse().map(m => ({
            id: m.id,
            chatId: m.chat_id,
            senderId: m.sender_id,
            text: m.text,
            mediaUrl: m.media_url,
            mediaType: m.media_type,
            status: m.status,
            createdAt: m.created_at,
            isOwn: m.is_own
        })));
    } catch (err) {
        console.error('Get messages error:', err);
        res.status(500).json({ error: 'Server error' });
    }
});

// Send message
router.post('/:id/messages', authenticateToken, async (req, res) => {
    try {
        const { id } = req.params;
        const { text, mediaUrl, mediaType } = req.body;

        // Verify user is participant
        const participant = await db.query(
            'SELECT 1 FROM chat_participants WHERE chat_id = $1 AND user_id = $2',
            [id, req.user.userId]
        );

        if (participant.rows.length === 0) {
            return res.status(403).json({ error: 'Not a participant' });
        }

        const result = await db.query(
            `INSERT INTO messages (chat_id, sender_id, text, media_url, media_type, status)
             VALUES ($1, $2, $3, $4, $5, 'sent')
             RETURNING *`,
            [id, req.user.userId, text, mediaUrl || null, mediaType || 'text']
        );

        const message = result.rows[0];

        // Emit via Socket.io
        const io = req.app.get('io');
        io.to(`chat:${id}`).emit('new_message', {
            id: message.id,
            chatId: message.chat_id,
            senderId: message.sender_id,
            text: message.text,
            mediaUrl: message.media_url,
            mediaType: message.media_type,
            status: message.status,
            createdAt: message.created_at,
            isOwn: true
        });

        res.status(201).json({
            id: message.id,
            chatId: message.chat_id,
            senderId: message.sender_id,
            text: message.text,
            mediaUrl: message.media_url,
            mediaType: message.media_type,
            status: message.status,
            createdAt: message.created_at
        });
    } catch (err) {
        console.error('Send message error:', err);
        res.status(500).json({ error: 'Server error' });
    }
});

// Upload media
router.post('/:id/upload', authenticateToken, upload.single('file'), async (req, res) => {
    try {
        if (!req.file) {
            return res.status(400).json({ error: 'No file uploaded' });
        }

        const mediaUrl = `/uploads/${req.file.filename}`;
        let mediaType = 'file';

        if (req.file.mimetype.startsWith('image/')) {
            mediaType = 'image';
        } else if (req.file.mimetype.startsWith('video/')) {
            mediaType = 'video';
        } else if (req.file.mimetype.startsWith('audio/')) {
            mediaType = 'audio';
        }

        res.json({ mediaUrl, mediaType });
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

module.exports = router;

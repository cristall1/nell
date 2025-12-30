const express = require('express');
const multer = require('multer');
const path = require('path');
const { v4: uuidv4 } = require('uuid');
const db = require('../db');
const { authenticateToken } = require('../middleware/auth');

const router = express.Router();

// File upload config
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
    limits: { fileSize: 10 * 1024 * 1024 } // 10MB
});

// Check username availability (public endpoint - no auth required)
router.get('/check-username', async (req, res) => {
    try {
        const { username } = req.query;

        if (!username || username.length < 3) {
            return res.json({ available: false });
        }

        const result = await db.query(
            'SELECT id FROM users WHERE username = $1',
            [username.toLowerCase()]
        );

        res.json({ available: result.rows.length === 0 });
    } catch (err) {
        console.error('Check username error:', err);
        res.status(500).json({ error: 'Server error', available: false });
    }
});

// Get current user profile
router.get('/me', authenticateToken, async (req, res) => {
    try {
        const result = await db.query(
            `SELECT id, username, email, display_name, avatar_url, bio, is_online, last_seen, created_at
             FROM users WHERE id = $1`,
            [req.user.userId]
        );

        if (result.rows.length === 0) {
            return res.status(404).json({ error: 'User not found' });
        }

        const user = result.rows[0];
        res.json({
            id: user.id,
            username: user.username,
            email: user.email,
            displayName: user.display_name,
            avatarUrl: user.avatar_url,
            bio: user.bio,
            isOnline: user.is_online,
            lastSeen: user.last_seen,
            createdAt: user.created_at
        });
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

// Update profile
router.put('/me', authenticateToken, async (req, res) => {
    try {
        const { displayName, bio } = req.body;

        const result = await db.query(
            `UPDATE users SET display_name = COALESCE($1, display_name), bio = COALESCE($2, bio)
             WHERE id = $3
             RETURNING id, username, email, display_name, avatar_url, bio`,
            [displayName, bio, req.user.userId]
        );

        const user = result.rows[0];
        res.json({
            id: user.id,
            username: user.username,
            email: user.email,
            displayName: user.display_name,
            avatarUrl: user.avatar_url,
            bio: user.bio
        });
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

// Upload avatar
router.post('/me/avatar', authenticateToken, upload.single('avatar'), async (req, res) => {
    try {
        if (!req.file) {
            return res.status(400).json({ error: 'No file uploaded' });
        }

        const avatarUrl = `/uploads/${req.file.filename}`;

        await db.query(
            'UPDATE users SET avatar_url = $1 WHERE id = $2',
            [avatarUrl, req.user.userId]
        );

        res.json({ avatarUrl });
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

// Search users
router.get('/search', authenticateToken, async (req, res) => {
    try {
        const { q } = req.query;

        if (!q || q.length < 3) {
            return res.json([]);
        }

        const result = await db.query(
            `SELECT id, username, display_name, avatar_url, bio, is_online, last_seen
             FROM users 
             WHERE username ILIKE $1 AND id != $2
             LIMIT 20`,
            [`%${q}%`, req.user.userId]
        );

        res.json(result.rows.map(u => ({
            id: u.id,
            username: u.username,
            displayName: u.display_name,
            avatarUrl: u.avatar_url,
            bio: u.bio,
            isOnline: u.is_online,
            lastSeen: u.last_seen
        })));
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

// Get user by ID
router.get('/:id', authenticateToken, async (req, res) => {
    try {
        const result = await db.query(
            `SELECT id, username, display_name, avatar_url, bio, is_online, last_seen
             FROM users WHERE id = $1`,
            [req.params.id]
        );

        if (result.rows.length === 0) {
            return res.status(404).json({ error: 'User not found' });
        }

        const user = result.rows[0];
        res.json({
            id: user.id,
            username: user.username,
            displayName: user.display_name,
            avatarUrl: user.avatar_url,
            bio: user.bio,
            isOnline: user.is_online,
            lastSeen: user.last_seen
        });
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

module.exports = router;

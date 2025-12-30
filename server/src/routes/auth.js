const express = require('express');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { v4: uuidv4 } = require('uuid');
const db = require('../db');
const { authenticateToken } = require('../middleware/auth');
const { consumeLoginKey } = require('../loginKeys');

const router = express.Router();

// Register
router.post('/register', async (req, res) => {
    try {
        if (process.env.ALLOW_REGISTRATION !== 'true') {
            return res.status(403).json({ error: 'Registration disabled. Use key login.' });
        }

        const { username, email, password, displayName } = req.body;

        // Validate input
        if (!username || !email || !password) {
            return res.status(400).json({ error: 'Missing required fields' });
        }

        if (username.length < 3 || username.length > 50) {
            return res.status(400).json({ error: 'Username must be 3-50 characters' });
        }

        if (password.length < 6) {
            return res.status(400).json({ error: 'Password must be at least 6 characters' });
        }

        // Check if username or email exists
        const existingUser = await db.query(
            'SELECT id FROM users WHERE username = $1 OR email = $2',
            [username.toLowerCase(), email.toLowerCase()]
        );

        if (existingUser.rows.length > 0) {
            return res.status(409).json({ error: 'Username or email already exists' });
        }

        // Hash password
        const passwordHash = await bcrypt.hash(password, 10);

        // Create user
        const result = await db.query(
            `INSERT INTO users (username, email, password_hash, display_name)
             VALUES ($1, $2, $3, $4)
             RETURNING id, username, email, display_name, avatar_url, bio, is_online, created_at`,
            [username.toLowerCase(), email.toLowerCase(), passwordHash, displayName || username]
        );

        const user = result.rows[0];

        // Generate JWT
        const token = jwt.sign(
            { userId: user.id, username: user.username },
            process.env.JWT_SECRET,
            { expiresIn: '30d' }
        );

        res.status(201).json({
            token,
            user: {
                id: user.id,
                username: user.username,
                email: user.email,
                displayName: user.display_name,
                avatarUrl: user.avatar_url,
                bio: user.bio,
                isOnline: user.is_online
            }
        });
    } catch (err) {
        console.error('Register error:', err);
        res.status(500).json({ error: 'Server error' });
    }
});

// Login
router.post('/login', async (req, res) => {
    try {
        const { email, password } = req.body;

        if (!email || !password) {
            return res.status(400).json({ error: 'Email and password required' });
        }

        // Find user
        const result = await db.query(
            'SELECT * FROM users WHERE email = $1',
            [email.toLowerCase()]
        );

        if (result.rows.length === 0) {
            return res.status(401).json({ error: 'Invalid credentials' });
        }

        const user = result.rows[0];

        // Check password
        const validPassword = await bcrypt.compare(password, user.password_hash);
        if (!validPassword) {
            return res.status(401).json({ error: 'Invalid credentials' });
        }

        // Update online status
        await db.query('UPDATE users SET is_online = true WHERE id = $1', [user.id]);

        // Generate JWT
        const token = jwt.sign(
            { userId: user.id, username: user.username },
            process.env.JWT_SECRET,
            { expiresIn: '30d' }
        );

        res.json({
            token,
            user: {
                id: user.id,
                username: user.username,
                email: user.email,
                displayName: user.display_name,
                avatarUrl: user.avatar_url,
                bio: user.bio,
                isOnline: true
            }
        });
    } catch (err) {
        console.error('Login error:', err);
        res.status(500).json({ error: 'Server error' });
    }
});

// Login with one-time key (Telegram-issued)
router.post('/key-login', async (req, res) => {
    try {
        const { key } = req.body;
        if (!key || typeof key !== 'string') {
            return res.status(400).json({ error: 'Key required' });
        }

        const result = await consumeLoginKey(key.trim());
        if (!result.valid) {
            return res.status(401).json({ error: result.reason || 'Invalid key' });
        }

        const userRes = await db.query(
            'SELECT * FROM users WHERE id = $1',
            [result.userId]
        );

        if (userRes.rows.length === 0) {
            return res.status(404).json({ error: 'User not found' });
        }

        const user = userRes.rows[0];

        // Update online status
        await db.query('UPDATE users SET is_online = true WHERE id = $1', [user.id]);

        const token = jwt.sign(
            { userId: user.id, username: user.username },
            process.env.JWT_SECRET,
            { expiresIn: '30d' }
        );

        res.json({
            token,
            user: {
                id: user.id,
                username: user.username,
                email: user.email,
                displayName: user.display_name,
                avatarUrl: user.avatar_url,
                bio: user.bio,
                isOnline: true
            }
        });
    } catch (err) {
        console.error('Key login error:', err);
        res.status(500).json({ error: 'Server error' });
    }
});

// Logout
router.post('/logout', authenticateToken, async (req, res) => {
    try {
        await db.query(
            'UPDATE users SET is_online = false, last_seen = NOW() WHERE id = $1',
            [req.user.userId]
        );
        res.json({ message: 'Logged out successfully' });
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

// Check username availability
router.get('/check-username/:username', async (req, res) => {
    try {
        const { username } = req.params;
        const result = await db.query(
            'SELECT id FROM users WHERE username = $1',
            [username.toLowerCase()]
        );
        res.json({ available: result.rows.length === 0 });
    } catch (err) {
        res.status(500).json({ error: 'Server error' });
    }
});

module.exports = router;

const db = require('./db');

// Simple random key generator: 8 upper-case chars
function generateKeyCode(length = 8) {
    const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    let result = '';
    for (let i = 0; i < length; i++) {
        result += alphabet[Math.floor(Math.random() * alphabet.length)];
    }
    return result;
}

async function ensureLoginKeysTable() {
    await db.query(`
        CREATE TABLE IF NOT EXISTS login_keys (
            id SERIAL PRIMARY KEY,
            user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            key_code VARCHAR(32) UNIQUE NOT NULL,
            created_at TIMESTAMPTZ DEFAULT NOW(),
            expires_at TIMESTAMPTZ NOT NULL,
            used_at TIMESTAMPTZ
        );
        CREATE INDEX IF NOT EXISTS idx_login_keys_code ON login_keys(key_code);
        CREATE INDEX IF NOT EXISTS idx_login_keys_user ON login_keys(user_id);
    `);
}

async function createLoginKey(userId, ttlHours = 24) {
    const keyCode = generateKeyCode(8);
    const expiresAt = new Date(Date.now() + ttlHours * 60 * 60 * 1000);
    await db.query(
        `INSERT INTO login_keys (user_id, key_code, expires_at) VALUES ($1, $2, $3)`,
        [userId, keyCode, expiresAt.toISOString()]
    );
    return { keyCode, expiresAt };
}

async function consumeLoginKey(keyCode) {
    const normalized = keyCode.trim().toUpperCase();
    const result = await db.query(
        `SELECT * FROM login_keys WHERE key_code = $1`,
        [normalized]
    );

    if (result.rows.length === 0) {
        return { valid: false, reason: 'Invalid key' };
    }

    const row = result.rows[0];

    if (row.used_at) {
        return { valid: false, reason: 'Key already used' };
    }

    const now = new Date();
    if (row.expires_at && new Date(row.expires_at) < now) {
        return { valid: false, reason: 'Key expired' };
    }

    await db.query(
        `UPDATE login_keys SET used_at = NOW() WHERE id = $1`,
        [row.id]
    );

    return { valid: true, userId: row.user_id };
}

module.exports = {
    ensureLoginKeysTable,
    createLoginKey,
    consumeLoginKey
};

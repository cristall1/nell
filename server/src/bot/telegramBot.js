const { Telegraf } = require('telegraf');
const bcrypt = require('bcryptjs');
const { v4: uuidv4 } = require('uuid');
const db = require('../db');
const { createLoginKey, ensureLoginKeysTable } = require('../loginKeys');

// Admin only - your Telegram user ID
const ADMIN_USER_ID = 5912983856;

function isAdmin(ctx) {
    return ctx.from?.id === ADMIN_USER_ID;
}

async function ensureUser(username, displayName) {
    const uname = username.toLowerCase();
    const existing = await db.query(
        'SELECT id, username FROM users WHERE username = $1',
        [uname]
    );

    if (existing.rows.length > 0) {
        return existing.rows[0];
    }

    // Create random password (not used for key-login)
    const passwordHash = await bcrypt.hash(uuidv4(), 10);
    const result = await db.query(
        `INSERT INTO users (username, email, password_hash, display_name)
         VALUES ($1, $2, $3, $4)
         RETURNING id, username`,
        [uname, `${uname}@nellchat.local`, passwordHash, displayName || uname]
    );
    return result.rows[0];
}

async function handleKeyCommand(ctx, arg) {
    const raw = (arg || '').trim();
    if (!raw) {
        return ctx.reply('Укажи имя пользователя после команды: /key your_username');
    }
    if (raw.length < 3 || raw.length > 50) {
        return ctx.reply('Имя пользователя должно быть от 3 до 50 символов.');
    }

    await ensureLoginKeysTable();
    const user = await ensureUser(raw, ctx.from?.first_name || raw);
    const { keyCode, expiresAt } = await createLoginKey(user.id);

    return ctx.reply(
        `🔑 Ключ для входа: ${keyCode}\n` +
        `Пользователь: ${user.username}\n` +
        `Действует до: ${expiresAt.toISOString()}\n\n` +
        `Используй ключ в приложении в поле входа.`
    );
}

function startTelegramBot() {
    const token = process.env.TELEGRAM_BOT_TOKEN;
    if (!token) {
        console.log('ℹ️ Telegram bot not started: TELEGRAM_BOT_TOKEN not set');
        return;
    }

    const bot = new Telegraf(token);

    bot.start((ctx) => {
        if (!isAdmin(ctx)) {
            return ctx.reply('⛔ Доступ запрещён. Этот бот только для администратора.');
        }
        ctx.reply('Привет! Я выдаю ключи для входа в Nell.\n\nИспользуй /key username');
    });

    bot.command('key', async (ctx) => {
        if (!isAdmin(ctx)) {
            return ctx.reply('⛔ Доступ запрещён. Этот бот только для администратора.');
        }
        const arg = ctx.message?.text?.split(' ').slice(1).join(' ');
        try {
            await handleKeyCommand(ctx, arg);
        } catch (e) {
            console.error('Bot error', e);
            ctx.reply('Ошибка при выдаче ключа. Попробуй ещё раз позже.');
        }
    });

    bot.launch();
    console.log('🤖 Telegram bot started (admin only: ' + ADMIN_USER_ID + ')');

    // Graceful stop
    process.once('SIGINT', () => bot.stop('SIGINT'));
    process.once('SIGTERM', () => bot.stop('SIGTERM'));
}

module.exports = { startTelegramBot };

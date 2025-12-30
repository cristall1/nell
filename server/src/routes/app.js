const express = require('express');
const path = require('path');
const fs = require('fs');
const multer = require('multer');

const router = express.Router();

// APK storage configuration
const uploadDir = path.join(__dirname, '../../uploads');
if (!fs.existsSync(uploadDir)) {
    fs.mkdirSync(uploadDir, { recursive: true });
}

const storage = multer.diskStorage({
    destination: (req, file, cb) => {
        cb(null, uploadDir);
    },
    filename: (req, file, cb) => {
        cb(null, 'app-release.apk');
    }
});

const upload = multer({
    storage,
    limits: { fileSize: 100 * 1024 * 1024 }, // 100MB max
    fileFilter: (req, file, cb) => {
        if (file.originalname.endsWith('.apk')) {
            cb(null, true);
        } else {
            cb(new Error('Only APK files allowed'));
        }
    }
});

// App version config file path
const versionConfigPath = path.join(__dirname, '../../version-config.json');

// Default version config
const defaultConfig = {
    versionCode: 1,
    versionName: "1.0.0",
    minVersionCode: 1,
    releaseNotes: "Первый релиз",
    downloadUrl: "/api/app/download",
    updatedAt: new Date().toISOString(),
    apkSize: 0
};

// Load or create version config
function loadVersionConfig() {
    try {
        if (fs.existsSync(versionConfigPath)) {
            const data = fs.readFileSync(versionConfigPath, 'utf8');
            return JSON.parse(data);
        }
    } catch (e) {
        console.error('Error loading version config:', e);
    }
    return defaultConfig;
}

// Save version config
function saveVersionConfig(config) {
    try {
        fs.writeFileSync(versionConfigPath, JSON.stringify(config, null, 2));
        return true;
    } catch (e) {
        console.error('Error saving version config:', e);
        return false;
    }
}

// Get APK file size
function getApkSize() {
    const apkPath = path.join(uploadDir, 'app-release.apk');
    if (fs.existsSync(apkPath)) {
        const stats = fs.statSync(apkPath);
        return stats.size;
    }
    return 0;
}

// Get latest version info
router.get('/version', (req, res) => {
    const config = loadVersionConfig();
    config.apkSize = getApkSize();
    res.json(config);
});

// Download APK
router.get('/download', (req, res) => {
    const apkPath = path.join(uploadDir, 'app-release.apk');

    if (!fs.existsSync(apkPath)) {
        return res.status(404).json({ error: 'APK not found' });
    }

    res.download(apkPath, `NellChat-v${loadVersionConfig().versionName}.apk`);
});

// Admin: Get stats
router.get('/admin/stats', (req, res) => {
    // Simple stats for now
    const config = loadVersionConfig();
    const apkExists = fs.existsSync(path.join(uploadDir, 'app-release.apk'));

    res.json({
        currentVersion: config.versionName,
        versionCode: config.versionCode,
        minVersionCode: config.minVersionCode,
        releaseNotes: config.releaseNotes,
        apkSize: getApkSize(),
        apkExists,
        updatedAt: config.updatedAt
    });
});

// Admin: Update version config
router.post('/admin/config', express.json(), (req, res) => {
    const { versionCode, versionName, minVersionCode, releaseNotes } = req.body;

    const config = loadVersionConfig();

    if (versionCode !== undefined) config.versionCode = parseInt(versionCode);
    if (versionName !== undefined) config.versionName = versionName;
    if (minVersionCode !== undefined) config.minVersionCode = parseInt(minVersionCode);
    if (releaseNotes !== undefined) config.releaseNotes = releaseNotes;
    config.updatedAt = new Date().toISOString();

    if (saveVersionConfig(config)) {
        res.json({ success: true, config });
    } else {
        res.status(500).json({ error: 'Failed to save config' });
    }
});

// Admin: Upload new APK
router.post('/admin/upload', upload.single('apk'), (req, res) => {
    if (!req.file) {
        return res.status(400).json({ error: 'No APK file provided' });
    }

    const config = loadVersionConfig();
    config.apkSize = req.file.size;
    config.updatedAt = new Date().toISOString();
    saveVersionConfig(config);

    console.log(`✅ New APK uploaded: ${req.file.size} bytes`);

    res.json({
        success: true,
        filename: req.file.filename,
        size: req.file.size
    });
});

// Admin: Send push notification to all users about update
router.post('/admin/notify-update', express.json(), (req, res) => {
    const io = req.app.get('io');
    const connectedUsers = req.app.get('connectedUsers');

    if (!io) {
        return res.status(500).json({ error: 'Socket.IO not initialized' });
    }

    const config = loadVersionConfig();

    // Broadcast update notification to all connected users
    io.emit('app_update_available', {
        versionCode: config.versionCode,
        versionName: config.versionName,
        releaseNotes: config.releaseNotes,
        isForceUpdate: req.body.force || false
    });

    const userCount = connectedUsers ? connectedUsers.size : 0;
    console.log(`📢 Update notification sent to ${userCount} connected users`);

    res.json({
        success: true,
        notifiedUsers: userCount,
        version: config.versionName
    });
});

// Admin Panel HTML
router.get('/admin', (req, res) => {
    res.send(`
<!DOCTYPE html>
<html lang="ru">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>NellChat Admin - Управление обновлениями</title>
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
    <style>
        * {
            margin: 0;
            padding: 0;
            box-sizing: border-box;
        }
        
        body {
            font-family: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            min-height: 100vh;
            padding: 20px;
        }
        
        .container {
            max-width: 900px;
            margin: 0 auto;
        }
        
        .header {
            text-align: center;
            color: white;
            margin-bottom: 30px;
        }
        
        .header h1 {
            font-size: 2.5rem;
            font-weight: 700;
            margin-bottom: 8px;
            text-shadow: 0 2px 10px rgba(0,0,0,0.2);
        }
        
        .header p {
            opacity: 0.9;
            font-size: 1.1rem;
        }
        
        .card {
            background: white;
            border-radius: 16px;
            padding: 24px;
            margin-bottom: 20px;
            box-shadow: 0 10px 40px rgba(0,0,0,0.15);
        }
        
        .card h2 {
            color: #333;
            font-size: 1.3rem;
            margin-bottom: 20px;
            display: flex;
            align-items: center;
            gap: 10px;
        }
        
        .stats-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
            gap: 15px;
            margin-bottom: 20px;
        }
        
        .stat-box {
            background: linear-gradient(135deg, #f5f7fa 0%, #e4e8f0 100%);
            border-radius: 12px;
            padding: 20px;
            text-align: center;
        }
        
        .stat-box .value {
            font-size: 1.8rem;
            font-weight: 700;
            color: #667eea;
        }
        
        .stat-box .label {
            color: #666;
            font-size: 0.85rem;
            margin-top: 4px;
        }
        
        .form-group {
            margin-bottom: 16px;
        }
        
        .form-group label {
            display: block;
            margin-bottom: 6px;
            color: #555;
            font-weight: 500;
        }
        
        .form-group input, .form-group textarea {
            width: 100%;
            padding: 12px;
            border: 2px solid #e4e8f0;
            border-radius: 10px;
            font-size: 1rem;
            transition: all 0.3s;
        }
        
        .form-group input:focus, .form-group textarea:focus {
            outline: none;
            border-color: #667eea;
            box-shadow: 0 0 0 4px rgba(102, 126, 234, 0.1);
        }
        
        .form-group textarea {
            resize: vertical;
            min-height: 100px;
        }
        
        .form-row {
            display: grid;
            grid-template-columns: 1fr 1fr 1fr;
            gap: 15px;
        }
        
        .btn {
            display: inline-flex;
            align-items: center;
            justify-content: center;
            gap: 8px;
            padding: 14px 28px;
            border: none;
            border-radius: 10px;
            font-size: 1rem;
            font-weight: 600;
            cursor: pointer;
            transition: all 0.3s;
        }
        
        .btn-primary {
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            color: white;
        }
        
        .btn-primary:hover {
            transform: translateY(-2px);
            box-shadow: 0 5px 20px rgba(102, 126, 234, 0.4);
        }
        
        .btn-success {
            background: linear-gradient(135deg, #11998e 0%, #38ef7d 100%);
            color: white;
        }
        
        .btn-success:hover {
            transform: translateY(-2px);
            box-shadow: 0 5px 20px rgba(56, 239, 125, 0.4);
        }
        
        .btn-warning {
            background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%);
            color: white;
        }
        
        .btn-warning:hover {
            transform: translateY(-2px);
            box-shadow: 0 5px 20px rgba(245, 87, 108, 0.4);
        }
        
        .btn:disabled {
            opacity: 0.6;
            cursor: not-allowed;
            transform: none !important;
        }
        
        .upload-zone {
            border: 3px dashed #e4e8f0;
            border-radius: 12px;
            padding: 40px;
            text-align: center;
            transition: all 0.3s;
            cursor: pointer;
            position: relative;
        }
        
        .upload-zone:hover, .upload-zone.drag-over {
            border-color: #667eea;
            background: rgba(102, 126, 234, 0.05);
        }
        
        .upload-zone input[type="file"] {
            position: absolute;
            inset: 0;
            opacity: 0;
            cursor: pointer;
        }
        
        .upload-icon {
            font-size: 3rem;
            margin-bottom: 10px;
        }
        
        .upload-text {
            color: #666;
        }
        
        .upload-text strong {
            color: #667eea;
        }
        
        .button-row {
            display: flex;
            gap: 12px;
            flex-wrap: wrap;
        }
        
        .alert {
            padding: 14px 18px;
            border-radius: 10px;
            margin-bottom: 15px;
            display: flex;
            align-items: center;
            gap: 10px;
        }
        
        .alert-success {
            background: #d4edda;
            color: #155724;
            border: 1px solid #c3e6cb;
        }
        
        .alert-error {
            background: #f8d7da;
            color: #721c24;
            border: 1px solid #f5c6cb;
        }
        
        .alert-info {
            background: #cce5ff;
            color: #004085;
            border: 1px solid #b8daff;
        }
        
        .progress-bar {
            width: 100%;
            height: 6px;
            background: #e4e8f0;
            border-radius: 3px;
            overflow: hidden;
            margin-top: 10px;
        }
        
        .progress-bar .fill {
            height: 100%;
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            transition: width 0.3s;
        }
        
        .file-info {
            display: flex;
            align-items: center;
            gap: 12px;
            padding: 15px;
            background: #f8f9fa;
            border-radius: 10px;
            margin-top: 15px;
        }
        
        .file-icon {
            font-size: 2rem;
        }
        
        .file-details {
            flex: 1;
        }
        
        .file-name {
            font-weight: 600;
            color: #333;
        }
        
        .file-size {
            color: #666;
            font-size: 0.9rem;
        }
        
        #messages {
            margin-bottom: 15px;
        }
        
        @media (max-width: 600px) {
            .form-row {
                grid-template-columns: 1fr;
            }
            
            .button-row {
                flex-direction: column;
            }
            
            .btn {
                width: 100%;
            }
        }
    </style>
</head>
<body>
    <div class="container">
        <div class="header">
            <h1>🚀 NellChat Admin</h1>
            <p>Управление обновлениями приложения</p>
        </div>
        
        <div id="messages"></div>
        
        <div class="card">
            <h2>📊 Статистика</h2>
            <div class="stats-grid">
                <div class="stat-box">
                    <div class="value" id="currentVersion">-</div>
                    <div class="label">Текущая версия</div>
                </div>
                <div class="stat-box">
                    <div class="value" id="versionCode">-</div>
                    <div class="label">Version Code</div>
                </div>
                <div class="stat-box">
                    <div class="value" id="apkSize">-</div>
                    <div class="label">Размер APK</div>
                </div>
                <div class="stat-box">
                    <div class="value" id="apkStatus">-</div>
                    <div class="label">Статус APK</div>
                </div>
            </div>
        </div>
        
        <div class="card">
            <h2>📦 Загрузка нового APK</h2>
            <div class="upload-zone" id="uploadZone">
                <input type="file" id="apkFile" accept=".apk">
                <div class="upload-icon">📱</div>
                <div class="upload-text">
                    <strong>Нажмите</strong> или перетащите APK файл сюда
                </div>
            </div>
            <div id="uploadProgress" style="display: none;">
                <div class="progress-bar">
                    <div class="fill" id="progressFill"></div>
                </div>
            </div>
            <div id="fileInfo" style="display: none;" class="file-info">
                <div class="file-icon">✅</div>
                <div class="file-details">
                    <div class="file-name" id="fileName"></div>
                    <div class="file-size" id="fileSize"></div>
                </div>
            </div>
        </div>
        
        <div class="card">
            <h2>⚙️ Настройки версии</h2>
            <div class="form-row">
                <div class="form-group">
                    <label>Version Code</label>
                    <input type="number" id="inputVersionCode" min="1">
                </div>
                <div class="form-group">
                    <label>Version Name</label>
                    <input type="text" id="inputVersionName" placeholder="1.0.0">
                </div>
                <div class="form-group">
                    <label>Min Version Code</label>
                    <input type="number" id="inputMinVersionCode" min="1">
                </div>
            </div>
            <div class="form-group">
                <label>Примечания к релизу</label>
                <textarea id="inputReleaseNotes" placeholder="Что нового в этой версии..."></textarea>
            </div>
            <div class="button-row">
                <button class="btn btn-primary" onclick="saveConfig()">
                    💾 Сохранить настройки
                </button>
            </div>
        </div>
        
        <div class="card">
            <h2>📢 Уведомление об обновлении</h2>
            <p style="color: #666; margin-bottom: 20px;">
                Отправить push-уведомление всем подключенным пользователям о доступности обновления.
            </p>
            <div class="button-row">
                <button class="btn btn-success" onclick="sendNotification(false)">
                    📤 Отправить уведомление
                </button>
                <button class="btn btn-warning" onclick="sendNotification(true)">
                    ⚠️ Принудительное обновление
                </button>
            </div>
        </div>
    </div>
    
    <script>
        const API_BASE = '/api/app';
        
        // Utility functions
        function formatBytes(bytes) {
            if (bytes === 0) return '0 B';
            const k = 1024;
            const sizes = ['B', 'KB', 'MB', 'GB'];
            const i = Math.floor(Math.log(bytes) / Math.log(k));
            return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
        }
        
        function showMessage(text, type = 'info') {
            const container = document.getElementById('messages');
            const alert = document.createElement('div');
            alert.className = 'alert alert-' + type;
            alert.innerHTML = text;
            container.appendChild(alert);
            setTimeout(() => alert.remove(), 5000);
        }
        
        // Load stats
        async function loadStats() {
            try {
                const res = await fetch(API_BASE + '/admin/stats');
                const data = await res.json();
                
                document.getElementById('currentVersion').textContent = data.currentVersion;
                document.getElementById('versionCode').textContent = data.versionCode;
                document.getElementById('apkSize').textContent = data.apkSize ? formatBytes(data.apkSize) : '-';
                document.getElementById('apkStatus').textContent = data.apkExists ? '✅ Есть' : '❌ Нет';
                
                document.getElementById('inputVersionCode').value = data.versionCode;
                document.getElementById('inputVersionName').value = data.currentVersion;
                document.getElementById('inputMinVersionCode').value = data.minVersionCode;
                document.getElementById('inputReleaseNotes').value = data.releaseNotes;
            } catch (e) {
                showMessage('❌ Ошибка загрузки статистики', 'error');
            }
        }
        
        // Save config
        async function saveConfig() {
            try {
                const res = await fetch(API_BASE + '/admin/config', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        versionCode: parseInt(document.getElementById('inputVersionCode').value),
                        versionName: document.getElementById('inputVersionName').value,
                        minVersionCode: parseInt(document.getElementById('inputMinVersionCode').value),
                        releaseNotes: document.getElementById('inputReleaseNotes').value
                    })
                });
                
                if (res.ok) {
                    showMessage('✅ Настройки сохранены!', 'success');
                    loadStats();
                } else {
                    showMessage('❌ Ошибка сохранения', 'error');
                }
            } catch (e) {
                showMessage('❌ Ошибка: ' + e.message, 'error');
            }
        }
        
        // Upload APK
        async function uploadApk(file) {
            const formData = new FormData();
            formData.append('apk', file);
            
            document.getElementById('uploadProgress').style.display = 'block';
            
            try {
                const xhr = new XMLHttpRequest();
                
                xhr.upload.onprogress = (e) => {
                    if (e.lengthComputable) {
                        const percent = (e.loaded / e.total) * 100;
                        document.getElementById('progressFill').style.width = percent + '%';
                    }
                };
                
                xhr.onload = () => {
                    document.getElementById('uploadProgress').style.display = 'none';
                    
                    if (xhr.status === 200) {
                        const data = JSON.parse(xhr.responseText);
                        showMessage('✅ APK успешно загружен!', 'success');
                        
                        document.getElementById('fileInfo').style.display = 'flex';
                        document.getElementById('fileName').textContent = file.name;
                        document.getElementById('fileSize').textContent = formatBytes(file.size);
                        
                        loadStats();
                    } else {
                        showMessage('❌ Ошибка загрузки APK', 'error');
                    }
                };
                
                xhr.onerror = () => {
                    document.getElementById('uploadProgress').style.display = 'none';
                    showMessage('❌ Ошибка сети', 'error');
                };
                
                xhr.open('POST', API_BASE + '/admin/upload');
                xhr.send(formData);
                
            } catch (e) {
                document.getElementById('uploadProgress').style.display = 'none';
                showMessage('❌ Ошибка: ' + e.message, 'error');
            }
        }
        
        // Send notification
        async function sendNotification(force) {
            try {
                const res = await fetch(API_BASE + '/admin/notify-update', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ force })
                });
                
                const data = await res.json();
                
                if (res.ok) {
                    showMessage('✅ Уведомление отправлено ' + data.notifiedUsers + ' пользователям!', 'success');
                } else {
                    showMessage('❌ Ошибка отправки', 'error');
                }
            } catch (e) {
                showMessage('❌ Ошибка: ' + e.message, 'error');
            }
        }
        
        // File input handling
        const uploadZone = document.getElementById('uploadZone');
        const fileInput = document.getElementById('apkFile');
        
        uploadZone.addEventListener('dragover', (e) => {
            e.preventDefault();
            uploadZone.classList.add('drag-over');
        });
        
        uploadZone.addEventListener('dragleave', () => {
            uploadZone.classList.remove('drag-over');
        });
        
        uploadZone.addEventListener('drop', (e) => {
            e.preventDefault();
            uploadZone.classList.remove('drag-over');
            
            const file = e.dataTransfer.files[0];
            if (file && file.name.endsWith('.apk')) {
                uploadApk(file);
            } else {
                showMessage('❌ Только APK файлы!', 'error');
            }
        });
        
        fileInput.addEventListener('change', (e) => {
            const file = e.target.files[0];
            if (file) {
                uploadApk(file);
            }
        });
        
        // Initial load
        loadStats();
    </script>
</body>
</html>
    `);
});

module.exports = router;

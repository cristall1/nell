# WebRTC Video/Audio Call Setup

## Архитектура

```
┌─────────────────┐     WebSocket      ┌─────────────────┐     WebSocket     ┌─────────────────┐
│   Android App   │◄──────────────────►│  Node.js Server │◄─────────────────►│   Android App   │
│   (Caller)      │   Socket.IO        │   (Signaling)   │   Socket.IO       │   (Callee)      │
└────────┬────────┘                    └─────────────────┘                   └────────┬────────┘
         │                                                                            │
         │              WebRTC P2P Connection (Audio/Video)                          │
         └────────────────────────────────────────────────────────────────────────────┘
                                    STUN Servers
```

## Клиентская часть (Android)

### Компоненты

1. **SignalingClient** (`feature/call/data/signaling/SignalingClient.kt`)
   - Socket.IO клиент для WebSocket сигнализации
   - Обмен SDP offer/answer
   - Trickle ICE для минимальной задержки
   - События: `call:created`, `call:answer`, `ice:candidate`, `call:end`

2. **WebRTCClient** (`feature/call/data/webrtc/WebRTCClient.kt`)
   - Управление PeerConnection
   - Видео/аудио захват и рендеринг
   - ICE кандидаты
   - Google STUN серверы для NAT traversal

3. **CallManager** (`feature/call/domain/CallManager.kt`)
   - Высокоуровневый API для UI
   - Координация SignalingClient и WebRTCClient
   - Управление состоянием звонка

4. **CallViewModel** (`feature/call/presentation/CallViewModel.kt`)
   - ViewModel для Compose UI
   - Управление состоянием UI

5. **ActiveCallScreen** (`feature/call/presentation/ActiveCallScreen.kt`)
   - UI для активного звонка
   - SurfaceViewRenderer для WebRTC видео
   - Контролы: mute, camera toggle, switch camera, end call

### Использование

```kotlin
// Инициализация CallManager
callManager.initialize(
    userId = currentUser.id,
    serverUrl = "http://91.200.13.114:3000"
)

// Начать звонок
callManager.startCall(
    calleeId = "user123",
    callType = CallType.VIDEO,
    localView = localSurfaceViewRenderer,
    remoteView = remoteSurfaceViewRenderer
)

// Принять входящий звонок
callManager.acceptCall(
    call = incomingCall,
    localView = localSurfaceViewRenderer,
    remoteView = remoteSurfaceViewRenderer
)

// Завершить звонок
callManager.endCall()
```

## Серверная часть (Node.js)

### Файлы

1. **signaling.js** - Модуль WebRTC сигнализации
2. **index.js** - Главный сервер с интеграцией сигнализации

### Socket.IO события

| Событие | Направление | Описание |
|---------|-------------|----------|
| `user:register` | Client → Server | Регистрация пользователя для звонков |
| `call:created` | Client → Server | Инициация нового звонка |
| `call:incoming` | Server → Client | Уведомление о входящем звонке |
| `call:answer` | Client ↔ Server | Отправка/получение ответа |
| `ice:candidate` | Client ↔ Server | Обмен ICE кандидатами |
| `call:end` | Client ↔ Server | Завершение звонка |
| `call:decline` | Client ↔ Server | Отклонение звонка |
| `call:update` | Server → Client | Обновление статуса звонка |

### Запуск сервера

```bash
cd server
npm install
npm run dev
```

### Health check

```bash
curl http://localhost:3000/health
# Response:
# {
#   "status": "ok",
#   "time": "2024-12-24T15:00:00.000Z",
#   "signaling": {
#     "activeCalls": 0,
#     "connectedUsers": 2
#   }
# }
```

## Оптимизации для низкой задержки

### Socket.IO (Сервер)
```javascript
const io = new Server(server, {
    transports: ['websocket'],     // WebSocket only - no polling
    pingTimeout: 30000,            // Fast disconnect detection
    pingInterval: 5000,            // Frequent pings
    allowUpgrades: false,          // Skip upgrade handshake
    perMessageDeflate: {
        threshold: 1024            // Skip compression for small messages
    }
});
```

### Socket.IO (Клиент)
```kotlin
IO.Options().apply {
    transports = arrayOf("websocket")
    reconnection = true
    reconnectionDelay = 1000
    upgrade = false
}
```

### WebRTC
- **ICE Trickle**: Candidates sent immediately as gathered
- **STUN Servers**: Multiple Google STUN servers for redundancy
- **Unified Plan SDP**: Modern SDP semantics
- **Hardware Scaling**: Enabled for video renderers

## Разрешения Android

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_PHONE_CALL" />
```

## Зависимости

### Android (build.gradle.kts)
```kotlin
// WebRTC
implementation(libs.webrtc)

// Socket.IO
implementation(libs.socketio.client)
```

### Server (package.json)
```json
{
  "dependencies": {
    "socket.io": "^4.7.2"
  }
}
```

## Тестирование

1. Запустите сервер
2. Подключите 2 Android устройства/эмулятора
3. Авторизуйтесь в обоих
4. Начните звонок с одного устройства
5. Примите звонок на втором

## Troubleshooting

### Нет соединения WebSocket
- Проверьте `usesCleartextTraffic="true"` в AndroidManifest.xml
- Проверьте network_security_config.xml
- Проверьте что сервер запущен и доступен

### Нет видео/аудио
- Проверьте разрешения камеры и микрофона
- Проверьте что ICE кандидаты обмениваются
- Проверьте логи WebRTC в Logcat

### Высокая задержка
- Убедитесь что используется WebSocket, а не polling
- Проверьте качество сети
- Рассмотрите добавление TURN сервера для NAT traversal

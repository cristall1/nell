# NellChat Server Deployment

## Quick Deploy

### 1. Подключись к серверу
```bash
ssh root@91.200.13.114
# Пароль: uQ608aB2y1x3
```

### 2. Установи зависимости (одноразово)
```bash
# Update system
apt update && apt upgrade -y

# Install Node.js 20
curl -fsSL https://deb.nodesource.com/setup_20.x | bash -
apt install -y nodejs

# Install PostgreSQL
apt install -y postgresql postgresql-contrib

# Install PM2
npm install -g pm2

# Create directories
mkdir -p /opt/nellchat/uploads
```

### 3. Создай базу данных
```bash
sudo -u postgres psql
```

В psql консоли:
```sql
CREATE USER nellchat WITH PASSWORD 'nellchat123';
CREATE DATABASE nellchat OWNER nellchat;
\c nellchat
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
\q
```

### 4. Загрузи файлы сервера
На локальном компьютере (PowerShell):
```powershell
cd C:\Users\PC\OneDrive\Desktop\nell\server
scp -r * root@91.200.13.114:/opt/nellchat/
```

### 5. Настрой базу данных
```bash
cd /opt/nellchat
sudo -u postgres psql -d nellchat -f schema.sql
```

### 6. Установи npm пакеты и запусти
```bash
cd /opt/nellchat
npm install
pm2 start src/index.js --name nellchat
pm2 save
pm2 startup
```

### 7. Проверь
```bash
curl http://localhost:3000/health
```

Должен вернуть: `{"status":"ok","time":"..."}`

## Сервер работает на:
- **API:** http://91.200.13.114:3000
- **WebSocket:** ws://91.200.13.114:3000

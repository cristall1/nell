#!/bin/bash
# NellChat Server Setup Script
# Run this on your VPS as root

set -e

echo "🚀 Setting up NellChat Server..."

# Update system
echo "📦 Updating system..."
apt update && apt upgrade -y

# Install Node.js 20
echo "📦 Installing Node.js 20..."
curl -fsSL https://deb.nodesource.com/setup_20.x | bash -
apt install -y nodejs

# Install PostgreSQL
echo "📦 Installing PostgreSQL..."
apt install -y postgresql postgresql-contrib

# Start PostgreSQL
systemctl start postgresql
systemctl enable postgresql

# Create database and user
echo "🗄️ Setting up database..."
sudo -u postgres psql <<EOF
CREATE USER nellchat WITH PASSWORD 'nellchat123';
CREATE DATABASE nellchat OWNER nellchat;
GRANT ALL PRIVILEGES ON DATABASE nellchat TO nellchat;
\c nellchat
GRANT ALL ON SCHEMA public TO nellchat;
EOF

# Create app directory
echo "📁 Creating app directory..."
mkdir -p /opt/nellchat
mkdir -p /opt/nellchat/uploads

# Install PM2
echo "📦 Installing PM2..."
npm install -g pm2

# Open port 3000
echo "🔥 Configuring firewall..."
ufw allow 3000/tcp || true

echo "✅ Server setup complete!"
echo ""
echo "Next steps:"
echo "1. Copy server files to /opt/nellchat/"
echo "2. Run: cd /opt/nellchat && npm install"
echo "3. Run: psql -U nellchat -d nellchat -f schema.sql"
echo "4. Run: pm2 start src/index.js --name nellchat"
echo "5. Run: pm2 save && pm2 startup"

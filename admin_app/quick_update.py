# Простой скрипт для загрузки APK
import requests
import os

SERVER = "http://91.200.13.114:3000"
APK_PATH = r"C:\Users\PC\OneDrive\Desktop\nell\app\build\outputs\apk\debug\app-debug.apk"

print("=" * 50)
print("NellChat - Загрузка обновления")
print("=" * 50)

# Проверяем файл
if not os.path.exists(APK_PATH):
    print(f"❌ Файл не найден: {APK_PATH}")
    input("Нажмите Enter для выхода...")
    exit(1)

size_mb = os.path.getsize(APK_PATH) / (1024 * 1024)
print(f"✅ APK найден: {size_mb:.1f} MB")

# Проверяем сервер
print("\n🔌 Проверка сервера...")
try:
    r = requests.get(f"{SERVER}/health", timeout=5)
    print(f"✅ Сервер доступен")
except:
    print(f"❌ Сервер недоступен: {SERVER}")
    input("Нажмите Enter для выхода...")
    exit(1)

# Загружаем APK
print("\n⬆️ Загрузка APK на сервер...")
try:
    with open(APK_PATH, 'rb') as f:
        files = {'apk': ('app-debug.apk', f)}
        r = requests.post(f"{SERVER}/api/app/admin/upload", files=files, timeout=300)
    
    if r.status_code == 200:
        print("✅ APK успешно загружен!")
    else:
        print(f"❌ Ошибка: {r.text}")
        input("Нажмите Enter для выхода...")
        exit(1)
except Exception as e:
    print(f"❌ Ошибка: {e}")
    input("Нажмите Enter для выхода...")
    exit(1)

# Обновляем версию
print("\n⚙️ Обновление версии на сервере...")
try:
    data = {
        'versionCode': 2,
        'versionName': '1.0.1',
        'minVersionCode': 1,
        'releaseNotes': 'Исправлена авторизация'
    }
    r = requests.post(f"{SERVER}/api/app/admin/config", json=data, timeout=10)
    if r.status_code == 200:
        print("✅ Версия обновлена: 1.0.1")
    else:
        print(f"⚠️ Ошибка обновления версии: {r.text}")
except Exception as e:
    print(f"⚠️ Ошибка: {e}")

# Отправляем уведомление
print("\n📢 Отправка уведомления пользователям...")
try:
    r = requests.post(f"{SERVER}/api/app/admin/notify-update", json={'force': False}, timeout=10)
    if r.status_code == 200:
        data = r.json()
        print(f"✅ Уведомление отправлено {data.get('notifiedUsers', 0)} пользователям!")
    else:
        print(f"⚠️ Ошибка: {r.text}")
except Exception as e:
    print(f"⚠️ Ошибка: {e}")

print("\n" + "=" * 50)
print("✅ ГОТОВО! Обновление загружено и отправлено!")
print("=" * 50)
input("\nНажмите Enter для выхода...")

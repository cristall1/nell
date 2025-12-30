# NellChat Admin - Desktop App for OTA Updates
# Compile to EXE with: pyinstaller --onefile --windowed --icon=icon.ico nell_admin.py

import tkinter as tk
from tkinter import ttk, filedialog, messagebox
import requests
import threading
import os
import json
import glob

# Config file path
CONFIG_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "config.json")

# Default configuration
DEFAULT_CONFIG = {
    "server_url": "http://91.200.13.114:3000",
    "project_path": "",
    "last_apk_path": ""
}

class NellAdminApp:
    def __init__(self, root):
        self.root = root
        self.root.title("🚀 NellChat Admin - Управление обновлениями")
        self.root.geometry("750x750")
        self.root.configure(bg="#1a1a2e")
        self.root.resizable(False, False)
        
        # Load config
        self.config = self.load_config()
        
        # Try to center window
        self.center_window()
        
        # Variables
        self.server_url = tk.StringVar(value=self.config.get("server_url", DEFAULT_CONFIG["server_url"]))
        self.project_path = tk.StringVar(value=self.config.get("project_path", ""))
        self.version_code = tk.StringVar(value="1")
        self.version_name = tk.StringVar(value="1.0.0")
        self.min_version = tk.StringVar(value="1")
        self.release_notes = tk.StringVar(value="")
        self.apk_path = tk.StringVar(value=self.config.get("last_apk_path", ""))
        self.status_text = tk.StringVar(value="Готов к работе")
        
        # Build UI
        self.create_widgets()
        
        # Auto-find APK if project path is set
        if self.project_path.get():
            self.find_apk_auto()
        
        # Load current config from server
        self.root.after(500, self.load_server_config)
    
    def load_config(self):
        try:
            if os.path.exists(CONFIG_FILE):
                with open(CONFIG_FILE, 'r', encoding='utf-8') as f:
                    return json.load(f)
        except:
            pass
        return DEFAULT_CONFIG.copy()
    
    def save_config(self):
        try:
            config = {
                "server_url": self.server_url.get(),
                "project_path": self.project_path.get(),
                "last_apk_path": self.apk_path.get()
            }
            with open(CONFIG_FILE, 'w', encoding='utf-8') as f:
                json.dump(config, f, ensure_ascii=False, indent=2)
        except Exception as e:
            print(f"Error saving config: {e}")
    
    def center_window(self):
        self.root.update_idletasks()
        width = 750
        height = 750
        x = (self.root.winfo_screenwidth() // 2) - (width // 2)
        y = (self.root.winfo_screenheight() // 2) - (height // 2)
        self.root.geometry(f'{width}x{height}+{x}+{y}')
    
    def create_widgets(self):
        bg_dark = "#1a1a2e"
        bg_card = "#16213e"
        
        # Main container with scroll
        main = tk.Frame(self.root, bg=bg_dark, padx=20, pady=15)
        main.pack(fill=tk.BOTH, expand=True)
        
        # Header
        tk.Label(main, text="🚀 NellChat Admin", bg=bg_dark, fg="white", 
                 font=("Segoe UI", 22, "bold")).pack(pady=(0, 3))
        tk.Label(main, text="Управление OTA обновлениями", bg=bg_dark, fg="#a0a0a0", 
                 font=("Segoe UI", 10)).pack(pady=(0, 15))
        
        # === Server Settings Card ===
        server_card = tk.Frame(main, bg=bg_card, padx=15, pady=12)
        server_card.pack(fill=tk.X, pady=(0, 10))
        
        tk.Label(server_card, text="🌐 Настройки сервера", bg=bg_card, fg="white", 
                 font=("Segoe UI", 12, "bold")).pack(anchor="w")
        
        server_row = tk.Frame(server_card, bg=bg_card)
        server_row.pack(fill=tk.X, pady=(8, 0))
        
        tk.Label(server_row, text="URL:", bg=bg_card, fg="#a0a0a0", 
                 font=("Segoe UI", 9)).pack(side=tk.LEFT)
        
        self.server_entry = tk.Entry(server_row, textvariable=self.server_url, 
                                      bg="#0f0f23", fg="white", insertbackground="white",
                                      font=("Segoe UI", 10), relief="flat", width=40)
        self.server_entry.pack(side=tk.LEFT, padx=(5, 10), ipady=6)
        
        test_btn = tk.Button(server_row, text="🔌 Проверить", command=self.test_connection,
                             bg="#667eea", fg="white", font=("Segoe UI", 9, "bold"),
                             relief="flat", padx=10, pady=4, cursor="hand2")
        test_btn.pack(side=tk.LEFT)
        
        # === Project Path Card ===
        project_card = tk.Frame(main, bg=bg_card, padx=15, pady=12)
        project_card.pack(fill=tk.X, pady=(0, 10))
        
        tk.Label(project_card, text="📁 Путь к проекту (для авто-поиска APK)", bg=bg_card, fg="white", 
                 font=("Segoe UI", 12, "bold")).pack(anchor="w")
        
        project_row = tk.Frame(project_card, bg=bg_card)
        project_row.pack(fill=tk.X, pady=(8, 0))
        
        self.project_entry = tk.Entry(project_row, textvariable=self.project_path, 
                                       bg="#0f0f23", fg="white", insertbackground="white",
                                       font=("Segoe UI", 10), relief="flat")
        self.project_entry.pack(side=tk.LEFT, fill=tk.X, expand=True, ipady=6, padx=(0, 10))
        
        browse_project_btn = tk.Button(project_row, text="📂", command=self.browse_project,
                                        bg="#667eea", fg="white", font=("Segoe UI", 10),
                                        relief="flat", padx=8, pady=4, cursor="hand2")
        browse_project_btn.pack(side=tk.LEFT, padx=(0, 5))
        
        find_apk_btn = tk.Button(project_row, text="🔍 Найти APK", command=self.find_apk_auto,
                                  bg="#38ef7d", fg="black", font=("Segoe UI", 9, "bold"),
                                  relief="flat", padx=10, pady=4, cursor="hand2")
        find_apk_btn.pack(side=tk.LEFT)
        
        # === APK Upload Card ===
        apk_card = tk.Frame(main, bg=bg_card, padx=15, pady=12)
        apk_card.pack(fill=tk.X, pady=(0, 10))
        
        tk.Label(apk_card, text="📦 Загрузка APK", bg=bg_card, fg="white", 
                 font=("Segoe UI", 12, "bold")).pack(anchor="w")
        
        apk_row = tk.Frame(apk_card, bg=bg_card)
        apk_row.pack(fill=tk.X, pady=(8, 0))
        
        self.apk_entry = tk.Entry(apk_row, textvariable=self.apk_path, 
                                   bg="#0f0f23", fg="white", insertbackground="white",
                                   font=("Segoe UI", 10), relief="flat")
        self.apk_entry.pack(side=tk.LEFT, fill=tk.X, expand=True, ipady=6, padx=(0, 10))
        
        browse_btn = tk.Button(apk_row, text="📂 Выбрать", command=self.browse_apk,
                               bg="#667eea", fg="white", font=("Segoe UI", 9, "bold"),
                               relief="flat", padx=12, pady=4, cursor="hand2")
        browse_btn.pack(side=tk.LEFT)
        
        upload_btn = tk.Button(apk_card, text="⬆️ Загрузить на сервер", command=self.upload_apk,
                               bg="#38ef7d", fg="black", font=("Segoe UI", 11, "bold"),
                               relief="flat", padx=20, pady=8, cursor="hand2")
        upload_btn.pack(pady=(12, 0))
        
        # Progress bar
        self.progress = ttk.Progressbar(apk_card, mode='determinate', length=400)
        self.progress.pack(pady=(8, 0))
        
        # APK info label
        self.apk_info_label = tk.Label(apk_card, text="", bg=bg_card, fg="#a0a0a0", 
                                        font=("Segoe UI", 9))
        self.apk_info_label.pack(pady=(5, 0))
        
        # === Version Settings Card ===
        version_card = tk.Frame(main, bg=bg_card, padx=15, pady=12)
        version_card.pack(fill=tk.X, pady=(0, 10))
        
        tk.Label(version_card, text="⚙️ Настройки версии", bg=bg_card, fg="white", 
                 font=("Segoe UI", 12, "bold")).pack(anchor="w", pady=(0, 8))
        
        # Three columns for version inputs
        ver_row = tk.Frame(version_card, bg=bg_card)
        ver_row.pack(fill=tk.X)
        
        # Version Code
        vc_frame = tk.Frame(ver_row, bg=bg_card)
        vc_frame.pack(side=tk.LEFT, expand=True, fill=tk.X, padx=(0, 8))
        tk.Label(vc_frame, text="Version Code", bg=bg_card, fg="#a0a0a0", 
                 font=("Segoe UI", 9)).pack(anchor="w")
        tk.Entry(vc_frame, textvariable=self.version_code, bg="#0f0f23", fg="white",
                 insertbackground="white", font=("Segoe UI", 11), relief="flat").pack(fill=tk.X, ipady=6)
        
        # Version Name
        vn_frame = tk.Frame(ver_row, bg=bg_card)
        vn_frame.pack(side=tk.LEFT, expand=True, fill=tk.X, padx=(0, 8))
        tk.Label(vn_frame, text="Version Name", bg=bg_card, fg="#a0a0a0", 
                 font=("Segoe UI", 9)).pack(anchor="w")
        tk.Entry(vn_frame, textvariable=self.version_name, bg="#0f0f23", fg="white",
                 insertbackground="white", font=("Segoe UI", 11), relief="flat").pack(fill=tk.X, ipady=6)
        
        # Min Version
        mv_frame = tk.Frame(ver_row, bg=bg_card)
        mv_frame.pack(side=tk.LEFT, expand=True, fill=tk.X)
        tk.Label(mv_frame, text="Min Version Code", bg=bg_card, fg="#a0a0a0", 
                 font=("Segoe UI", 9)).pack(anchor="w")
        tk.Entry(mv_frame, textvariable=self.min_version, bg="#0f0f23", fg="white",
                 insertbackground="white", font=("Segoe UI", 11), relief="flat").pack(fill=tk.X, ipady=6)
        
        # Release Notes
        tk.Label(version_card, text="Примечания к релизу", bg=bg_card, fg="#a0a0a0", 
                 font=("Segoe UI", 9)).pack(anchor="w", pady=(12, 0))
        
        self.notes_text = tk.Text(version_card, height=2, bg="#0f0f23", fg="white",
                                   insertbackground="white", font=("Segoe UI", 10),
                                   relief="flat", wrap=tk.WORD)
        self.notes_text.pack(fill=tk.X, pady=(5, 8))
        
        save_btn = tk.Button(version_card, text="💾 Сохранить настройки", command=self.save_version_config,
                             bg="#667eea", fg="white", font=("Segoe UI", 10, "bold"),
                             relief="flat", padx=15, pady=6, cursor="hand2")
        save_btn.pack()
        
        # === Notification Card ===
        notify_card = tk.Frame(main, bg=bg_card, padx=15, pady=12)
        notify_card.pack(fill=tk.X, pady=(0, 10))
        
        tk.Label(notify_card, text="📢 Уведомление пользователей", bg=bg_card, fg="white", 
                 font=("Segoe UI", 12, "bold")).pack(anchor="w")
        tk.Label(notify_card, text="Отправить push всем подключенным пользователям", 
                 bg=bg_card, fg="#a0a0a0", font=("Segoe UI", 9)).pack(anchor="w", pady=(3, 10))
        
        btn_row = tk.Frame(notify_card, bg=bg_card)
        btn_row.pack()
        
        notify_btn = tk.Button(btn_row, text="📤 Отправить уведомление", command=lambda: self.send_notification(False),
                               bg="#38ef7d", fg="black", font=("Segoe UI", 10, "bold"),
                               relief="flat", padx=15, pady=6, cursor="hand2")
        notify_btn.pack(side=tk.LEFT, padx=(0, 10))
        
        force_btn = tk.Button(btn_row, text="⚠️ Принудительное", command=lambda: self.send_notification(True),
                              bg="#f5576c", fg="white", font=("Segoe UI", 10, "bold"),
                              relief="flat", padx=15, pady=6, cursor="hand2")
        force_btn.pack(side=tk.LEFT)
        
        # === Status Bar ===
        status_frame = tk.Frame(main, bg=bg_dark)
        status_frame.pack(fill=tk.X, pady=(5, 0))
        
        self.status_label = tk.Label(status_frame, textvariable=self.status_text, 
                                      bg=bg_dark, fg="#38ef7d", font=("Segoe UI", 9))
        self.status_label.pack(side=tk.LEFT)
        
        refresh_btn = tk.Button(status_frame, text="🔄 Обновить", command=self.load_server_config,
                                bg=bg_dark, fg="white", font=("Segoe UI", 9),
                                relief="flat", cursor="hand2", bd=0)
        refresh_btn.pack(side=tk.RIGHT)
    
    def set_status(self, text, color="#38ef7d"):
        self.status_text.set(text)
        self.status_label.config(fg=color)
        self.root.update()
    
    def browse_project(self):
        path = filedialog.askdirectory(title="Выберите папку проекта Android")
        if path:
            self.project_path.set(path)
            self.save_config()
            self.find_apk_auto()
    
    def find_apk_auto(self):
        """Auto-find APK in project build outputs"""
        project = self.project_path.get()
        if not project:
            return
        
        self.set_status("🔍 Поиск APK...", "#ffd700")
        
        # Common APK locations in Android project
        search_patterns = [
            os.path.join(project, "app", "build", "outputs", "apk", "debug", "*.apk"),
            os.path.join(project, "app", "build", "outputs", "apk", "release", "*.apk"),
            os.path.join(project, "app", "build", "outputs", "apk", "**", "*.apk"),
            os.path.join(project, "build", "outputs", "apk", "**", "*.apk"),
        ]
        
        found_apks = []
        for pattern in search_patterns:
            found_apks.extend(glob.glob(pattern, recursive=True))
        
        if found_apks:
            # Sort by modification time, newest first
            found_apks.sort(key=os.path.getmtime, reverse=True)
            newest_apk = found_apks[0]
            self.apk_path.set(newest_apk)
            self.save_config()
            
            # Show APK info
            size_mb = os.path.getsize(newest_apk) / (1024 * 1024)
            self.apk_info_label.config(text=f"✅ Найден: {os.path.basename(newest_apk)} ({size_mb:.1f} MB)")
            self.set_status(f"✅ APK найден: {os.path.basename(newest_apk)}", "#38ef7d")
        else:
            self.apk_info_label.config(text="❌ APK не найден. Сначала соберите проект (assembleDebug)")
            self.set_status("❌ APK не найден в проекте", "#f5576c")
    
    def browse_apk(self):
        # Start in project build directory if available
        initial_dir = ""
        project = self.project_path.get()
        if project:
            build_dir = os.path.join(project, "app", "build", "outputs", "apk", "debug")
            if os.path.exists(build_dir):
                initial_dir = build_dir
        
        path = filedialog.askopenfilename(
            title="Выберите APK файл",
            initialdir=initial_dir if initial_dir else None,
            filetypes=[("All files", "*.*"), ("APK files", "*.apk")]
        )
        if path:
            self.apk_path.set(path)
            size_mb = os.path.getsize(path) / (1024 * 1024)
            self.apk_info_label.config(text=f"✅ Выбран: {os.path.basename(path)} ({size_mb:.1f} MB)")
            self.save_config()
    
    def get_server_url(self):
        url = self.server_url.get().strip()
        if not url.startswith("http"):
            url = "http://" + url
        return url.rstrip("/")
    
    def test_connection(self):
        self.set_status("🔌 Проверка подключения...", "#ffd700")
        
        def test_thread():
            try:
                response = requests.get(f"{self.get_server_url()}/health", timeout=5)
                if response.status_code == 200:
                    self.set_status("✅ Сервер доступен!", "#38ef7d")
                    self.save_config()
                    messagebox.showinfo("Успех", "Подключение к серверу успешно!")
                else:
                    self.set_status(f"❌ Ошибка: код {response.status_code}", "#f5576c")
            except requests.exceptions.ConnectionError:
                self.set_status("❌ Сервер недоступен", "#f5576c")
                messagebox.showerror("Ошибка", 
                    "Не удалось подключиться к серверу!\n\n"
                    "Проверьте:\n"
                    "1. Правильный ли адрес сервера?\n"
                    "2. Запущен ли сервер?\n"
                    "3. Открыт ли порт 3000?")
            except Exception as e:
                self.set_status(f"❌ Ошибка: {str(e)[:30]}", "#f5576c")
        
        threading.Thread(target=test_thread, daemon=True).start()
    
    def upload_apk(self):
        path = self.apk_path.get()
        if not path or not os.path.exists(path):
            messagebox.showerror("Ошибка", "Выберите APK файл!")
            return
        
        self.set_status("⏳ Загрузка APK...", "#ffd700")
        self.progress['value'] = 0
        
        def upload_thread():
            try:
                with open(path, 'rb') as f:
                    files = {'apk': (os.path.basename(path), f, 'application/vnd.android.package-archive')}
                    
                    response = requests.post(
                        f"{self.get_server_url()}/api/app/admin/upload",
                        files=files,
                        timeout=300
                    )
                
                self.progress['value'] = 100
                
                if response.status_code == 200:
                    data = response.json()
                    size_mb = data.get('size', 0) / (1024 * 1024)
                    self.set_status(f"✅ APK загружен! ({size_mb:.1f} MB)", "#38ef7d")
                    messagebox.showinfo("Успех", f"APK успешно загружен!\nРазмер: {size_mb:.1f} MB")
                else:
                    self.set_status("❌ Ошибка загрузки", "#f5576c")
                    messagebox.showerror("Ошибка", f"Ошибка загрузки: {response.text}")
                    
            except requests.exceptions.ConnectionError:
                self.set_status("❌ Сервер недоступен", "#f5576c")
                messagebox.showerror("Ошибка", "Сервер недоступен! Проверьте подключение.")
            except Exception as e:
                self.set_status(f"❌ Ошибка: {str(e)}", "#f5576c")
                messagebox.showerror("Ошибка", str(e))
        
        threading.Thread(target=upload_thread, daemon=True).start()
    
    def load_server_config(self):
        self.set_status("⏳ Загрузка конфигурации...", "#ffd700")
        
        def load_thread():
            try:
                response = requests.get(f"{self.get_server_url()}/api/app/admin/stats", timeout=10)
                
                if response.status_code == 200:
                    data = response.json()
                    self.version_code.set(str(data.get('versionCode', 1)))
                    self.version_name.set(data.get('currentVersion', '1.0.0'))
                    self.min_version.set(str(data.get('minVersionCode', 1)))
                    
                    # Set release notes
                    notes = data.get('releaseNotes', '')
                    self.notes_text.delete('1.0', tk.END)
                    self.notes_text.insert('1.0', notes)
                    
                    apk_status = "✅ Есть" if data.get('apkExists') else "❌ Нет"
                    size_mb = data.get('apkSize', 0) / (1024 * 1024)
                    
                    self.set_status(f"📱 v{data.get('currentVersion')} | APK на сервере: {apk_status} ({size_mb:.1f} MB)", "#38ef7d")
                else:
                    self.set_status("❌ Не удалось загрузить конфиг", "#f5576c")
                    
            except requests.exceptions.ConnectionError:
                self.set_status("❌ Сервер недоступен - проверьте подключение", "#f5576c")
            except Exception as e:
                self.set_status(f"❌ Ошибка: {str(e)[:40]}", "#f5576c")
        
        threading.Thread(target=load_thread, daemon=True).start()
    
    def save_version_config(self):
        self.set_status("⏳ Сохранение...", "#ffd700")
        
        def save_thread():
            try:
                data = {
                    'versionCode': int(self.version_code.get()),
                    'versionName': self.version_name.get(),
                    'minVersionCode': int(self.min_version.get()),
                    'releaseNotes': self.notes_text.get('1.0', tk.END).strip()
                }
                
                response = requests.post(
                    f"{self.get_server_url()}/api/app/admin/config",
                    json=data,
                    timeout=10
                )
                
                if response.status_code == 200:
                    self.set_status("✅ Настройки сохранены!", "#38ef7d")
                    messagebox.showinfo("Успех", "Настройки успешно сохранены!")
                else:
                    self.set_status("❌ Ошибка сохранения", "#f5576c")
                    messagebox.showerror("Ошибка", response.text)
                    
            except requests.exceptions.ConnectionError:
                self.set_status("❌ Сервер недоступен", "#f5576c")
                messagebox.showerror("Ошибка", "Сервер недоступен!")
            except Exception as e:
                self.set_status(f"❌ Ошибка: {str(e)}", "#f5576c")
                messagebox.showerror("Ошибка", str(e))
        
        threading.Thread(target=save_thread, daemon=True).start()
    
    def send_notification(self, force=False):
        type_text = "принудительное " if force else ""
        self.set_status(f"⏳ Отправка {type_text}уведомления...", "#ffd700")
        
        def notify_thread():
            try:
                response = requests.post(
                    f"{self.get_server_url()}/api/app/admin/notify-update",
                    json={'force': force},
                    timeout=10
                )
                
                if response.status_code == 200:
                    data = response.json()
                    count = data.get('notifiedUsers', 0)
                    version = data.get('version', '')
                    self.set_status(f"✅ Уведомление отправлено {count} пользователям!", "#38ef7d")
                    messagebox.showinfo("Успех", 
                        f"Уведомление о версии {version} отправлено!\n"
                        f"Получили: {count} пользователей")
                else:
                    self.set_status("❌ Ошибка отправки", "#f5576c")
                    messagebox.showerror("Ошибка", response.text)
                    
            except requests.exceptions.ConnectionError:
                self.set_status("❌ Сервер недоступен", "#f5576c")
                messagebox.showerror("Ошибка", "Сервер недоступен!")
            except Exception as e:
                self.set_status(f"❌ Ошибка: {str(e)}", "#f5576c")
                messagebox.showerror("Ошибка", str(e))
        
        threading.Thread(target=notify_thread, daemon=True).start()


def main():
    root = tk.Tk()
    
    # Set icon if exists
    try:
        root.iconbitmap("icon.ico")
    except:
        pass
    
    app = NellAdminApp(root)
    root.mainloop()


if __name__ == "__main__":
    main()

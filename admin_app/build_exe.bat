@echo off
echo ========================================
echo   NellChat Admin - Build EXE
echo ========================================
echo.

:: Check if Python is installed
python --version >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Python not found! Please install Python first.
    echo Download from: https://www.python.org/downloads/
    pause
    exit /b 1
)

echo [1/3] Installing dependencies...
pip install requests pyinstaller --quiet

echo [2/3] Building EXE file...
pyinstaller --onefile --windowed --name "NellChat Admin" --clean nell_admin.py

echo [3/3] Done!
echo.
echo ========================================
echo   EXE file created in: dist\NellChat Admin.exe
echo ========================================
echo.

:: Copy to desktop for easy access
if exist "dist\NellChat Admin.exe" (
    copy "dist\NellChat Admin.exe" "%USERPROFILE%\Desktop\" >nul 2>&1
    echo Copied to Desktop!
)

pause

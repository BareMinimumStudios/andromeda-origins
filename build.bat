@echo off
setlocal
cd /d "%~dp0"
python tools\package_source.py --check || exit /b 1
python tools\validate_resources.py || exit /b 1
call gradlew.bat check build --console=plain %*
if errorlevel 1 exit /b 1
python tools\package_source.py
exit /b %errorlevel%

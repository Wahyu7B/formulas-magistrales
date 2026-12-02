@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\Iniciar.ps1" -PedirAdmin
if errorlevel 1 pause

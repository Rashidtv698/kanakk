@echo off
setlocal
cd /d "%~dp0"
echo This copies a PRIVATE signing secret to your clipboard.
echo Paste it only into the Secret field in Rashidtv698/kanakk Actions secrets.
echo Never paste it in chat, a file, or a GitHub variable.
echo Name: KANAKK_SIGNING_BUNDLE
powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $p=Resolve-Path '.kanakk-private\kanakk.p12'; $pw=[IO.File]::ReadAllText((Resolve-Path '.kanakk-private\key.password')); $s=[Convert]::ToBase64String([IO.File]::ReadAllBytes($p)) + ':' + $pw; Set-Clipboard -Value $s; Start-Process 'https://github.com/Rashidtv698/kanakk/settings/secrets/actions/new'; Write-Host 'Copied. After saving the secret, return here.'; Read-Host 'Press Enter to clear the clipboard' | Out-Null; if ((Get-Clipboard -Raw).Trim() -eq $s) { Set-Clipboard -Value ' ' }"
if errorlevel 1 pause

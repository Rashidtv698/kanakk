@echo off
setlocal
cd /d "%~dp0"
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not exist ".kanakk-private\kanakk.p12" goto failed
if not exist ".kanakk-private\key.password" goto failed
set "CODE=%~1"
if not defined CODE set "CODE=10000"
echo %CODE%| findstr /r "^[0-9][0-9]*$" >nul || goto failed
call gradlew.bat --no-daemon -PkanakkVersionCode=%CODE% :app:testReleaseUnitTest :app:assembleRelease
if errorlevel 1 goto failed
set "TOOLS=%ANDROID_HOME%\build-tools\35.0.0"
set "APK=app\build\outputs\apk\release\app-release-unsigned.apk"
call "%TOOLS%\apksigner.bat" sign --ks ".kanakk-private\kanakk.p12" --ks-key-alias kanakk --ks-pass file:.kanakk-private\key.password --out app\build\signed.apk "%APK%"
if errorlevel 1 goto failed
call "%TOOLS%\apksigner.bat" verify --print-certs app\build\signed.apk > app\build\cert.txt
if errorlevel 1 goto failed
set /p PIN=<signing-cert.sha256
findstr /x /l /c:"Signer #1 certificate SHA-256 digest: %PIN%" app\build\cert.txt >nul || goto failed
"%TOOLS%\aapt.exe" dump badging app\build\signed.apk | findstr /C:"package: name='app.kanakk.personal' versionCode='%CODE%'" || goto failed
copy /Y app\build\signed.apk Kanakk.apk >nul || goto failed
echo Verified %CD%\Kanakk.apk
exit /b 0
:failed
echo Build or signature check failed. Do not generate another signing key.
pause
exit /b 1


@echo off
setlocal
cd /d "%~dp0"
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
call gradlew.bat --no-daemon "-Dorg.gradle.internal.instrumentation.agent=false" "-Dorg.gradle.jvmargs=-Xmx2048m" :app:testDebugUnitTest :app:assembleDebug
if errorlevel 1 goto failed
set "APK=app\build\outputs\apk\debug\app-debug.apk"
set "TOOLS=%ANDROID_HOME%\build-tools\35.0.0"
call "%TOOLS%\apksigner.bat" verify --verbose "%APK%"
if errorlevel 1 goto failed
"%TOOLS%\aapt.exe" dump badging "%APK%" | findstr /C:"package: name='app.kanakk.tracker'"
if errorlevel 1 goto failed
"%TOOLS%\aapt.exe" dump xmltree "%APK%" AndroidManifest.xml | findstr KanakkReceiver
if errorlevel 1 goto failed
copy /Y "%APK%" Kanakk.apk >nul
if errorlevel 1 goto failed
echo Verified %CD%\Kanakk.apk
explorer.exe /select,"%CD%\Kanakk.apk"
exit /b 0
:failed
echo Kanakk build failed. See the error above.
pause
exit /b 1

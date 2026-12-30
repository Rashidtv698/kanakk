@echo off
setlocal
cd /d "%~dp0"
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
set "PKG=app.kanakk.tracker.daily"
echo Connect only the phone with Kanakk Daily. Unlock it and authorize USB debugging.
echo Save any open entry and do not use Kanakk Daily during this copy.
pause
"%ADB%" get-state || goto failed
"%ADB%" shell run-as %PKG% ls databases/kanakk.db || goto failed
set "WORK=.kanakk-private\daily-%RANDOM%-%RANDOM%"
mkdir "%WORK%\snapshot" || goto failed
"%ADB%" shell am force-stop %PKG% || goto failed
"%ADB%" exec-out run-as %PKG% tar -cf - databases > "%WORK%\daily.tar"
if errorlevel 1 goto failed
tar.exe -xf "%WORK%\daily.tar" -C "%WORK%\snapshot" databases/kanakk.db || goto failed
for %%F in (kanakk.db-wal kanakk.db-journal) do (
    tar.exe -tf "%WORK%\daily.tar" | findstr /x /l "databases/%%F" >nul
    if not errorlevel 1 (
        tar.exe -xf "%WORK%\daily.tar" -C "%WORK%\snapshot" databases/%%F || goto failed
    )
)
tar.exe -a -cf "%WORK%\Kanakk-Daily.zip" -C "%WORK%\snapshot\databases" . || goto failed
"%ADB%" push "%WORK%\Kanakk-Daily.zip" "/sdcard/Download/Kanakk-Daily-%RANDOM%-%RANDOM%.zip" || goto failed
echo Open Kanakk Personal, Settings, Import Kanakk Daily, and select the new ZIP in Downloads.
echo Compare totals before removing any old data. Keep the private backup safe.
echo The ZIP contains private expense records. Delete the phone copy after verification.
pause
exit /b 0
:failed
echo Could not copy the database. The original app has not been uninstalled or cleared.
pause
exit /b 1

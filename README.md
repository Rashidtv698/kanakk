# Kanakk

Offline Android expense tracker. See plan.md for the roadmap. The first milestone covers manual entry, editing, deletion, monthly history, categories and appearance. Insights currently shows monthly category totals and shares. No sample purchases are inserted.

## Main app and home screen widget

On Windows, double-click Build-Kanakk.bat with internet access. The script runs the unit tests and builds the original app module. It checks the debug signature, package name and widget receiver before copying the result to Kanakk.apk in this directory. It requires SDK Build Tools 35.0.0. The preview APK is separate.

After installation, launch Kanakk once. Hold an empty part of the Android home screen and choose Widgets, then Kanakk. Place the 4 × 4 widget. Tap Tea once, check that the monthly total rises by ₹10 and verify one Food entry in History. Try a rapid double tap. Then choose Shopping, enter an amount, cancel, and confirm the total stays unchanged. Save a second entry, edit it, then delete it in the app and check the widget total. In Settings, edit a button or hold and drag it to change the order.

## Build

Open this directory in Android Studio with JDK 17 and Android SDK 35. The first Gradle sync requires internet access to Google Maven, Maven Central and the Gradle Plugin Portal. The provisional minimum is Android 8.0 (API 26).

Run from PowerShell with JAVA_HOME pointing to JDK 17 and the Android SDK configured.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
.\gradlew.bat connectedDebugAndroidTest
```

The second command needs an authorized phone or running emulator. The Room test uses its own database. It checks close and reopen, edit, deletion and moving a record across the year boundary.

## Phase 1 phone check

Use fictional expenses in a fresh debug installation. In airplane mode, enter ₹10 and ₹20. Force stop and reopen the app. Verify ₹30 on Home and in History. Change ₹20 to ₹25, remove ₹10 and verify ₹25. Backdate the remaining expense to the previous month and check both months. Try a custom category and restart after selecting Dark.

Check this on the intended phone before using real data. Debug builds are for testing. Clearing app data or uninstalling removes local records.


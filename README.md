# Kanakk Personal

Kanakk is an offline Android expense tracker with a customizable home screen widget. The supported installation is **Kanakk Personal** (`app.kanakk.personal`). Download the latest successful **Kanakk.apk** from [Kanakk Android](https://github.com/Rashidtv698/kanakk/actions/workflows/kanakk.yml). Sign in to GitHub if prompted.

## Updating

Install each newer Kanakk Personal APK over the previous one. If Android refuses an update, stop and check the certificate and version code. Never uninstall the app or clear its storage to work around a signing error. There is no cloud copy of expenses.

The earlier Kanakk and Kanakk Daily tests used ephemeral debug certificates. They can stay installed during the one-time move. Their data is separate.

## Move from Kanakk Daily once

1. Keep Kanakk Daily installed. Save any open expense and close the form. Install Kanakk Personal and open it once.
2. Connect only the phone that contains Kanakk Daily to your Windows laptop. Enable USB debugging for the transfer and authorize your laptop.
3. Double-click `Transfer-Daily.bat` in your local project. It closes the old debug app, copies its database and transaction journal to a new private folder, then places a ZIP in the phone’s Downloads. Leave the old app closed while copying. The script requires Android SDK Platform Tools, Windows tar and a device that allows run-as for this debug build.
4. In Kanakk Personal open **Settings → Import Kanakk Daily** and choose the newly created ZIP. Check the imported count and compare monthly totals, notes and dates with Kanakk Daily. Reimporting skips rows already copied. Changes made to previously imported expenses in the old app are not synchronized.
5. Recreate your widget and appearance settings in Kanakk Personal. Remove the temporary ZIP from Downloads after checking the data, and disable USB debugging if you enabled it for this step. Keep backups private. The old database is untouched.

## Release signing

The `kanakk-build` branch runs unit tests and builds the release APK. Its version code is 10000 plus the GitHub workflow run number. Keep this workflow and its counter intact. If replacing the workflow, increase the base above the last published version. The package ID, public certificate fingerprint in `signing-cert.sha256`, and Room database name are permanent. Supply migrations before changing the Room schema.

The original laptop contains the private keystore and its password in the ignored `.kanakk-private` folder. Back up both `kanakk.p12` and `key.password` together in encrypted offline storage. Never publish them, paste them into chat or send them in a message. GitHub does not return saved secret values. A new key cannot replace a lost key on existing installations.

To configure GitHub Actions once, run `Setup-Signing.bat` on the original laptop. Save its clipboard value as the repository **Actions secret** `KANAKK_SIGNING_BUNDLE`. Return to the window and press Enter to clear the clipboard. Clear any clipboard history containing the value. Rerun the failed job after setup. The workflow checks the signature, certificate, package name, version and widget registration before publishing. Restrict write access and review workflow changes carefully.

For local signing on the original laptop run `Build-Kanakk.bat VERSION_CODE` with the intended numeric version code. Use GitHub builds for normal updates to keep the version sequence consistent. Android Studio debug builds have a separate package ID. Development requires JDK 17, Android SDK 35 and Build Tools 35.0.0. Run `gradlew.bat testReleaseUnitTest` for unit tests and `gradlew.bat connectedDebugAndroidTest` on a test device for Room tests.

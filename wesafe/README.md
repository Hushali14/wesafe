# WeSafe Android app (rebuild)

Companion app for the WeSafe ESP32-S3 band (`firmware/firmware.ino`). This is a **rewrite** from the
repo's documentation and the firmware's BLE/HTTP protocol. It is not the original app's code.

## What it does

1. Runs in the background and connects over Bluetooth LE to the board named `WeSafe_ESP32`.
2. When the board sends **panic** (`"1"` on the panic characteristic):
   - texts your contacts a Google Maps link (then a second SMS if a more exact fix arrives),
   - starts a private local WiFi hotspot and writes its name + password to the board over BLE,
   - runs a photo server on **port 8080** (`POST /upload`, raw JPEG, `X-Filename` header),
   - saves every photo and uploads it to Google Drive (if you set up the Drive script).
3. When the board sends **all clear** (`"0"`), it shuts the hotspot and photo server down.

Photos are saved in `Android/data/com.bhanu.wesafe/files/emergency_images/` and moved into
`uploaded/` there once they are on Drive. File names get the emergency's start time as a prefix,
because the board restarts at `burst_0001.jpg` for every emergency.

## Get the APK (pick one)

**A. GitHub builds it for you (no installs).**
Copy the `wesafe/` folder and `.github/` folder from this zip into the root of your repo, commit, push.
Open the repo on GitHub, go to **Actions > Build WeSafe APK > latest run > Artifacts > wesafe-debug-apk**.
You can also start it by hand with **Run workflow**.

**B. Android Studio.** Open the `wesafe` folder, wait for the Gradle sync, then
**Build > Build APK(s)**. The file appears at `app/build/outputs/apk/debug/app-debug.apk`.

**C. Command line** (JDK 17 + Android SDK installed): `./gradlew assembleDebug`

Install by copying `app-debug.apk` to the phone and opening it (allow "install unknown apps"),
or with `adb install app-debug.apk`.

> This code was written without being compiled (the build environment had no Android SDK).
> If the build prints errors, send them to me and I will fix them.

## First-time setup on the phone

1. Open the app, enter 1-3 phone numbers (with country code, e.g. `+91...`), tap **Save settings**.
2. Tap **Send test SMS** to confirm SMS works.
3. Tap **Start protection** and allow every permission it asks for
   (Bluetooth, location, SMS, nearby devices, notifications).
4. Tap **Battery settings** and set WeSafe to *Unrestricted / Don't optimize*,
   otherwise Android may kill it in the background.
5. Keep Bluetooth and Location switched on. Turn off your normal mobile hotspot
   (it blocks the local hotspot).
6. Power the band. The app should say "Connected to WeSafe_ESP32 - protected".

## Google Drive upload (optional)

1. Create a Drive folder and copy its ID from the URL.
2. Go to script.google.com, make a new project, paste `apps_script/Code.gs`, set `FOLDER_ID`.
3. **Deploy > New deployment > Web app**, execute as *Me*, access *Anyone*. Copy the URL ending in `/exec`.
4. Paste it into the app's Drive field and tap **Save settings**. (Opening the URL in a browser should show
   `"WeSafe receiver is deployed"`.)

Without a URL the photos simply stay on the phone.

## Testing

1. Test the band first: with `wesafe_kws_test` or the Serial Monitor, confirm the band boots and advertises.
2. Press the band's button (short press = panic).
3. The app should show: PANIC received > SMS sent > Hotspot ready > WiFi details sent to band.
4. Watch the board's serial output: it should print the WiFi connection and `[BURST] Sent burst_0001.jpg -> HTTP 200`.
5. Hold the button 3 s to cancel. The app should show "All clear".

## Known limits

- **Hotspot security:** some Android 13+ phones create the local hotspot with WPA3-only security.
  If the board's serial log keeps saying `[WIFI] Connection failed` while the app shows the hotspot as ready,
  try another phone, or tell me and we can look at the board's WiFi settings.
- Needs **Android 8.0+** (local hotspot), Bluetooth LE, and a SIM for SMS.
- After a phone reboot, open the app once and tap Start protection (Android does not allow this service
  to start itself at boot).
- Emergency alerts depend on the phone having signal. Test everything before relying on it.
- The debug APK is signed with a debug key. That is fine for personal use.

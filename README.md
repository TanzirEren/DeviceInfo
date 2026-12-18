# Device info  (`android.device.info.app`)

A beautiful, animated Android app that shows everything about your phone.
Pure **Java + XML**, no third-party libraries. Built and signed by **GitHub Actions**.

## What is inside
- Animated splash, glass/aurora UI, floating bottom nav, ring-progress dashboard
- 14 info categories (device, system, CPU, GPU, memory, storage, battery, display, cameras, network, sensors, security, hardware features, apps) with search
- **5 power features**: Live Monitor, Battery Doctor, Storage Analyzer, Sensor Lab (level, compass, light, proximity), Network & Speed Test
- Quick tools: flashlight, screen/dead-pixel test, app manager, share / copy full report
- Editable dummy profile (white card + aurora card) saved on the device
- **Pixy**, an always-smiling buddy that runs around, reacts to your tag, time of day and usage time, and chats
- Animated, rounded permission gate on the launch screens (Allow / Exit, same behaviour as the Foper gate)

## Build + sign on GitHub
1. Create a keystore once (on your computer):
   ```
   keytool -genkeypair -v -keystore release.keystore -alias deviceinfo -keyalg RSA -keysize 2048 -validity 10000
   base64 -w0 release.keystore > keystore.b64      # macOS: base64 -i release.keystore -o keystore.b64
   ```
2. In your GitHub repo open **Settings > Secrets and variables > Actions > New repository secret** and add:

   | Secret | Value |
   |---|---|
   | `KEYSTORE_BASE64` | contents of `keystore.b64` |
   | `KEYSTORE_PASSWORD` | the keystore password |
   | `KEY_ALIAS` | `deviceinfo` (your alias) |
   | `KEY_PASSWORD` | the key password |

3. Push this folder to GitHub (branch `main`). The workflow `.github/workflows/build.yml` runs, signs the release APK and uploads
   **Device-info-release-apk** (and a debug APK) under *Actions > the run > Artifacts*.
4. Push a tag like `v1.0` to also publish the signed APK as a GitHub Release.

Without the secrets the release APK is signed with the debug key so it still installs. Never commit your keystore.

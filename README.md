# CapKarr

A file manager for Android VR headsets (Meta Quest and others). It runs as a 2D panel and uses **Shizuku** to reach places normal apps can't.

- Browse, copy, cut, paste, rename, delete and create folders
- Opens the locked folders `Android/data` and `Android/obb` through Shizuku. You can use it to manage game saves, mods and OBB files.
- Installs APKs with one tap. With Shizuku connected, the install is silent and no headset prompts appear.
- Large touch targets, a ⋮ menu on every row (long-press is awkward with controllers), and a landscape panel size of 1280×800
- Quick links to Download, Oculus (screenshots and recordings), Movies, Pictures and more
- **Auto-updater:** checks this repo's GitHub Releases at launch and installs new versions itself
- Built entirely by **GitHub Actions**. You don't need Android Studio.

## Setup (all in the GitHub website)

1. **Create a repo** named `CapKarr`, then upload every file in this folder, keeping the folder structure.
   *The `.github/workflows` folder is hidden on some computers. If it doesn't upload, use **Add file → Create new file**, type `.github/workflows/build.yml` as the name and paste the contents in. Do the same for `create-signing-key.yml`.*
2. **Make the signing key (once):** go to **Actions → "Create signing key (run once)" → Run workflow**. When it finishes, download the `signing-key` artifact and unzip it.
3. **Add two secrets:** go to **Settings → Secrets and variables → Actions → New repository secret** and add:
   - `KEYSTORE_BASE64`: paste the contents of `keystore_base64.txt`
   - `KEYSTORE_PASSWORD`: paste the contents of `password.txt`

   Then delete the artifact from the run page, and keep a private backup of those two files. If you lose the key, existing installs can't auto-update.
4. **Build:** go to **Actions → "Build & Release" → Run workflow**. Every push to `main` after this also builds automatically. A finished build appears under **Releases** as `CapKarr-v1.0.N.apk`.

The updater reads the repo name from the GitHub build. A fork or rename updates from wherever it's built.

## Install on a Quest

1. Turn on Developer Mode for the headset in the Meta Horizon phone app.
2. **First install only:** sideload the APK with SideQuest, or run `adb install CapKarr-v1.0.N.apk`. After that, CapKarr updates itself.
3. Find it under **Library → Unknown Sources**.

## Set up Shizuku on a Quest

1. Install Shizuku. It's on GitHub as `RikkaApps/Shizuku` and also on Google Play.
2. Connect the headset to a PC with USB and run:
   ```
   adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
   ```
   (Newer Shizuku versions show the exact command in the app under "Start via ADB".)
3. Open CapKarr and tap the **Shizuku** card. Allow access when asked. The card turns green.

Shizuku stops when the headset reboots. Run step 2 again after a reboot.

With Shizuku connected, CapKarr can also grant itself all-files access. Tap **Grant access** in the banner and no settings screen is needed.

## How versions work

| Thing | Value |
|---|---|
| Version name | `1.0.<workflow run number>` |
| Release tag | `v1.0.<run number>` |
| Update check | `GET api.github.com/repos/<owner>/<repo>/releases/latest` |
| Newer if | the tag's last number is greater than the installed build's number |

## Project layout

```
.github/workflows/build.yml               build APK, publish release
.github/workflows/create-signing-key.yml  one-time key generator
app/src/main/aidl/.../IFileService.aidl   privileged file API
app/src/main/java/com/capkarr/filemanager/
  MainActivity.kt                         permissions, opening files
  shizuku/ShizukuManager.kt               Shizuku connection and state
  shizuku/FileService.kt                  runs inside Shizuku (shell user)
  files/FileRepository.kt                 picks Shizuku or normal file I/O
  update/GitHubUpdater.kt                 release check and download
  update/ApkInstaller.kt                  silent install via Shizuku, or the system installer
  ui/                                     Jetpack Compose UI
```

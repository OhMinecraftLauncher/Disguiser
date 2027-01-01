# Disguiser

A tool for **on-device generation, signing, and installation** of disguised apps on Android devices.

---

<div align="center"><a href="README.md">简体中文</a></div>

---

---

## AI Participation Statement

Large language models were used during the development of this project to assist in generating some content.

**Core statement**: Approximately 99% of the code/documentation was directly output or drafted by AI; the human developer was responsible for requirement definition, architectural decisions, review, testing, acceptance, and release.

### Work Done by Humans
- Product definition and architectural decisions
- Line-by-line review and correction of AI-generated content
- Compilation, testing, and real-device verification
- Final acceptance and release

### Known Limitations
- AI-generated content may not be human-readable or conform to human project writing/build conventions (e.g., no solution files)
- AI-generated content may have uncovered edge cases; please rely on actual testing before use.
- This project does not guarantee that AI output code is inherently compliant in terms of security or regulatory requirements; critical logic has been manually reviewed.

---

## Features

- **Home**: Displays the current number of disguised apps, signing status, built-in mini-games, and workflow.
- **Manage**: The right side of each list card has "Install" and a more menu (launch, uninstall app, share APK, export template, delete record). Uninstall/install prefers privileged channels, in order: Shizuku → Dhizuku → Root → system installer.
- **Add/Edit**:
  - App name, package name, version name, version code
  - "Get from installed apps": Select an installed app to automatically fill in the name, package name, version, and icon (all still individually editable afterward)
  - Top "Import Template" (add mode only): Read an exported `.disguiser.json` to fill in the name, package name, version, icon, and launch behavior all at once; still editable afterward
  - Icon: default icon / custom image; can disable "Show icon on home screen", in which case there is no launcher entry after installation and it can only be launched via an Activity entry
  - Launch behavior:
    - No action (blank screen stays in foreground)
    - Open another Activity (target package name, Activity class name, Intent Action, Data URI)
    - Launch mini-game (default): Tetris / 2048 / Snake / Minesweeper
  - After tapping "Generate and Install", the manifest is rewritten on-device (including removing the launcher intent-filter), the icon is replaced, configuration is written, the zip is rebuilt, APK v2 signing is performed, and then the system installer is invoked.
  - Before installation, an app with the same package name is detected: uninstallation is required only when the installed app's signature differs from the current signing key (silent uninstall via privileged channel, otherwise system uninstaller), and installation automatically continues after uninstallation; if signatures match, it directly overwrites/upgrades.
- **Settings**:
  - Language: Follow system / Simplified Chinese / English (instant switch)
  - Signing: Randomly generate an RSA 2048 self-signed certificate on-device, or import a PKCS#12 / JKS / BKS keystore; supports export as .p12 and key removal.
  - Install and uninstall methods: Shizuku / Dhizuku / Root three toggles (all enabled by default), showing each status and allowing direct authorization; if none are available, fall back to the system installer.
    - Shizuku: Run `pm install/uninstall` as shell (APK is passed to `pm -S` via stdin).
    - Dhizuku: Install/uninstall via `PackageInstaller` sessions inside the device-owner process through UserService (hand-written Binder interface `IPrivService`, no AIDL code generation), referencing OwnDroid's AppInstaller.
    - Root: `su -c pm ...`.

## Disguised App Runtime Behavior

- The launcher entry `MainActivity` reads the built-in `assets/disguise_config.json`:
  - `game`: Immediately enters `GameActivity`, full-screen immersive, keeps screen on, requires double back press to exit (to avoid accidental exits).
  - `activity`: Forwards the Intent to the target component and then finishes; falls back to a blank page on failure.
  - `none`: Pure black blank page and keeps the screen on.
- All games are drawn on a single Canvas (including on-screen buttons/swipe gestures), require no additional dependencies, and the entire template APK is about 33 KB.

## Project Structure

```
app/        Disguiser itself (framework UI; depends only on Shizuku API and Dhizuku API for privileged install/uninstall)
  engine/   Axml (binary manifest editing), Arsc (resource table package name), ZipBuilder, ApkSigner (v2), CertFactory (X.509 self-signed), ApkAssembler
  store/    Disguised app list, signing keystore, Chinese/English string tables
  ui/       Home / Manage / Settings / Editor / App Picker / Installer ContentProvider
  util/     Icon rendering, packaging flow, installer invocation
template/   Template app embedded as assets/disguise_template.apk (entry forwarding + 4 mini-games)
tools/      Desktop verification tools (use apksigner / aapt2 / zipalign to verify on-device engine output)
```

## Build

```
./gradlew :app:assembleRelease
```

Dependencies: JDK 21+ (Dhizuku-API 2.9.0 is compiled with Java 21), Android SDK (platform android-36, build-tools 36.0.0), Gradle 8.10.2 (wrapper included), AGP 8.7.3.

## License

[MIT LISENSE](LICENSE)
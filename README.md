# App Safe 🛡️

**App Safe** is a modern, privacy-focused Android application locker and system gatekeeper built with **Jetpack Compose**, **Clean Architecture**, and **SQLCipher AES-256 encryption**.

It allows users to lock or block applications, protect against unauthorized uninstallation, mask Task Switcher (Recents) previews, and enforce security policies with hardware-backed key management.

---

## ✨ Features

- 🔐 **App Lock Engine**: Lock individual applications (Gmail, Photos, Banking, WhatsApp) using a Master Password, Common App PIN, or dedicated per-app PINs.
- ⛔ **App Block Controls**: Block sensitive applications or package installers (Play Store & APK installers) from running. Supports manual package blocking.
- 🙈 **Recents Privacy Shield**: Eliminates task snapshot peeking in Android's Task Switcher (Recents/Overview) using real-time `FLAG_SECURE` window overlays.
- 🛡️ **Anti-Tamper & Settings Protection**: Intercepts unauthorized attempts to force-stop or uninstall App Safe via Android Settings, requiring Master PIN verification.
- 🔒 **Device Admin Protection**: Optional Device Administrator integration to block unauthorized uninstallation.
- ⚡ **Direct Boot Awareness**: Built using device-protected storage to maintain protection immediately after device reboot (`LOCKED_BOOT_COMPLETED`).
- 👆 **Biometric & Face Unlock**: Native integration with Android `BiometricPrompt` for fingerprint and face unlock.
- 🎨 **Material 3 Design**: Fully responsive UI supporting System Default, Light, Dark, and Pitch Black (OLED) themes with rounded pill controls and custom vector animations.

---

## 🏗️ Architecture & Technology Stack

- **Language**: 100% Kotlin
- **UI Toolkit**: Jetpack Compose (Material 3)
- **Architecture Pattern**: MVVM + Clean Architecture (Data, Domain, UI)
- **Asynchronous Flow**: Kotlin Coroutines & `StateFlow`
- **Database**: Room Database with **SQLCipher** (AES-256 GCM encryption)
- **Dependency Injection**: Hilt / Dagger
- **Security Primitives**:
  - Android Keystore System for hardware-backed master key wrapping
  - EncryptedSharedPreferences (AES-256 SIV & GCM)
  - PBKDF2 credential hashing with HmacSHA256 & 16-byte random salts
- **Detection Engine**:
  - Primary: `AccessibilityService` for instant window state & focus change interception
  - Fallback: Foreground Monitoring Service with `UsageStatsManager` polling

---

## 🔐 Security & Privacy Model

1. **Zero Raw Credentials Storage**: Passwords and PINs are never stored in plain text. All credentials undergo PBKDF2 key derivation with random salts.
2. **Database Security**: The underlying Room SQLite database is encrypted on disk via SQLCipher using a 256-bit passphrase generated securely in hardware-backed storage.
3. **Task Snapshot Redaction**: When Recents Privacy Shield is enabled, a transparent `TYPE_APPLICATION_OVERLAY` view with `FLAG_SECURE` is attached during locked app usage. This signals Android's `SurfaceFlinger` to redact (black out) all task thumbnail snapshots automatically.
4. **Volatile Session Eviction**: Unlocked app sessions in RAM are instantly wiped upon package switch, device screen-off, or when the relock timer expires.

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio**: Ladybug (2024.2+) or newer
- **JDK**: Version 17
- **Minimum SDK**: API 26 (Android 8.0 Oreo)
- **Target SDK**: API 35 (Android 15)

### Build Instructions

1. **Clone the Repository**:
   ```bash
   git clone https://github.com/vishnu-v-m/AppSafe.git
   cd AppSafe
   ```

2. **Build the APK**:
   ```bash
   ./gradlew assembleDebug
   ```

3. **Install onto Connected Device**:
   ```bash
   ./gradlew installDebug
   ```

---

## 👤 Author & Support

- **Developer**: Vishnu Vijay
- **GitHub**: [vishnu-v-m](https://github.com/vishnu-v-m/)
- **Repository**: [https://github.com/vishnu-v-m/AppSafe](https://github.com/vishnu-v-m/AppSafe)

---

## 📜 License

```
Copyright (c) 2026 DailySoft / Vishnu Vijay

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

# MS PDF TOOLBOX PRO

A production-grade, offline-first Android PDF toolbox developed by **MUSTAKIM**, styled with a **Burgundy Red + Luxury Gold** theme across both **Dark Mode** and **Light Mode**.

## Application Information

| Field | Value |
| :--- | :--- |
| **Application Name** | MS PDF TOOLBOX PRO |
| **Package Name (`applicationId`)** | `com.mustakim.mspdftoolboxpro` |
| **Namespace** | `com.example` |
| **Version Name** | `1.0.0` |
| **Version Code** | `1` |
| **Developer** | MUSTAKIM |
| **Min SDK** | API 24 (Android 7.0) |
| **Target / Compile SDK** | API 37 |

## Features

- **Approved Luxury UI:** Burgundy Red + Luxury Gold glassmorphic aesthetic, Dark Mode, Light Mode, and System Default theme.
- **Multilingual Support:** English (`en`), Bengali (`bn`), and Hindi (`hi`) with bundled Poppins, Noto Sans Bengali, and Noto Sans Devanagari fonts.
- **PDF Optimization & Resize:** Compress PDF (with honest KB/MB target reporting and quality/resolution/grayscale controls), Resize PDF pages (A3/A4/A5/Letter/Legal/Custom, portrait/landscape).
- **PDF Organization:** Merge, Split, Extract, Delete, Reorder, Duplicate, Rotate, Crop, Insert Blank Pages, Reverse Order, and interactive PDF Viewer.
- **PDF Conversion:** Image to PDF (JPG/PNG/WebP), PDF to Image (JPG/PNG/WebP), Text to PDF, HTML to PDF, PDF to TXT, Extract Images. *(Full-fidelity Office DOCX/XLSX/PPTX round-trip requires external server-side engines.)*
- **Editing, Security & Annotations:** Add Text, Freehand Signature / Image Overlay, Watermark, Header / Footer, Page Numbers, Redaction, Metadata Inspector/Editor, 128-bit Password Protect & Unlock, Repair PDF.
- **Scanner & OCR:** CameraX document scanner with filters, Passport Photo ×8 A4 sheet, ID Card A4 PDF layout, and on-device ML Kit OCR (Latin + Devanagari; cursive Bengali accuracy notes shown clearly in-app).
- **Storage & History:** Offline-first Room database (recent, favourites, recycle bin, operation history), DataStore preferences, Storage Access Framework (SAF) / Photo Picker compliance, `FileProvider` sharing, and `PrintManager` printing.
- **Optional Google Cloud Backup:** Google Sign-In via Jetpack Credential Manager + Cloud Firestore metadata sync (zero unconsented uploads; offline PDF tools never require sign-in or internet).

## Technology Stack

- **Language:** Kotlin `2.4.21`
- **UI:** Jetpack Compose (BOM `2026.06.01`) + Material 3
- **Architecture:** MVVM + Coroutines / StateFlow
- **Build System:** Gradle Kotlin DSL (`9.3.1`), AGP `9.1.1`, KSP `2.3.14`
- **Local Storage:** Room `2.7.0`, DataStore Preferences `1.1.7`
- **PDF & Imaging:** `pdfbox-android` `2.0.27.0`, Android `PdfRenderer`, Coil `2.7.0`, CameraX `1.5.0`, ML Kit Text Recognition `16.0.1`
- **Background Jobs:** WorkManager `2.10.1`
- **Optional Cloud:** Firebase BOM `35.1.0` (Firestore + Auth), Credential Manager `1.5.0`

## Project Structure

```text
MS_PDF_TOOLBOX_PRO/
├── .github/
│   └── workflows/
│       └── android-build.yml       # Automated CI test, APK/AAB build & artifact upload
├── app/
│   ├── build.gradle.kts            # App module config, dependencies & signingConfigs
│   ├── google-services.json.template
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt
│       │   │   ├── core/           # backup, database, i18n, model, pdf, storage, MainViewModel
│       │   │   ├── feature/        # home, files, history, settings, tools, viewer
│       │   │   └── ui/             # components & Burgundy/Gold theme
│       │   └── res/                # drawables, bundled fonts, mipmaps, values, xml
│       └── test/                   # Unit & Robolectric tests
├── gradle/
│   ├── libs.versions.toml          # Version Catalog
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── firebase.json
├── firebase-blueprint.json
├── firestore.rules
├── firestore.test.js
├── .env.example
├── .gitignore
└── README.md
```

## Requirements

- **Android Studio:** Latest stable Android Studio (Narwhal / Meerkat or newer supporting AGP `9.1.1`)
- **JDK:** OpenJDK **21** (Temurin recommended)
- **Gradle:** `9.3.1` (provided via Gradle Wrapper)
- **Android SDK:** Compile SDK `37` (or installed SDK matching `app/build.gradle.kts`)

## Local Build & APK Generation

1. Clone the repository or extract the project archive:
   ```bash
   git clone <YOUR_REPO_URL>
   cd MS-PDF-TOOLBOX-PRO
   ```
2. *(Optional for Cloud Backup)* Copy `app/google-services.json.template` to `app/google-services.json` and fill in your Firebase project values. Offline PDF features build and run even without `google-services.json` (`googleServices.missing.passthrough=true`).
3. Ensure a local `debug.keystore` exists (Android Studio generates one automatically, or generate one with):
   ```bash
   keytool -genkeypair -v -keystore debug.keystore \
     -storepass android -alias androiddebugkey -keypass android \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -dname "CN=Android Debug,O=Android,C=US"
   ```
4. Run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
5. Build the installable Debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
6. Locate the APK at:
   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

> **Windows users:** This Linux container includes the executable `gradlew` script and `gradle/wrapper/gradle-wrapper.jar`. When opening the project in Android Studio on Windows, you can run `gradle wrapper` once (or use Android Studio's Gradle panel) to generate `gradlew.bat`.

## GitHub Actions Automated APK Build

The workflow at `.github/workflows/android-build.yml` runs automatically on:
- Every push to `main`
- Every pull request targeting `main`
- Manual trigger (**Actions → MS PDF TOOLBOX PRO - Android Build → Run workflow**)

### Downloadable Artifacts Produced

| Artifact Name | Contents | Retention |
| :--- | :--- | :--- |
| `MS_PDF_TOOLBOX_PRO_DEBUG_APK` | Verified `MS_PDF_TOOLBOX_PRO_v1.0.0.apk` | 30 days |
| `MS_PDF_TOOLBOX_PRO_REPORTS_AND_LOGS` | `BUILD_REPORT.txt`, JUnit/test reports, Gradle logs | 30 days |
| `MS_PDF_TOOLBOX_PRO_RELEASE_APK` *(optional)* | Signed Release APK (when secrets are set) | 30 days |
| `MS_PDF_TOOLBOX_PRO_RELEASE_AAB` *(optional)* | Signed Release AAB (manual dispatch with `build_aab: true`) | 30 days |

## Firebase Configuration (GitHub Secrets)

Never commit `app/google-services.json`, `.env`, or keystores to GitHub. To enable Firebase Google Sign-In & Cloud Backup in CI:

1. Encode your local `app/google-services.json` to Base64:
   ```bash
   base64 -w 0 app/google-services.json
   ```
2. Add it in GitHub: **Settings → Secrets and variables → Actions → New repository secret**:
   - Name: `GOOGLE_SERVICES_JSON_BASE64`
   - Value: *(paste Base64 string)*
3. Register your APK signing certificate **SHA-1** and **SHA-256** fingerprints in the Firebase Console under **Project Settings → Your Android App (`com.mustakim.mspdftoolboxpro`)**.
4. Deploy Firestore rules (`firestore.rules`) to your Firebase project's named database (`ai-studio-android-mspdftoo-88b77930-083d-42ec-ac34-3b9387ad6667`).

## Release Signing (Optional GitHub Secrets)

To build signed Release APKs/AABs automatically in GitHub Actions, configure these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret Name | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` upload keystore (`base64 -w 0 my-upload-key.jks`) |
| `KEYSTORE_PASSWORD` | Password for the keystore |
| `KEY_ALIAS` | Key alias (note: `app/build.gradle.kts` uses `keyAlias = "upload"`) |
| `KEY_PASSWORD` | Password for the signing key |

If these secrets are not set, the workflow still builds, verifies, and uploads the **Debug APK** and reports that Release signing is pending.

## Installing the APK on Android

1. Download `MS_PDF_TOOLBOX_PRO_DEBUG_APK` from the GitHub Actions run summary and unzip it to obtain `MS_PDF_TOOLBOX_PRO_v1.0.0.apk`.
2. Transfer the `.apk` to your Android device (Android 7.0 / API 24 or higher).
3. Open the file from your device's file manager, allow **Install unknown apps** for that app when prompted, and tap **Install**.

---

**Developed by MUSTAKIM** — `MS PDF TOOLBOX PRO v1.0.0`

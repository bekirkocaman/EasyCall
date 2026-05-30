# EasyCall - Elderly-Friendly WhatsApp Video Call Launcher

An Android application designed for elderly users that displays contacts with **large photos** and enables **WhatsApp video calls** with a simple double-tap. Includes a web-based **Contact Manager Dashboard** for remote management via ADB.

## ✨ Features

### Android App
- **Large contact photos** filling the screen for easy recognition
- **Double-tap to call** — tap a contact photo twice to initiate a WhatsApp video call
- **Auto-load phone contacts** — automatically displays contacts that have photos in the phone's address book
- **Manual contacts** — supports pre-configured contacts with custom drawable images
- **Custom sort order** — contacts can be reordered from the web dashboard
- **Boot auto-start** — the app launches automatically when the phone starts up
- **Accessibility service** — uses Android's accessibility API to automatically tap the video call button in WhatsApp

### Web Contact Manager (Desktop)
- **View all contacts** — see both manually added and phone-stored contacts
- **Add / Edit / Delete** manual contacts with photo upload
- **Reorder contacts** — move contacts up/down to set display order on the phone
- **Edit phone contacts** — update name and phone number of contacts stored on the device
- **Delete phone contacts** — remove contacts from the phone's address book via ADB
- **Deploy to app** — one-click deployment that updates `MainActivity.kt` with the latest contact list
- **Phone contact photos** — pulls and displays contact photos from the connected Android device

## 📁 Project Structure

```
├── app/                          # Android application
│   └── src/main/
│       ├── java/.../
│       │   ├── MainActivity.kt             # Main screen with contact grid
│       │   ├── WhatsAppVideoCallService.kt # Accessibility service for auto-clicking video call
│       │   ├── BootReceiver.kt             # Auto-start on device boot
│       │   └── ManageContactsActivity.kt   # On-device contact management
│       ├── res/
│       │   ├── layout/                     # XML layouts
│       │   ├── drawable/                   # Contact photo resources
│       │   └── xml/                        # Accessibility service config
│       └── AndroidManifest.xml
├── contact-manager/              # Node.js web dashboard
│   ├── server.js                 # HTTP server with ADB integration
│   └── index.html                # Dashboard UI
├── build.gradle
├── settings.gradle
└── gradle/
```

## 🚀 Getting Started

### Prerequisites
- **Android Studio** (for building and deploying the app)
- **Node.js** (v16+ for the contact manager dashboard)
- **ADB** (Android Debug Bridge — included with Android Studio)
- An Android device with **USB debugging** enabled

### 1. Build the Android App
1. Open the project in Android Studio
2. Connect your Android device via USB
3. Click **Run** (▶️) to build and install the app
4. Grant the required permissions:
   - **Contacts** — to read phone contacts with photos
   - **Accessibility Service** — to auto-click the WhatsApp video call button

### 2. Run the Contact Manager Dashboard
```bash
cd contact-manager
node server.js
```
Open your browser and go to: **http://localhost:3000**

### 3. Managing Contacts
- **Add a manual contact**: Enter a name, phone number, and upload a photo in the dashboard
- **Reorder contacts**: Use the ↑/↓ buttons to change the display order
- **Deploy changes**: Click "Deploy to App" to update `MainActivity.kt`, then rebuild in Android Studio
- **Phone contacts**: View and manage contacts stored on the connected Android device

## 🔧 How It Works

1. **Contact Display**: The app shows contacts as large, full-width photos with names below — optimized for elderly users with limited vision
2. **Double-Tap Calling**: When a user double-taps a contact, the app opens WhatsApp with that contact and the accessibility service automatically initiates a video call
3. **ADB Bridge**: The web dashboard communicates with the Android device via ADB to read/write contacts, pull photos, and manage the contact database
4. **Code Injection**: The "Deploy" feature modifies `MainActivity.kt` directly, injecting `kisiEkleManuel()` calls for each manually configured contact

## 📱 Permissions

| Permission | Purpose |
|---|---|
| `READ_CONTACTS` | Read phone contacts and their photos |
| `RECEIVE_BOOT_COMPLETED` | Auto-start the app on device boot |
| `BIND_ACCESSIBILITY_SERVICE` | Auto-click WhatsApp video call button |

## 🛠️ Tech Stack

- **Android**: Kotlin, AndroidX, AppCompat
- **Web Dashboard**: Node.js (vanilla HTTP server), HTML/CSS/JavaScript
- **Device Communication**: ADB (Android Debug Bridge)

## 📄 License

This project is open source and available under the [MIT License](LICENSE).

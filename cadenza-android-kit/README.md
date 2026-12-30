# Cadenza Native Android Call Recorder

This native Kotlin Android project gives you **real automatic incoming-call prompts** using Android's `TelephonyManager.ACTION_PHONE_STATE_CHANGED` broadcast receiver and a foreground microphone `RecordingService`.

## What It Does
- Automatically shows a heads-up notification (**"Incoming Call — Record this call?"**) with **Start Recording** and **Dismiss** buttons when a phone call rings or connects.
- Records audio privately to `.m4a` files inside your device (`Music/CadenzaRecordings`).
- Automatically stops and saves the recording when the call hangs up.
- Includes a built-in **Test Incoming Call Notification** button, **Play**, and **Share** controls.

## Option 1: Build APK in the Cloud (No PC Software Needed)
1. Create a new repository on GitHub and upload all files inside this folder (including `.github/workflows/build-apk.yml`).
2. Open the **Actions** tab → click **Build Cadenza Android APK** → **Run workflow**.
3. Wait ~2 minutes, then download **Cadenza-CallRecorder-APK** and install the `.apk` on your Android phone.

## Option 2: Build in Android Studio
1. Open this folder in **Android Studio**.
2. Wait for Gradle Sync to finish.
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Copy `app/build/outputs/apk/debug/app-debug.apk` to your phone and install it.

## Important Android Notes
- After installing, open Cadenza and tap **Grant Phone & Mic Permissions**.
- Because modern Android restricts direct capture of the cellular earpiece line on some models/regions, you may need speakerphone enabled for the other caller's voice depending on your phone brand (Samsung, Pixel, OnePlus, etc.).
- Always follow your local call-recording consent laws.

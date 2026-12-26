# DailyCheck — Native Android Task & Home Screen Widget App

A clean, 100% offline personal Android app built with Kotlin + Jetpack Compose + an interactive scrollable Home Screen Checklist Widget.

## Features
- **Interactive Home Screen Widget**: Tap any task directly on your phone's home screen to mark it Completed or Not Completed without opening the app.
- **Strict Completion Rule**: Unchecked tasks remain Not Completed automatically.
- **Silent Auto-Repetition**: Daily, Weekdays, Weekends, Custom Days, Every X Days, or One-Time — resets automatically every midnight.
- **Statistical Charts**: 7/14/30-day interactive completion bar chart, 12-week consistency heatmap, current/best streak KPIs, and per-task 30-day breakdown.
- **Deep Customization**: Light/Dark/System app themes, 8 accent colors, 4 widget styles (Dark, Light, Glass Dark, Glass Light), compact widget mode, and hide-completed widget option.

## How to Build the Installable APK

### Option 1: Build APK in the Cloud (Free via GitHub — No Android Studio Needed)
1. Create a free repository on GitHub (can be Private).
2. Upload all files from this folder (including `.github/workflows/build-apk.yml`).
3. Open the **Actions** tab → click **Build DailyCheck APK** → wait ~2 minutes.
4. Download **DailyCheck-APK** from Artifacts, transfer `DailyCheck.apk` to your phone, and tap to install.

### Option 2: Build Locally with Android Studio
1. Open this folder in **Android Studio** (Ladybug / Meerkat or newer).
2. Wait for Gradle Sync to finish.
3. Connect your Android phone with USB Debugging enabled and click **Run**, OR choose **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## Adding the Home Screen Widget
1. Install and open **DailyCheck** once.
2. Go to your phone's Home Screen and **long-press** an empty spot.
3. Tap **Widgets** → scroll to **DailyCheck** → drag **DailyCheck Tasks** onto your Home Screen.
4. Resize it to show as many tasks as you want — tap any task right on the Home Screen to check it off!

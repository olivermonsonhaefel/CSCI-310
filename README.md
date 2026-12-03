# Trojan Rideshare (CSCI-310)

An Android application designed for ridesharing, built for CSCI-310.

## Features
- **User Authentication**: Secure sign-in and registration using Firebase Authentication.
- **Ridesharing Management**: Connect riders and drivers seamlessly.
- **Cloud Firestore**: Real-time data storage and synchronization.

## Improvements and New Features Since 2.4

### Find Friends
- Search for users by full name or nickname from the **Find Friends** button on the main screen.
- Send a friend request to any user in the results with **Add Friend**.
- Tap a result to open that user's profile.

### Ride Invitations

- Invite friends to an upcoming ride you organize with **Invite Friends** in **My Rides**.
- Accept or decline invites from **Ride Invitations**. Accepted rides appear in **My Rides**.

<!-- Add other improvements and new features here, each under its own ### heading. -->

## Tech Stack
- **Language**: Java
- **UI**: Android Views, Material Design 3, Edge-to-Edge support
- **Backend**: Firebase (Auth & Firestore)
- **Testing**: JUnit, AndroidX Test / Espresso

## Getting Started
1. Clone the repository.
2. Open the project in Android Studio.
3. Add your `google-services.json` file to the `app/` directory.
4. Sync project with Gradle files and run on an emulator or physical device.

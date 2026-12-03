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

### Friend List
- View your total friend count on your profile and tap it to open a scrollable list of all your accepted friends.

### Friend Requests
- Tap the Friend Requests button on the main screen to see pending invitations received and invitations sent.
- Accept or reject invitations received. For accepted invitations, the users are added to each other's friend list.
- See the status and time of an invitation sent. Tap the user to see their profile.

### Ride Invitations

- Invite friends to an upcoming ride you organize with **Invite Friends** in **My Rides**.
- Accept or decline invites from **Ride Invitations**. Accepted rides appear in **My Rides**.

### Interface
- A bottom bar opens Home, Find a Ride, My Rides, and Profile instead of a long list of matching buttons.
- Home keeps creating a ride as the main action and groups requests, friends, and payments underneath it.
- Screens share the same cards, type, and buttons, with white text on the cardinal button so labels stay easy to read.

### Map selection
- Riders can choose a ride's start and destination by placing both points on a map.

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

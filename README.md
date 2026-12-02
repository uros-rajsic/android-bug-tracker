# Android Bug Tracker

A simple Android app for tracking bugs. I wanted something that provides basic issue tracking without the complexity of tools like Jira.

Issues can be created, edited and deleted offline and are synchronized with a local server when a connection becomes available.

Built with Kotlin, Jetpack Compose, Room, Retrofit and WorkManager. The backend uses Python and SQLite.

## Running the app

Requirements: Android Studio, Android SDK 35, JDK 17 or 21, Python 3.9+ and an Android emulator.

Start the backend from the project directory:

    python server/server.py

Open the project in Android Studio, sync Gradle and run the app on the emulator.

The backend runs on port 8000 and the emulator connects to it through 10.0.2.2.

## Tests

Backend:

    python -m unittest discover -s server -v

Android:

    gradlew.bat testDebugUnitTest connectedDebugAndroidTest

The backend is intended for local development and does not require authentication.

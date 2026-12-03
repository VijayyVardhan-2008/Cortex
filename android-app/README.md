# Cortex Android app

This is a native Kotlin and Jetpack Compose app. It uses the existing Supabase project for sign-in and the existing Render service for AI replies. Chat history is saved privately on the phone for each signed-in account.

## Open and run

Open the `android-app` folder in Android Studio, let Gradle sync, then run the `app` configuration on a phone or emulator. The default AI service is `https://cortex-chatbot.onrender.com`.

## What is included

- Native email/password sign-in and account creation
- Forgot-password email and in-app password update flow
- Google sign-in that returns from the browser to the installed app
- Native Cortex chat screen with Requesty, Groq, and OpenRouter selection
- Phone-local conversation history, separated by account
- Access token sent to the existing server so it can identify the signed-in user

The app currently focuses on chat and sign-in. Browser-only tools such as voice playback and file attachments are not included in this first Android version.

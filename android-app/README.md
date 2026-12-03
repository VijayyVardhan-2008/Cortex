# Cortex Android app

This is a native Kotlin and Jetpack Compose app. It uses the existing Supabase project for sign-in and the existing Render service for AI replies. Chat history is saved privately on the phone for each signed-in account.

## Open and run

Open the `android-app` folder in Android Studio, let Gradle sync, then run the `app` configuration on a phone or emulator. The default AI service is `https://cortex-chatbot.onrender.com`.

For a locally running server, pass a reachable address when building, for example `-PcortexApiBaseUrl=http://10.0.2.2:3000` for the Android emulator. A physical phone needs the computer's LAN address and both devices on the same network.

## One-time Google sign-in setup

In Supabase Dashboard, open **Authentication → URL Configuration** and add this app-link pattern to **Additional Redirect URLs**. It allows both the normal Google return and the password reset return:

```text
com.vijays.cortex://**
```

Keep the existing Google provider enabled. Google sign-in opens the secure Google account page, then the explicit mobile redirect returns to Cortex. The Google OAuth callback URL in Google Cloud remains the Supabase callback URL already used by the website.

## What is included

- Native email/password sign-in and account creation
- Forgot-password email and in-app password update flow
- Google sign-in that returns from the browser to the installed app
- Native Cortex chat screen with Requesty, Groq, and OpenRouter selection
- Phone-local conversation history, separated by account
- Access token sent to the existing server so it can identify the signed-in user

The app currently focuses on chat and sign-in. Browser-only tools such as voice playback and file attachments are not included in this first Android version.

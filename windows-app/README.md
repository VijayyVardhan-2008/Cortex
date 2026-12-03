# Cortex for Windows

Cortex for Windows is an installable desktop app for Windows 10 and 11. It opens the Cortex chat in its own app window and uses the existing Cortex website, Supabase login, and hosted AI service.

An internet connection is needed to sign in and chat. This desktop app does not contain API keys.

## Sign-in

Google sign-in and password reset use the existing Cortex/Supabase configuration. OAuth pages open inside the app so the sign-in can return to Cortex. Regular external links open in your default browser.

If you change the deployed website address, update the default URL near the top of `windows-app/main.cjs`, or set the `CORTEX_WEB_URL` environment variable when launching from source.

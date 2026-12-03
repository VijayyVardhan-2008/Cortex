# Cortex for Windows

Cortex for Windows is an installable desktop app for Windows 10 and 11. It opens the Cortex chat in its own app window and uses the existing Cortex website, Supabase login, and hosted AI service.

An internet connection is needed to sign in and chat. This desktop app does not contain API keys.

## Run from source

From the project root, install the dependencies and start the desktop app:

```powershell
npm install
npm run windows:dev
```

By default it opens `https://cortex-chatbot.onrender.com/`. To use a local server, start the web server separately, then run:

```powershell
$env:CORTEX_WEB_URL = "http://localhost:3000/"
npm run windows:dev
```

## Build the Windows installer

On a Windows computer, run:

```powershell
npm install
npm run windows:build
```

The installer will be created in `windows-app/dist/`. It creates a Start Menu shortcut and a desktop shortcut. You can choose the install location during setup.

## Sign-in

Google sign-in and password reset use the existing Cortex/Supabase configuration. OAuth pages open inside the app so the sign-in can return to Cortex. Regular external links open in your default browser.

If you change the deployed website address, update the default URL near the top of `windows-app/main.cjs`, or set the `CORTEX_WEB_URL` environment variable when launching from source.

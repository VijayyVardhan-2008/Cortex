# Cortex

Meet Cortex, your AI assistant built by Vijay. Cortex is available as a responsive web app, a native Android app, and an installable Windows desktop app.

**Live web app:** [cortex-chatbot.onrender.com](https://cortex-chatbot.onrender.com)

## Features

- Dark and light themes with a responsive chat interface
- Google and email/password sign-in through Supabase, including password resets
- Chat history saved for signed-in users
- AI replies through configured Requesty, Groq, or OpenRouter providers
- Optional voice features through ElevenLabs
- Native Android app built with Kotlin and Jetpack Compose
- Windows desktop app with its own Cortex window, app icon, and installer

## Run the web app locally

You’ll need Node.js and npm. From the project folder:

```bash
npm install
npm start
```

Create a root-level `.env` file for the services you use. For example:

```env
PORT=3000
NEXT_PUBLIC_SUPABASE_URL=https://your-project.supabase.co
NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY=your-supabase-publishable-key
REQUESTY_API_KEY=your-requesty-key
REQUESTY_MODEL=your-approved-requesty-model-id

# Optional AI providers
GROQ_API_KEY=your-groq-key
OPENROUTER_API_KEY=your-openrouter-key

# Optional voice features
ELEVENLABS_API_KEY=your-elevenlabs-key
ELEVENLABS_VOICE_ID=your-elevenlabs-voice-id
```

Then open [http://localhost:3000](http://localhost:3000). Use only the credentials for services you’ve set up. Requesty requires a model ID available to your account.

## Android app

Open `android-app` in Android Studio, sync Gradle, and run the `app` configuration. See [android-app/README.md](./android-app/README.md) for Google sign-in and password reset setup.

## Windows desktop app

The Windows app opens Cortex in its own installable desktop window and uses the existing hosted site and sign-in. It needs an internet connection and doesn’t bundle provider API keys.

From the project folder on Windows:

```powershell
npm install
npm run windows:dev
```

To create the Windows installer:

```powershell
npm run windows:build
```

The installer is created at `windows-app/dist/Cortex Setup 1.0.0.exe`. The setup wizard offers a desktop shortcut and Start Menu shortcut. See [windows-app/README.md](./windows-app/README.md) for local server and sign-in notes.

## Deploy the web app on Render

Create a Render **Web Service** for this repository. Set the build command to `npm install` and the start command to `npm start`. Add the environment variables your services need in Render’s **Environment** settings, and add the deployed web address to Supabase’s allowed redirect URLs.

## Keep credentials private

- Never commit `.env`, AI provider keys, OAuth client secrets, or Supabase service-role keys.
- Keep AI provider keys on the server. The Supabase publishable key is meant for client use; protect user data with proper Supabase authentication and database policies.
- If a secret is accidentally shared, revoke it with that provider and create a replacement.

## Project layout

- `server.js` — Express server and AI provider endpoints
- `public/` — web app
- `android-app/` — Android app source
- `windows-app/` — Windows desktop app source, installer setup, and guide
- `package.json` — web server dependencies and project scripts

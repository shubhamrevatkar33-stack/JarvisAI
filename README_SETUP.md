# JARVIS AI — Android Assistant (Developer: Shubham Revatkar)

Is zip me poora Android Studio (Kotlin + Jetpack Compose) project hai — **bina Android TTS aur bina ElevenLabs ke**, futuristic hologram UI core, floating screen orb, YouTube/WhatsApp/Instagram control, aur Gemini 2.5 Flash smart brain ke saath.

## 1. Android Studio me Open Kaise Karein
1. Zip extract karein (`JarvisAI_ShubhamRevatkar`).
2. **Android Studio** open karein -> **Open** -> extracted folder select karein.
3. Gradle Sync complete hone dein (JDK 17 use karein).
4. Apna Android phone USB se connect karein ya Emulator start karein -> **Run (▶)** dabayein.

## 2. Apni Khud Ki Custom Voice Kaise Daalein (No TTS / No ElevenLabs)
- **Wake-up Greeting (मैं जाग रहा हूँ):**
  - Apni record ki hui ya custom AI voice file ko **`wake_up_hindi.mp3`** naam se is folder me paste karein:
    `app/src/main/res/raw/wake_up_hindi.mp3`
  - App open hote hi sabse pehle wahi exact voice bolega aur hologram UI core activate hoga!
- **Dynamic Custom Voice (Replies ke liye):**
  - Open-source **Piper** / **Kokoro** / **Coqui XTTS-v2** ko apne PC ya private server par host karein.
  - Endpoint format: `POST /speak` with JSON `{"text": "...", "lang": "hi"}` -> return `audio/wav`.
  - App ki **Settings** icon dabakar apna URL paste kar dein.

## 3. Fast AI Brain (Smart Replies)
1. Google AI Studio se free **Gemini API Key** lein.
2. App open karein -> top-right **Settings (⚙)** icon -> **Gemini API Key** paste karke **Save** karein.

## 4. Saare Apps Control Karne Ki Permissions
1. **Microphone Permission**: Voice command sunne ke liye allow karein.
2. **Display Over Other Apps (Floating Orb)**: Top bar me **Floating Orb** dabayein -> permission ON karein. Isse Jarvis aapke screen par hamesha float karega.
3. **Accessibility Service**: **Enable Control** button dabayein -> **JARVIS AI** ko ON karein.
   - YouTube: *"YouTube par Arijit Singh ka song chalao"* / *"song rok do"*
   - WhatsApp: *"WhatsApp par Rahul ko message bhejo main 5 minute me aa raha hoon"*
   - Instagram: *"Instagram par Aman ko hi bhejo"*
   - Any App: *"Camera kholo"*, *"Home"*, *"Back"*

## Developer
**Shubham Revatkar**

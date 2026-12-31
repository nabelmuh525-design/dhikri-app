# Privacy Policy — ذِكري | DHIKRI

**Last Updated:** December 31, 2026
**App Name:** ذِكري | DHIKRI  
**Package Name:** `com.dhikri.islamic`  
**Developer:** Dhikri Studio

## 1. Overview
**ذِكري | DHIKRI** is an offline-first Islamic utility application designed to respect your privacy completely. The app contains **no advertisements**, **no third-party analytics or tracking SDKs**, and **no user account or sign-in requirements**.

## 2. Data Collection & Usage
We do **not** collect, store, sell, or share any personal information, contacts, photos, or behavioral tracking data.

- **Local Preferences & Progress:** Your Quran reading progress, bookmarks, Tasbih counter, selected city for prayer times, and theme preferences are stored **locally on your device** (using Android Room and DataStore) and never leave your device.
- **Activity and preferences.** The app stores visited page numbers and completed remembrance card totals for the weekly view in private preferences on this device. The tasbih log, starred stations and most recent station also stay on the device.
- **Location / City Selection:** Prayer times and Qibla direction are calculated locally on your device using your chosen city or coordinates. Location data is never transmitted to external servers.
- **Sensors:** The Qibla compass uses your device's built-in magnetometer/accelerometer sensors locally in real time without recording or transmitting sensor data.

The optional floating reminder needs Android’s permission to display over other apps. It displays a short, non-interactive remembrance without reading screen contents or touches. The schedule, home layout, checklists, tour status and Ramadan reading progress stay on the device. You can turn reminders off at any time.

## 3. Optional Network Features
Audio streaming, downloads and automatic update checks contact external services. A service receiving a request can see the device IP address and requested file. Audio hosts may redirect requests to delivery networks and apply their own privacy policies.
- **Hadith:** Opening either collection for the first time downloads that collection from GitHub (AhmedBaset/hadith-json). Searches are processed locally.
- **Live Quran radio.** Selecting play connects to the chosen station or its alternate streaming server. The station list is included in the app.
- **Podcasts:** Selecting a show retrieves its RSS feed. Playback and downloads request media from the publisher or its hosting provider.
- **Tafsir:** The bundled commentaries are available offline. Online commentary downloads use QuranEnc.
- **Quran Audio Recitations & Ayah Playback:** Streams or downloads Surah/Ayah MP3 audio files from official public Quran audio CDNs (`quranicaudio.com`, `mp3quran.net`, `everyayah.com`, `cdn.islamic.network`).
- **In-App Update Check:** Periodically checks the official GitHub Releases page (`github.com/nabelmuh525-design/dhikri-app`) for newer versions of the app.

## 4. Children's Privacy
The app is suitable for all ages (`Everyone`) and does not knowingly collect any data from children or adults.

## 5. Contact
If you have any questions about this Privacy Policy, you can open an issue on our official repository:  
https://github.com/nabelmuh525-design/dhikri-app/issues

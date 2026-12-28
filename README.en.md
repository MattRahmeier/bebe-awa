<div align="center">
  <img src="screenshots/logo.svg" alt="Kitten drinking water through a straw" width="140">
  <h1>Drink Wawa</h1>
  <p><strong>A water reminder for Android, with a special seasoning.</strong></p>
  <p>The seasoning: a straw-sipping kitten, memes that nag, and water level soundtracks.</p>
  <p>
    <a href="https://github.com/MattRahmeier/bebe-awa/releases/latest/download/BebeAwa.apk"><img src="https://img.shields.io/badge/Download_APK-4F9AA8?style=for-the-badge&logo=android&logoColor=white" alt="Download the APK"></a>
  </p>
  <p>Android 8 or newer · Free · No ads · No account</p>
  <p><a href="README.md">Português</a> · <strong>English</strong></p>
</div>

| How much is left | Water time | A sound for the soul |
|:---:|:---:|:---:|
| <img src="screenshots/home-dark-en.jpg" alt="Home screen in dark mode: a glass, how much is left and the next water break" width="230"> | <img src="screenshots/lembrete.jpg" alt="Full-screen reminder with a cat meme and buttons to log 200, 300 or 500 ml, in Portuguese" width="230"> | <img src="screenshots/som.jpg" alt="After logging: a bottle filling up and a video with game music, in Portuguese" width="230"> |

The app follows your phone's language: English, Portuguese or Spanish. You can also choose one in Settings.

## What it does

- **Reminds you** between waking up and bedtime, with a meme and a short bell. Log your drink from the notification, without opening the app.
- **Creates alarms** in your phone's Clock app, if you need something more insistent.
- **Lives on your home screen** with a widget showing progress, the next break and the current meme.
- **Seasons it:** 24 memes, plus your own, silly tips, trivia, and music from Zelda, Sonic, Pokémon, Ponyo and friends.
- **Keeps track** with history, statistics and optional Health Connect sync.

## Install

1. [Download BebeAwa.apk](https://github.com/MattRahmeier/bebe-awa/releases/latest/download/BebeAwa.apk) on your phone and open it.
2. Allow installs from unknown sources if Android asks.
3. In the app's notification settings, lift the battery restriction and send yourself a test reminder.

To update, install the new version over the old one. Your history stays.

## Your goal

It starts from the EFSA reference for drinks (1.6 L a day for women, 2.0 L for men), then adjusts for weight, activity and the heat in your city. It always stays between 1.5 L and 4.0 L, and you can set your own. Every drink counts by volume.
The full method and studies are in [Sources](app/src/main/assets/sources.md).

> [!IMPORTANT]
> The goal is an estimate for healthy adults, not medical advice. If you are pregnant or breastfeeding, have kidney, heart or liver problems, or take medicine that affects fluids, follow your doctor.

## Privacy

Your profile, logs and photos stay on the phone. There is no server, account, advertising, tracking or GPS. If Google backup is on, Android may include the app's data in it, and Health Connect only gets your logs if you turn it on.
The internet is used for the forecast ([Open-Meteo](https://open-meteo.com/) receives the city you typed and its coordinates) and for the YouTube player, when a tip has a video. Everything else works offline.

## Build

Kotlin, Jetpack Compose, Glance, Room and DataStore. You need Android Studio (or JDK 21) and Android SDK 37.

```bash
./gradlew :app:testPlayDebugUnitTest    # tests
./gradlew :app:assembleFdroidRelease    # APK in app/build/outputs/apk/fdroid/release/
```

An APK you build is signed with your machine's key, so it will not install over the one downloaded here.

## Credits and license

A modified version of [HydroTracker](https://github.com/Econ01/HydroTracker) 2.0.1 by **Ali Cem Çakmak**, changed since December 2026. The code is under the [GNU GPL v3](LICENSE).

The memes belong to their owners and are **not** covered by that license. If one is yours and you want it removed, [open an issue](https://github.com/MattRahmeier/bebe-awa/issues).

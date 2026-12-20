# RideFade 0.6.0 · Android test build

RideFade is an experimental Android app that adjusts media volume using GPS speed during a ride. It aims to reduce the need to manually change music volume when slowing down and moving again.

## How it works
With the default profile, volume fades toward 20% at or below 8 km/h, holds its last mode between 8 and 18 km/h, and rises toward 70% after at least 18 km/h for two seconds, capped by the starting level. Speed and volume settings can be changed before a ride.

## Features and status
RideFade includes a parked test, an illustrated guide, offline music playback and app shortcuts. Version 0.6.0 is a test build: real-device GPS, Bluetooth and audio behavior still need verification. It does not detect traffic lights or predict stops; set up while parked and do not operate the phone while riding.

GPS speed se Bluetooth music ka volume automatically adjust karein. Android 8.0+ (API 26+). Real GPS rides need Bluetooth media. Parked tests work on the phone speaker.

## Version 0.6.0 · How to use

- Tap How to use beside Setup at the top of the dashboard when parked, before starting a ride or test. The 18-second illustrated example shows GPS speed and volume dropping from 70% to 20% and returning as the bike speeds up. It uses the default profile, independent of your custom settings. RideFade does not read traffic lights.
- Pause, resume, replay, or drag the timeline. The language button switches between Hinglish and English. Scroll down to see the four setup steps. The illustration is drawn locally without opening GPS or changing your audio. It pauses in the background.
- Done returns to the dashboard. Test while parked is a separate 25-second audible test that can change actual media volume or play the built-in tune. Choose a comfortable volume first.
- The Android project draws the animation at runtime. The standalone GIF is a separate preview and is not bundled in the APK.

## Version 0.5.0 · Quick apps

- Update the previous APK in place. On the dashboard, tap Maps or GPay to launch Google Maps or Google Pay India. If missing, you can view the relevant Play Store listing. RideFade never makes a payment or asks for a PIN.
- While parked, hold Maps → Get directions. Enter a destination and tap Open Maps to send it to the Maps app. Review your route there.
- Tap Add app, search by name or package, tap + Add for each app, then Done. The list contains launchable apps Android makes visible in this profile. Swipe across the shortcuts to see more. Hold a shortcut to move it to the front or remove it. Removing a shortcut leaves the installed app untouched.
- Shortcuts open apps in their own screens. Use Android Back or Recents to return to RideFade. GPS ride automation can stay active while another app is open. Other audio, calls or route changes can interrupt playback. The parked demo hides shortcuts and stops when leaving RideFade.
- App discovery uses Android's launcher intent visibility rule. No usage access, overlay permission, accessibility access, contact access, payment permission or broad package-list permission is needed. The test fixtures simulate target packages. Verify launches and returning to RideFade on your phone.

## Version 0.4.0 · Offline music

- Update the previous app in place. For automatic scanning, allow Music and audio on Android 13+ or storage read access on earlier versions. This is optional for GPS control and the built-in tune. If you decline, open Offline music → + Files to pick individual local audio files.
- Tap the title or helmet on the green player bar. Audio indexed by Android appears under All songs. Scroll the filter row horizontally to see shared playlists (when the provider offers them) and folders. Use ↻ to rescan. Private downloads or playlists inside services such as Spotify and YouTube Music are unavailable.
- Search by title or artist. Tap a song for a queue of the current results. Tap the heart to save a local favorite. The Liked filter, Play all and Shuffle use the current list. The playback bar supports previous, pause/resume and next. Drag the position slider in the library to seek. Tap the back arrow to return to the ride dashboard.
- Start music before starting the ride. The player uses a separate foreground service and a media session for notification and compatible headset controls. Stopping GPS automation leaves the player independent. Disconnecting headphones pauses the player. Paused sessions close after five minutes. The queue stays in memory. The app has no internet access.
- Screen tests use synthetic metadata and simulated playback. Verify actual local files, lock screen controls, audio interruptions and Bluetooth on the target phone before release.

## Realme GT 6T par pehla test

1. RideFade-0.6.0-test.apk purani test app ke upar update karein. Agar install permission chahiye toh trusted file manager ke liye hi temporary allow karein. Play Protect on rakhein.
2. Pehli launch par Precise location → While using the app aur notifications allow karein. Pehle se granted permission ka prompt nahi aayega. Setup → App settings se permission badal sakte hain. Setup mein phone GPS bhi check karein. Audio control ka alag runtime prompt nahi hota.
3. Bina Bluetooth aur bina bike ke, media volume comfortable rakhein. Playback paused ho toh Test while parked par tap karte hi 25-second tune chalegi. Sirf tune ki loudness change hogi. Phone ka volume slider wahi rahega.
4. Actual phone media volume ke liye apna song play karein. Use background mein chalna chahiye. Starting volume low profile se upar rakhein, jaise 45% agar comfortable hai. Test while parked ke neeche “Adjusts your music” dikhne par tap karein. Phone speaker, wired output ya intercom use kar sakte hain. Music test mode mein Android volume kam aur phir upar jayega. Cast ya remote playback avoid karein.
5. Test sequence is stop → cruise → slow → cruise. Keep RideFade visible. Stop test, switching apps or locking the screen ends the parked test. Stopping a music test leaves the current volume in place. Tune mode never adjusts phone volume.
6. Actual GPS ke liye bike park karke Bluetooth media output select karein. Music play karke Start ride dabayein. Screen lock kar sakte hain. Notification ya app se ride band karein. Pehla GPS test passenger bankar karein. Riding ke dauran phone use na karein.

## Version 0.3.0

- The music test and GPS ride each use a single serial audio worker. Only one volume update is queued, and stopping a session cancels future updates. Fixed markings on the dial are computed once. Setup and Bluetooth badge checks no longer run periodically during active sessions.
- The default full transition aims for about 2 seconds down and 3.5 seconds up after the speed decision. The exact time depends on the starting level, phone volume scale and Bluetooth response. Shorter changes can finish sooner. The ride still requires two seconds of confirmed cruise speed. If the target reverses, the next step uses the new direction. A delayed update never triggers a sudden jump.
- The built-in tune has a continuous gain curve. Other players use Android media volume, with individual hardware steps on common phone scales. Some steps may still be audible.
- Run `gradlew.bat :app:testDebugUnitTest` for Robolectric screen and scheduling checks. Hardware frame times and Bluetooth sound quality need device testing.

## Defaults

| GPS speed | Behavior |
| --- | --- |
| Waiting for GPS or 5.5 seconds without a reliable speed | Low target |
| At or below 8 km/h | Fade down to 20% |
| Between 8 and 18 km/h | Hold the last mode |
| At least 18 km/h for 2 seconds of consistent samples | Fade up toward 70%, capped by the starting level |

Tap either rule before a ride to change speed and volume. Changes stay on the phone. Android uses discrete volume steps so the indicated level may differ from the requested percentage. The dial shows phone media volume, not acoustic loudness. The app cannot see traffic signals or predict a stop. It will also turn down the music in slow traffic.

## What to expect

- Only the Android music/media stream is adjusted. Navigation, videos and other apps sharing it may change too. Intercom hardware volume may be independent. A call-only headset is insufficient.
- A manual phone media volume change, change of selected Bluetooth output, detected call mode or rejected volume update stops control. Stop leaves the current level in place. Re-select a comfortable starting volume before your next ride.
- Pausing music suspends updates. After a minute of pause the ride ends. Ride automation never starts a new song. Local playback can resume after transient audio interruptions.
- If BT off appears, select the intercom as Media output and check that Media audio is enabled. On Android 8–12 some devices cannot confirm the Bluetooth route. If the route is ambiguous, control stays off. Android 13+ uses audio routing for media attributes. Only a single compatible media output is accepted.
- If GPS is weak the app stays quiet. Outdoors, check Precise location and Location settings. A phone manufacturer may restrict updates when locked. Swiping the task away or killing the app can end the ride.
- Live rides use a location foreground service. The app does not request background location, contacts, microphone, Bluetooth pairing, internet access or an account. See PRIVACY.md.

## Build from source

Open the extracted RideFade folder in Android Studio with JDK 17, Android SDK platform 35 and build tools 35.0.0 installed. Gradle 8.9 wrapper, Android Gradle plugin 8.7.3. Run the following from this folder on Windows with the SDK configured.

```bat
gradlew.bat :app:assembleDebug
```

On Linux or macOS use `sh gradlew :app:assembleDebug`. The first sync needs network access. Debug output goes to app/build/outputs/apk/debug/app-debug.apk. This new build uses your own debug key. Uninstall an older local test build if its signature differs. This removes saved settings.

Policy and fake audio tests use JDK 17 only. Run tests/check.ps1 in PowerShell or run these commands from a POSIX shell.

```sh
javac -encoding UTF-8 -d build/checks app/src/main/java/in/ridefade/app/{Music,RideLogic}.java $(find tests -name '*.java')
java -cp build/checks in.ridefade.app.PolicyCheck
java -cp build/checks in.ridefade.app.MusicCheck
```

The supplied APK was built directly with Android build tools (AAPT2, javac, D8, zipalign, apksigner), using these app sources and a separate test key. The Gradle wrapper is included for development. The Gradle path was not used for that supplied APK. A later Windows Gradle debug build succeeded with JDK 17 and SDK 35, and :app:testDebugUnitTest passed 11 tests. The API 37 emulator's parked tune simulation completed; real GPS, Bluetooth and media behavior remain unverified.  Tests include simulated audio and an Android 15 Robolectric UI run. Physical Realme and intercom verification is still needed. See RELEASE.md before distributing.

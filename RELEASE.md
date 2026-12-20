# Pre-release checklist

- Keep the test APK for private evaluation. No release key is included. Pick a unique application ID, confirm the name is available, set the next version code and choose a source license before public redistribution.
- Test real Bluetooth intercom models, media apps, Android 8–12 and Android 13+ devices, and different manufacturer battery settings. Test a locked screen, loss of GPS, tunnels, notification Stop, physical volume keys, disconnection, reconnect, interruptions, mute, calls, navigation prompts, volume limits and withdrawal of permissions.
- With a passenger monitoring, compare the GPS reading and volume transitions during real stops and resumptions. Do not operate the phone while driving. Do not claim traffic signal recognition or guaranteed safety.
- Review the current Android target SDK and store policies, including foreground location service declarations. Update the SDK and build tooling as needed, then re-test. Complete store disclosures, privacy contact and data safety answers. Keep the privacy text synchronized with the actual release.
- Build a signed Android App Bundle with Android Studio's Generate Signed Bundle / APK wizard using a private upload key. Keep all signing keys outside source control. Test the signed build on an internal track before any wider release.
- Retain the Gradle wrapper licensing material in gradle/LICENSE. The test doubles under tests/fakes are outside the app source tree and should never be packaged into an APK.

# Timer Master Lab

**A simple Android stopwatch for coaches, clubs, and trainers running time trials and group races.**

Prepare a start list, start and stop athletes as they race, and share the results afterwards. Timer Master Lab keeps the start queue and finish line together so you can manage several athletes on the course at once.

## What you can do

- **Time trials:** start athletes individually, even in a different order from the planned start list.
- **Group races:** start athletes with the same group number together, then stop each athlete individually.
- **Start lists:** add, edit, reorder, and remove athletes; set distances and start or group numbers.
- **Reuse and share lists:** copy a start list from the other race mode, import or share it as JSON, or export it as a PDF.
- **Results:** review sessions, rank recorded times, group results by age, gender, category, or distance, and share a PDF.
- **Make it yours:** switch between light and dark themes with blue and orange accents, and enable or disable diagnostic file logging in Settings.

## Run a session

1. Choose **Time Trial** or **Group Race** from the home screen.
2. Open **Start List**, add your athletes and distances, then save the list. In a group race, athletes with the same group number start together.
3. Select **Begin Time Trial** or **Begin Group Race**. Start athletes or groups from **Next to start**.
4. Stop each athlete at the **Finish line**. The finish list returns to the top when an athlete or group starts. In a time trial, athletes still on course stay at the top in their actual start order; finished athletes move below them. Use the X beside a queued athlete to exclude them, or the X beside a running athlete to cancel a mistaken start and return them to the queue. In a group race, the X returns the entire group to the queue, provided nobody in the group has finished. The queue returns to the top when a start is cancelled.
5. When the session is complete, select **Done** and open **Session Results** to review or share the recorded times.

Results and their PDFs show times as hours:minutes:seconds.milliseconds, matching the precision used for ranking. The average includes all recorded distances; group by distance to compare athletes over the same course.

Live race lists have green outlines for the start queue and red outlines for the finish line, with borderless athlete cards. A checkered-flag badge marks finished athletes; races ended early keep the **Recorded** label instead.

You can import a JSON start list or copy the other mode's list from the start-list menu. Both replace the current list; save afterwards to keep the changes.

To remove a saved session, select it under **Session Results** and choose **Delete session**. This removes its results from the device, but keeps the athletes and start list.

### Shared races (Firebase setup)

Choose **Create session** to share this phone's start list, or **Join existing session** to enter a code from another coach. The code field only appears when joining. Above the race clock, the copy icon copies the session code and the people count updates as others join. The count includes the creator and each distinct anonymous Firebase user who has joined, not just people currently online; rejoining from the same installation does not increase it. Sessions created with older versions only count users who join using this version.

Both race modes use `sharedTrials/<session-code>` in the same Realtime Database. Group races store `raceType: "group"`; no separate Firebase node or group-specific rules are needed. The supplied rules allow this field and the joined-participant map. If your deployed rules are older, publish `firebase.database.rules.json` from this checkout.

Shared time trials and group races require internet on every phone. The creating phone's saved start list for that race mode is shared. In group races, a group starts together, athletes stop individually, and a group start can be cancelled until any member finishes. All phones with the session code can control and end the race. Use the same race mode and a version supporting shared group races on every phone; older versions cannot safely join group races. New codes contain eight letters and digits; previous 32-character time-trial codes still work. Tap the code above the race clock to copy it. Share it privately: possession grants full access, including names and birth dates. Short codes are easier to guess and are not suitable for protecting sensitive athlete data. A disconnected phone cannot initiate actions. The app estimates server time to compare taps on different phones, so shared results are approximate, not suitable for precision timing. If a connection fails during an action, check the synchronized state before retrying: Firebase may have received it.

To configure a build:

1. Register the Android app `com.tiagohenriques.project.timermasterlab` in the Firebase project and place its `google-services.json` in `app/`. This configuration is tracked in Git; protect the project with Firebase security rules and appropriate API key restrictions.
2. Enable **Anonymous** sign-in in Firebase Authentication and create a Realtime Database. Ensure `google-services.json` includes its database URL; download it again after creating the database if needed.
3. Publish the contents of `firebase.database.rules.json` as the Realtime Database rules, including when upgrading from a version that only allowed 32-character codes. They deny listing sessions and require Firebase authentication plus the session code. Anyone who knows a code can read, alter, or delete that session; anonymous authentication alone does not prevent abuse or protect Firebase quotas. Restrict distribution and consider Firebase App Check before public release.
4. Rebuild and install the configured app on each phone. Without the configuration file, local races still work but shared sessions cannot connect.

Each phone saves its own result when it observes the race end. If a phone was offline or the app was closed, join again with the same code to save the completed results. Deleting a shared session from Results requires internet and deletes the Firebase copy and that phone's local copy; other phones retain their local results. Shared sessions are not automatically deleted after three months: delete them manually. Firebase usage is subject to its plan limits.

Enter an optional date of birth as `YYYY-MM-DD`; ages are calculated from the current date. JSON start-list exports contain birth dates rather than ages. Older age-only JSON files are not supported. Upgrading an existing installation removes old age-only athletes and their associated start-list entries and results because their birth dates cannot be recovered.

While the race clock is running, the live screen stays awake. Pressing Back moves the active race to the background; reopen the app to return to it. Elapsed times include time spent in the background. Android may still terminate the app under memory pressure or if it is force-stopped; restoring a live race after process termination is not supported.

### Ending a race early

If you select **End race**, all running timers stop at the same moment. Already stopped times are preserved, current times for started athletes are saved, and athletes who did not start are excluded. If no athlete started, a local session is discarded; a shared session remains available until manually deleted. If saving fails, use **Retry save** before leaving the screen.

> **Important:** Times frozen by an abort are saved as ordinary results, not marked as verified finishes. They can appear in rankings and exported results.

## Install

The app requires **Android 11 (API 30) or newer**. If an APK is available, download it from the repository's [Releases](https://github.com/Tiago-Henriques-tvh/TimerMasterLab/releases) page and install it on your device. You can also build a debug APK from source below.

Android updates preserve app data only if the new APK has the same application ID, the same signing key, and a version code at least as high as the installed app. **Old GitHub release APKs were signed with an ephemeral debug key.** Unless that exact key was retained, replacing them with the new permanent release key requires uninstalling once, which deletes local data. Back up or export any needed data beforehand. After installing the first permanently signed release, future releases signed with the same key can be installed as updates.

## Build from source

### Requirements

- Android Studio with the Android SDK and **SDK Platform 36** installed
- **JDK 17**
- An Android device or emulator running Android 11 or newer

Clone the repository and open it in Android Studio:

```bash
git clone https://github.com/Tiago-Henriques-tvh/TimerMasterLab.git
cd TimerMasterLab
```

Let Gradle sync, select the `app` run configuration, and run it on a device or emulator. For command-line builds, ensure Android Studio has configured the SDK location or set `ANDROID_HOME`.

On macOS or Linux:

```bash
bash gradlew :app:assembleDebug
```

On Windows:

```bat
gradlew.bat :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

### Signing release updates

Release APKs require a permanent signing key. Generate one **once**, outside the repository, using an interactive prompt:

```bash
keytool -genkeypair -v -keystore "$HOME/timermasterlab-release.jks" -alias timermasterlab -keyalg RSA -keysize 3072 -validity 10000
```

Store the keystore and both passwords securely and back them up. Never commit them or replace the key between releases: losing it prevents updates of installed releases. Configure these environment variables locally before running `bash gradlew :app:assembleRelease`:

- `RELEASE_STORE_FILE`: absolute path to the keystore
- `RELEASE_STORE_PASSWORD`: keystore password
- `RELEASE_KEY_ALIAS`: key alias (`timermasterlab` in the example)
- `RELEASE_KEY_PASSWORD`: key password

For GitHub Actions, add repository secrets under **Settings → Secrets and variables → Actions** named `RELEASE_KEYSTORE_BASE64` (the base64-encoded keystore), `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`. On Linux, obtain the keystore value with `base64 -w 0 "$HOME/timermasterlab-release.jks"` and paste it into the secret without publishing it elsewhere. Use the same keystore for every release and keep its backup outside GitHub. The workflow fails rather than falling back to a temporary debug key if the secrets are missing.

Before each release, increase `versionCode` in `app/build.gradle.kts` and update `versionName` to match the release tag. Uploading a new APK without increasing the version code makes it harder to distinguish versions and may prevent an update.

### Tests

Run local unit tests:

```bash
bash gradlew :app:testDebugUnitTest
```

Run instrumented tests with a connected Android device or running emulator:

```bash
bash gradlew :app:connectedDebugAndroidTest
```

On Windows, use `gradlew.bat` in place of `bash gradlew`.

## Built with

- Kotlin and Jetpack Compose with Material 3
- Android ViewModels, coroutines, and Flow
- Room for local session, athlete, and start-list data
- DataStore for preferences
- Gradle and the Android Gradle Plugin

The current Gradle settings include the Android `app` module. Debug builds use the local debug key; release builds use the separately configured permanent signing key.

## Data and privacy

Athletes, start lists, and session results are stored locally on the device. JSON and PDF exports may contain athlete details, so share them only with intended recipients. Diagnostic file logging can be turned off in Settings. The app's [privacy policy](https://www.termsfeed.com/live/6afbc378-f1fa-4b51-8efc-f33599b2c992) is also available there.

---

Created by **Tiago Henriques**.

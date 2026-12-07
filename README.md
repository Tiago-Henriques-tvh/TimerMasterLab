# Timer Master Lab

**A simple Android stopwatch for coaches, clubs, and trainers running time trials and group races.**

Prepare a start list, start and stop athletes as they race, and share the results afterwards. Timer Master Lab keeps the start queue and finish line together so you can manage several athletes on the course at once.

## What you can do

- **Time trials:** start athletes individually, even in a different order from the planned start list.
- **Group races:** start athletes with the same group number together, then stop each athlete individually.
- **Start lists:** add, edit, reorder, and remove athletes; set distances and start or group numbers.
- **Reuse and share lists:** copy a start list from the other race mode, import or share it as JSON, or export it as a PDF.
- **Results:** review sessions, rank recorded times, group results by age, gender, category, or distance, and share a PDF.
- **Make it yours:** switch between light and dark backgrounds with teal, slate, and golden-yellow accents, and enable or disable diagnostic file logging in Settings.

## Run a session

1. Choose **Time Trial** or **Group Race** from the home screen.
2. Open **Start List**, add your athletes and distances, then save the list. In a group race, athletes with the same group number start together.
3. Select **Begin Time Trial** or **Begin Group Race**. Start athletes or groups from **Next to start**.
4. Stop each athlete at the **Finish line**. The finish list returns to the top when an athlete or group starts. In a time trial, athletes still on course stay at the top in their actual start order; finished athletes move below them. Use the X beside a queued athlete to exclude them, or the X beside a running athlete to cancel a mistaken start and return them to the queue. In a group race, the X returns the entire group to the queue, provided nobody in the group has finished. The queue returns to the top when a start is cancelled.
5. When the session is complete, select **Done** and open **Session Results** to review or share the recorded times.

Results and their PDFs show times as hours:minutes:seconds.milliseconds, matching the precision used for ranking. The average includes all recorded distances; group by distance to compare athletes over the same course.

You can import a JSON start list or copy the other mode's list from the start-list menu. Both replace the current list; save afterwards to keep the changes.

Enter an optional date of birth as `YYYY-MM-DD`; ages are calculated from the current date. JSON start-list exports contain birth dates rather than ages. Older age-only JSON files are not supported. Upgrading an existing installation removes old age-only athletes and their associated start-list entries and results because their birth dates cannot be recovered.

While the race clock is running, the live screen stays awake. Pressing Back moves the active race to the background; reopen the app to return to it. Elapsed times include time spent in the background. Android may still terminate the app under memory pressure or if it is force-stopped; restoring a live race after process termination is not supported.

### Ending a race early

If you select **End race**, all running timers stop at the same moment. Already stopped times are preserved, current times for started athletes are saved, and athletes who did not start are excluded. If no athlete started, the session is discarded. If saving fails, use **Retry save** before leaving the screen.

> **Important:** Times frozen by an abort are saved as ordinary results, not marked as verified finishes. They can appear in rankings and exported results.

## Install

The app requires **Android 11 (API 30) or newer**. If an APK is available, download it from the repository's [Releases](https://github.com/Tiago-Henriques-tvh/TimerMasterLab/releases) page and install it on your device. You can also build a debug APK from source below.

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

The current Gradle settings include the Android `app` module. Release APKs are configured to use the debug signing configuration; use your own signing setup before distributing production builds.

## Data and privacy

Athletes, start lists, and session results are stored locally on the device. JSON and PDF exports may contain athlete details, so share them only with intended recipients. Diagnostic file logging can be turned off in Settings. The app's [privacy policy](https://www.termsfeed.com/live/6afbc378-f1fa-4b51-8efc-f33599b2c992) is also available there.

---

Created by **Tiago Henriques**.

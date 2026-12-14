# Sloth and Steady

An Android app that builds a running plan for your goal and keeps it honest when life gets in the way.

## What it does

- **One main goal drives the plan.** It can be:
  - **Race time:** 5K to marathon, with a target time or just to finish.
  - **Distance over time:** like 1,000 km this year.
  - **Run regularly:** like 4 runs a week.
  - **Start or return:** a walk-to-run build-up, or coming back from an injury.
- **Side goals** run in their own lane next to it: a distance goal or a weekly habit.
- **Today** shows the session, its pace and a one-tap **Done**. Below it, every goal sits in a lane with a marker: the tick is where you should be today, and the marker shows how far behind or ahead you are, with a plain sentence beside it.
- **The plan adapts.** Miss sessions and the next week repeats or steps back, then catches up safely before the taper. Add a holiday in advance, or an illness afterwards, and it plans around it. Each change comes with one line saying why. If a goal stops being realistic, the app says so and suggests a new target.
- **Home-screen widget** in three sizes, with one-tap Done.
- **Reminders:** today's session in the morning, and an evening check-in with Done and Skipped buttons. Change the times in **You**.
- **Health Connect (optional):** imports runs from Garmin, Whoop, Strava and other apps that write to Health Connect. Read only.

Your data stays on your phone. Nothing is sent anywhere.

## Install

1. On your phone, open the project's **Releases** page and download `SlothAndSteady.apk` from the newest release.
2. Open it. Android asks to allow installing apps from your browser or files app the first time; allow it.
3. Open **Sloth and Steady** and set up your goal.

To add the widget: long-press the home screen → **Widgets** → **Sloth and Steady**.

## Update

Install the new APK over the old one, or let [Obtainium](https://github.com/ImranR98/Obtainium) do it: add the repo's URL and it installs each new release. Your goals, log and breaks stay. Every release is signed with the same key, so updates install in place. If Android ever says the app "conflicts with an existing package", don't uninstall (that deletes your data); ask the person who shared it.

## Requirements

Android 8.0 or newer. Health Connect import needs Android 9 or newer, plus the Health Connect app (built into Android 14 and later).

## For developers

Kotlin and Jetpack Compose, with a Glance home-screen widget. `:engine` is pure Kotlin (the planning logic, no Android imports); `:app` is the Android app.

```bash
./gradlew :engine:test                  # engine unit tests
./gradlew :app:verifyRoborazziDebug     # screenshot tests against the baselines in app/src/test/screenshots/
./gradlew :app:installDebug             # debug build (app.slothandsteady.debug), installs beside a release build
tools/flows                             # Maestro flows in .maestro/ on a running emulator
```

Needs JDK 21 and the Android SDK. CI (`.github/workflows/build.yml`) runs the checks and the flows on every push, and publishes a signed release from `main`.

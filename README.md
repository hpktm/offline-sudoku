# Sudoku (offline Android app)

Unlimited Sudoku in three levels, with no internet permission, ads, accounts or play limits.
Runs on Android 8.0 (API 26) and newer.

- **Easy**: 40-42 clues. **Medium**: 30-32 clues. Both need only singles.
- **Hard**: 25-27 clues, and singles alone will not finish it.
- Puzzles are generated on the phone. Each has one solution and never needs guessing.

## Build

Open this folder in Android Studio and press Run, or with the Android SDK installed:

    ./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest    # tests; screenshots go to app/build/screens

## Code

- `Generator`, `Solver`, `Level`: puzzle creation and difficulty
- `Game`: moves, notes, undo, hints, saving
- `MainActivity`, `GameActivity`, `BoardView`, `Store`: screens and storage

## Before publishing to Google Play

Builds are signed with the test key `app/debug.keystore`. Create your own private key and
replace the `signingConfig` in `app/build.gradle`.

# Sudoku (offline Android app)

Unlimited number puzzles in three levels, with no internet permission, ads, accounts or play limits.
Runs on Android 8.0 (API 26) and newer.

## Sudoku

- **Easy**: 40-42 clues. **Medium**: 30-32 clues. Both need only singles.
- **Hard**: 25-27 clues, and singles alone will not finish it.

## Calcudoku

Fill the grid using arithmetic clues (+, −, ×, ÷). No number repeats in a row or column, and each
outlined group must make its target.

- **Easy**: 4 × 4. **Medium**: 5 × 5. **Hard**: 6 × 6, and it needs harder deductions.

Puzzles for both games are generated on the phone. Each has one solution and never needs guessing.

## Build

Open this folder in Android Studio and press Run, or with the Android SDK installed:

    ./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest    # tests; screenshots go to app/build/screens

## Code

- `Generator`, `Solver`: sudoku creation and difficulty
- `CageGenerator`, `CageSolver`, `Cage`: the same for calcudoku
- `Game`: moves, notes, undo, hints, saving; `SudokuGame` and `CageGame` add each game's rules
- `MainActivity`, `GameActivity`, `BoardView`, `Store`: screens and storage

## Before publishing to Google Play

Builds are signed with the test key `app/debug.keystore`. Create your own private key and
replace the `signingConfig` in `app/build.gradle`.

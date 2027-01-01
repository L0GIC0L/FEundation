# FEundation

[![Build](https://github.com/L0GIC0L/FEundation/actions/workflows/build.yml/badge.svg)](https://github.com/L0GIC0L/FEundation/actions/workflows/build.yml)

An Android study app for the **NCEES FE Electrical and Computer** exam, built with Jetpack Compose and Material 3 (Material You). It is designed for the Pixel Fold and works on ordinary phones too.

## What's in it

| Area | What it does |
| --- | --- |
| **Home** | Exam countdown, readiness estimate, today's goal and streak, daily challenge, "focus next" topics, one-tap mock exams, and shortcuts to every study tool. |
| **Learn** | All 17 knowledge areas from the NCEES spec (July 2020), with question ranges. Each area has study notes, a formula list, flashcards, practice by subtopic, and a 1–5 self-confidence rating. |
| **Practice** | A quiz builder (topics, size, source: all / unseen / missed / saved) in two modes: *Practice* (instant feedback and worked explanation) or *Timed test* (3 min/question, graded at the end). **Weak spots** lists the subtopics where wrong answers cost the most, with practice for them. **Pace** lists those answered right but slower than the exam allows, with sets of five that show a clock for each question. Includes full (110 q, 5 h 20 m) and half (55 q) mock exams weighted by the spec. |
| **Quiz screen** | Single-answer, select-all-that-apply, put-in-order, matching, and numeric-entry questions (graded with a tolerance). Shuffled choices, flag-for-review, question navigator, bookmarks, private notes per question, a **finger/stylus scratchpad** with an eraser and undo that is kept with a saved exam, and a **searchable formula reference** that stands in for the exam's on-screen handbook. |
| **Unfinished sessions** | Save a quiz or mock exam and pick it up later with the clock stopped. One that is open when the app closes is kept as well. |
| **Flashcards** | Spaced repetition (SM-2 style: Again / Hard / Good / Easy), daily new-card limit, per-topic decks, cram mode, and a 14-day due forecast. |
| **Progress** | Exam-weighted readiness, accuracy, streak, a 16-week activity heatmap, score trend, and every topic ranked by *exam weight × weakness*. |
| **Study plan** | Week-by-week plan from your exam date and hours per week; it re-balances as your mastery changes and reserves the final weeks for mocks and review. |
| **Calculators** | Phasor/complex math, number bases and two's complement, Boolean truth tables with Karnaugh maps and the simplest form, three-phase power, transformers and per unit, op-amp gains, second-order step responses, interest factors, decibels, series/parallel, and RLC resonance — for checking your hand work. |
| **Also** | Global search, mistakes list, saved questions, a Pomodoro focus timer that counts toward your streak, an exam-day guide (format, approved calculators, calculator skills, strategy), daily reminder notifications, and backup/restore of all progress to a file in a folder you choose. |
| **Widget** | Days to the exam, today's goal and the streak on the home screen, in the colors of the wallpaper, with a button for ten quick questions. |
| **Settings** | A searchable list with live previews: light, dark or pure black; colors from the wallpaper (Material You), eleven accents or any hue; palettes, contrast and corners; springs that bounce or glide, their speed, and **Reduce motion**. Right and wrong answers keep their green and red in every theme. |

Content: 601 practice questions (347 numeric-entry, 20 to put in order, 22 to match, the rest single-answer or select-all), weighted toward the knowledge areas with the most exam questions, plus 203 flashcards and 206 formulas. Every numeric answer was checked by a calculation in code.

## Screenshots

| Cover screen | Inner screen: Learn | Inner screen: quiz with scratchpad |
| --- | --- | --- |
| <img src="docs/screenshots/cover-learn.png" width="200"> | <img src="docs/screenshots/inner-learn.png" width="320"> | <img src="docs/screenshots/inner-quiz.png" width="320"> |

These were rendered off-device with the fallback color scheme; on a phone the colors follow your wallpaper (Material You).

## Pixel Fold

- **Cover screen**: bottom navigation, single-pane layouts.
- **Inner screen**: navigation rail and two-pane layouts — e.g. topic list beside the topic, and the quiz question beside the scratchpad/reference/notes panel.
- **Fold-aware split**: when the device reports a vertical hinge, two-pane layouts split exactly at the fold.
- **Tabletop posture** (half-open, sitting on a desk): quizzes put the question on the top half and the answer choices on the bottom half.
- **Half open**: the home screen, the progress screen and the settings split at the hinge, so no card lies across it.
- Folding and unfolding keeps your place (no activity restart) and quiz state lives in a ViewModel.

## Build

Requirements: Android Studio (Ladybug or newer) or the command line with JDK 17+ and the Android SDK (platform 37).

```bash
./gradlew :app:assembleDebug        # build the debug APK
./gradlew :app:testDebugUnitTest    # content, logic and screen tests; -Proborazzi.test.record=true saves pictures in app/src/test/screenshots
./gradlew :app:installDebug         # install on a connected device
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### GitHub Actions

`.github/workflows/build.yml` builds the APKs, runs the unit tests and lint on every pull request and on every push to `main` (or on demand from the Actions tab). To get an APK without a computer: open the run on the **Actions** tab and download the `feundation-debug-apk` artifact. It is a zip that contains `app-debug.apk`. Each CI run signs with a fresh debug key, so Android won't install one build over another from a different run. Use **Settings → Back up progress** first, uninstall, install the new APK, then **Settings → Restore from backup**.

### Releasing

Raise `versionCode` and `versionName` in `app/build.gradle.kts` and write what is new to
`fastlane/metadata/android/en-US/changelogs/(versionCode).txt`. Once that is merged into `main`, the workflow Release
tests, builds, signs and publishes it. Changes that leave the version alone release nothing. The secret `RELEASE_KEY`
holds the signing key in Base64. Without it, or with another key than the latest release has, nothing is published.

Get releases from the [latest release](../../releases/latest). They have one private key, so each installs over the one before.

## Editing or adding content

All study material lives in `app/src/main/assets/content/`, one JSON file per knowledge area (`01_math.json` … `17_software.json`) plus `guide.json`. Each file has `notes`, `formulas`, `cards`, and `questions`.

Question shapes:

```jsonc
{"s": "Phasors", "d": 2, "q": "Stem…", "c": ["A", "B", "C", "D"], "a": 0, "e": "Explanation"}           // single answer
{"s": "…", "t": "multi", "q": "…", "c": ["…"], "m": [0, 2], "e": "…"}                                 // select all
{"s": "…", "t": "num", "q": "…", "n": 12.16, "tol": 0.01, "u": "Ω", "e": "…"}                          // numeric, ±1%
{"s": "…", "t": "order", "q": "…", "c": ["first", "second", "third"], "e": "…"}                        // put in order; written in the right order
{"s": "…", "t": "match", "q": "…", "c": ["R", "L", "C"], "r": ["…", "…", "…", "fits none"], "e": "…"}   // match c with r, place by place
{"s": "…", "q": "…", "fig": "V 0,0 0,2 <12 V; R 0,0 2,0 4 Ω; C 2,0 2,2 1 μF; W 0,2 2,2", "c": ["…"], …}     // with a circuit; the parts are in Circuit.kt
```

Text supports light markup: `V_{th}` or `x_1` for subscripts, `x^{2}` for superscripts, and `**bold**`. `s` must match one of the file's `subtopics`. Progress is keyed to the question text, so editing a question's wording resets its history. Run the unit tests after edits; they check every answer key.

What is planned next is in [ROADMAP.md](ROADMAP.md).

## Notes

- Progress is stored locally (DataStore) and included in Android Auto Backup. **Settings → Back up progress** opens the system save screen so you can pick any folder, then saves everything (answers, flashcard schedules, notes, bookmarks, history, settings) there as a JSON file; **Restore from backup** loads it on any device.
- The exam spec, fees, and calculator policy can change. Confirm them at ncees.org.
- FEundation is an independent study aid. It is not affiliated with or endorsed by NCEES. NCEES is a trademark of the National Council of Examiners for Engineering and Surveying.

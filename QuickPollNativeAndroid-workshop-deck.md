---
marp: true
paginate: true
theme: default
size: 16:9
title: QuickPollNativeAndroid Workshop
---

# QuickPollNativeAndroid
## Beginner Workshop Deck

Build a fully offline Android tablet polling app from a boilerplate folder.

Presenter note: This deck is designed for novices. Move slowly, show the file tree often, and keep returning to "what screen are we building now?"

---

# Workshop Outcome

By the end of the session, learners should be able to:

- open an Android project from a boilerplate folder in Android Studio
- sync Gradle and fix the most common setup errors
- understand where Android app structure lives in a simple XML + Kotlin app
- build the main Quick Poll screens step by step
- run the app on an emulator or Android tablet
- explain how votes are stored locally and exported as CSV

---

# What Students Are Building

QuickPollNativeAndroid is:

- a native Android tablet app
- fully offline
- local only, with no server and no browser
- built with XML layouts and one Kotlin activity
- designed for poll setup, voting, results, and CSV export on-device

Key teaching advantage:

- the app is small enough for beginners to understand end to end

---

# Why This Project Works For Novices

- One module: `app`
- One main activity: `MainActivity.kt`
- No backend, login, API, or database server
- XML layouts instead of a large multi-screen navigation stack
- SharedPreferences for local persistence
- Straightforward Gradle setup

Teaching message:

- students do not need to learn all of Android to build something real

---

# Tooling Checklist

Students should have:

- Android Studio installed
- Android SDK Platform 34 installed
- Android SDK Platform-Tools installed
- an emulator or a real Android tablet
- a Google USB driver if they are using a physical Windows device
- enough disk space for Gradle and Android SDK downloads

If running from the command line, also make sure Java 17 is available.

---

# Project Technical Snapshot

This project currently uses:

- Android Gradle Plugin `8.13.2`
- Gradle `8.13`
- Kotlin Android plugin `1.9.22`
- `compileSdk = 34`
- `minSdk = 24`
- `targetSdk = 34`
- Java and Kotlin target `17`

Instructor tip:

- mention these values early so students know which setup mismatches matter

---

# Boilerplate Folder Tour

Open the folder:

- `QuickPollNativeAndroid`

Important files:

- `settings.gradle.kts`
- `build.gradle.kts`
- `gradle.properties`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/layout/activity_main.xml`
- `app/src/main/res/layout/item_option_editor.xml`
- `app/src/main/res/layout/item_vote_option.xml`
- `app/src/main/res/layout/item_result_card.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/java/com/local/quickpollnative/MainActivity.kt`

---

# First Open In Android Studio

Live demo steps:

1. Start Android Studio.
2. Choose `Open`.
3. Select the `QuickPollNativeAndroid` folder.
4. Wait for Gradle Sync to finish.
5. Accept any prompts to install missing SDK components.

What to explain:

- Android Studio reads the Gradle files first
- sync means "download tools, read config, index code"

---

# Common First-Open Issues

If sync fails, check:

- missing Android SDK Platform 34
- missing build tools or platform-tools
- proxy or network restrictions blocking Gradle downloads
- wrong JDK selected in Android Studio
- opening the wrong folder instead of the project root

Fast rescue line:

- "If you can see the `app` module in the Project panel and Gradle Sync is green, you are in good shape."

---

# First Run Goal

Before writing code, get the starter app running.

Run path:

1. Select an emulator or connected tablet.
2. Click `Run`.
3. Confirm the app launches.
4. Show the participant screen.
5. Swipe inward from the right edge to reveal the admin screen.

Teaching moment:

- this hidden admin hotspot is a good example of product behavior living in code, not in a visible button

---

# Suggested Workshop Flow

Use this build order:

1. project configuration
2. app manifest and app entry point
3. resource strings and drawables
4. screen layout shell
5. vote option and result card layouts
6. Kotlin data models
7. view binding with `findViewById`
8. render logic for each screen
9. local storage
10. export and polish

This order keeps the mental model simple: structure first, behavior second, persistence third.

---

# Step 1: Project Configuration

Explain three Gradle layers:

- root `build.gradle.kts`: plugin versions
- `settings.gradle.kts`: repositories and included modules
- `app/build.gradle.kts`: Android app settings and dependencies

Students should notice:

- this is an application project, not a library
- the app uses AndroidX and Material
- `viewBinding` is off, so the app uses `findViewById`

---

# Step 2: App Module Setup

Walk through `app/build.gradle.kts`.

Key ideas:

- `applicationId` is the app package installed on device
- `compileSdk` is the SDK level used to build
- `minSdk` is the oldest supported Android version
- dependencies are intentionally small: Core KTX, AppCompat, Material

Teaching script:

- "This file answers: what kind of app is this, what Android version does it target, and what libraries does it use?"

---

# Step 3: Manifest And Entry Activity

File:

- `app/src/main/AndroidManifest.xml`

Key concepts:

- the app launches into `.MainActivity`
- the activity is marked `exported="true"` because it has the launcher intent filter
- orientation and config changes are handled explicitly
- app theme is attached here

Beginner framing:

- the manifest is the app's registration form with Android

---

# Step 4: Resource Strings

File:

- `app/src/main/res/values/strings.xml`

Why it matters:

- text is centralized
- easier to edit and localize later
- cleaner than hardcoding strings in Kotlin

Point out real app text:

- poll setup labels
- theme labels
- save and export messages
- results text in Korean

---

# Step 5: Main Screen Layout Shell

File:

- `app/src/main/res/layout/activity_main.xml`

This layout contains three major screen containers:

- `adminScreen`
- `participantScreen`
- `resultsScreen`

Also point out:

- `topStatus` for temporary feedback
- `hiddenAdminHotspot` for the right-edge swipe target

Teaching message:

- one activity can still contain multiple screen states

---

# Step 6: Supporting Layouts

The app stays readable by splitting repeated UI into separate XML files:

- `item_option_editor.xml`
- `item_vote_option.xml`
- `item_result_card.xml`

Why this is good workshop material:

- students learn reuse without introducing fragments or RecyclerView too early

Suggested live demo:

- open each file and answer "where does this appear on screen?"

---

# Step 7: MainActivity Structure

File:

- `app/src/main/java/com/local/quickpollnative/MainActivity.kt`

Show the class in layers:

- view references
- app state
- `onCreate`
- setup methods
- render methods
- event handlers
- persistence helpers
- data models at the bottom

Teaching message:

- the class looks long, but it is mostly grouped into predictable responsibilities

---

# Step 8: Binding Views

In `bindViews()`, students see `findViewById` in action.

Why this matters:

- it connects XML IDs to Kotlin code
- it builds confidence in how UI code is wired
- it is easier for beginners to read than introducing multiple abstractions at once

Good instructor question:

- "What breaks if the XML ID changes but the Kotlin lookup does not?"

---

# Step 9: Button Setup And User Actions

In `setupButtons()`, the app wires behavior to taps and gestures.

Examples to highlight:

- add option
- save poll
- export CSV
- share CSV
- theme switching
- hidden swipe to reveal admin

Teaching message:

- Android UI is event driven: screens change because users do something

---

# Step 10: Data Model

The app stores poll data in two simple classes:

- `PollState`
- `PollOption`

Good beginner ideas to highlight:

- a poll has a title, prompt, and list of options
- an option has an ID, label, optional image, and vote count
- model classes make the rest of the app easier to reason about

Optional classroom prompt:

- ask students to describe the app state in plain English before reading the code

---

# Step 11: Local Persistence

QuickPoll stores data with SharedPreferences.

Why that is a good beginner choice:

- no database setup
- survives app restarts
- enough for a local workshop app

Code ideas to point out:

- `prefs`
- `persistPollState()`
- `loadPollState()`
- JSON conversion with `JSONObject` and `JSONArray`

---

# Step 12: Rendering The Admin Screen

The admin screen lets the presenter:

- edit the poll title
- edit the prompt
- add or remove options
- attach images
- choose a display theme
- save a fresh poll and reset votes

Important teaching point:

- the editor does not magically save while typing; the app collects values and saves on confirmation

---

# Step 13: Rendering The Participant Screen

The participant screen displays:

- the title
- the prompt
- the available vote options

Nice concept for novices:

- the code adapts layout based on the number of options
- two options become a side-by-side layout
- more options become a vertical list

That is a strong example of layout logic driven by app state.

---

# Step 14: Recording A Vote

The `recordVote()` flow is a very teachable mini-pattern:

1. find the selected option
2. increase its vote count
3. remember the last selected option
4. save the updated state
5. rerender summary and results
6. show the results screen

Teaching line:

- "A lot of app logic is just update state, save state, redraw UI."

---

# Step 15: Results Screen And Countdown

The results screen teaches several useful ideas:

- computing totals and percentages
- rendering result cards dynamically
- highlighting the last selected option
- using a `Handler` and `Runnable` for countdown behavior
- returning automatically to the voting screen

This is a good place to explain UI feedback loops.

---

# Step 16: Exporting Results

The app can save or share results as CSV.

Useful beginner concepts here:

- create a file name
- build CSV text safely
- write to Downloads with `MediaStore`
- share with an Android intent

Why this matters in the workshop:

- students see the app produce an artifact outside the app itself

---

# Step 17: Themes And Polish

The app includes two visual themes:

- `OFF_WHITE`
- `DARK_BLUE`

Teach students that polish still has structure:

- theme values live in one enum
- drawables define repeated visual styles
- `applyDisplayTheme()` updates the whole UI consistently

Good stretch goal:

- ask students to design and add a third theme

---

# Hands-On Checkpoints

Pause after each checkpoint:

- project opens and syncs
- app launches
- participant screen shows default poll
- right-edge swipe opens admin
- saving a new poll works
- tapping an option records a vote
- results screen appears then returns to vote
- CSV export succeeds

This reduces panic because students know exactly what "working" looks like.

---

# Common Beginner Errors In This Project

- editing the wrong XML file
- forgetting to update IDs after renaming a view
- placing text directly in layout XML instead of `strings.xml`
- breaking JSON save or load by changing model fields carelessly
- changing the package path without updating the manifest
- confusing `compileSdk` with `minSdk`
- expecting data to reset automatically after each app restart

Instructor move:

- normalize these mistakes as part of learning Android

---

# Suggested 90-Minute Workshop Agenda

- 10 min: tool setup and project opening
- 10 min: boilerplate tour
- 15 min: layout structure and XML
- 15 min: `MainActivity.kt` walkthrough
- 10 min: state and persistence
- 10 min: results and export
- 10 min: learner rebuild or guided exercise
- 10 min: troubleshooting and recap

If the group is slower, cut stretch goals before you cut the first successful run.

---

# Rebuild Exercise

After the walkthrough, ask learners to rebuild one feature from memory:

- add a new button
- add a third poll option
- change the default title and prompt
- add one more status message
- add a third theme or a reset button

Why this works:

- it turns passive watching into active understanding

---

# Presenter Prep Before The Workshop

Prepare these in advance:

- one machine with the project already synced
- one emulator snapshot or one real tablet ready
- a backup ZIP of the project boilerplate
- screenshots of each app state in case live demo fails
- a short list of known fixes for SDK and Gradle issues

Best safety habit:

- keep one untouched boilerplate copy and one live-teaching copy

---

# Closing Message

The most important beginner win is not memorizing Android.

It is learning that an app can be understood as:

- files
- state
- screens
- events
- persistence

QuickPollNativeAndroid is a strong workshop project because all five are visible in one small codebase.

---

# Appendix: File Map To Show On Screen

```text
QuickPollNativeAndroid/
  build.gradle.kts
  settings.gradle.kts
  gradle.properties
  app/
    build.gradle.kts
    src/main/
      AndroidManifest.xml
      java/com/local/quickpollnative/MainActivity.kt
      res/layout/activity_main.xml
      res/layout/item_option_editor.xml
      res/layout/item_vote_option.xml
      res/layout/item_result_card.xml
      res/values/strings.xml
      res/values/colors.xml
      res/values/themes.xml
      res/drawable/
```

Use this slide whenever the group loses track of where they are.

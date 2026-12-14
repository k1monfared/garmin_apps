# Metronome Option Groups Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Options that appear and disappear in the metronome phone app are grouped in a quiet block and move in with a short fade and expand, so they are easy to follow.

**Architecture:** Two small composables in `ui/Components.kt`. `Reveal` wraps `AnimatedVisibility` with the fade plus expand timings. `OptionGroup` wraps `Reveal` and draws a tinted block with a thin left rule. `SoundSettings` and `EditorScreen` use them. Timings live in one object so a unit test can pin them.

**Tech Stack:** Kotlin, Jetpack Compose Material 3 (BOM 2026.12.00), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-14-k1-app-family-design.log`, section "Appearing and disappearing options".

## Global Constraints

- Work in `android/` of this repo. The working tree already has uncommitted changes by the owner in `Components.kt` and `EditorScreen.kt`. Do not revert them and do not commit them as your own. Ask the owner to commit or stash first, or stage only your hunks with `git add -p`.
- Fade plus expand, about 200 ms in and a bit quicker out. Nothing else on screen moves.
- Use `AnimatedVisibility`, not an alpha animation, so hidden content leaves the composition for screen readers.
- No new UI elements beyond the grouping block and the animation. No emojis. No colors outside `MaterialTheme.colorScheme`.
- Commit messages carry no Co-Authored-By and no Claude-Session lines (owner rule saved in memory).
- Run `./gradlew testDebugUnitTest` before every commit. The owner does the final push.

## Review Focus

- Turning Sound off while a dropdown menu is open: the menu must not be left floating (close it on hide).
- Rapid toggling on and off: the animation must reverse cleanly with no stuck half-open block.
- Font scale 200 percent: the left rule and tinted block must grow with the content, not clip it.
- TalkBack: hidden groups must not be announced, shown groups must keep their existing content descriptions.
- System animations turned off: content must still appear and disappear correctly.

---

### Task 1: Motion constants and the `Reveal` and `OptionGroup` composables

**Files:**
- Create: `app/src/main/java/com/k1monfared/metronome/ui/OptionMotion.kt`
- Test: `app/src/test/java/com/k1monfared/metronome/OptionMotionTest.kt`

**Interfaces:**
- Produces: `object OptionMotion { const val ENTER_MS: Int; const val EXIT_MS: Int }`
- Produces: `@Composable fun Reveal(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit)`
- Produces: `@Composable fun OptionGroup(visible: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)`

- [ ] **Step 1: Write the failing test** `OptionMotionTest` with `exitIsQuickerThanEnter` (`EXIT_MS < ENTER_MS`) and `bothAreShort` (both between 100 and 250 inclusive).
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*OptionMotionTest*'`. Expected: FAIL, unresolved reference `OptionMotion`.
- [ ] **Step 3: Create `OptionMotion`** with `ENTER_MS = 200` and `EXIT_MS = 150`.
- [ ] **Step 4: Implement `Reveal`** as `AnimatedVisibility` with `fadeIn(tween(ENTER_MS)) + expandVertically(tween(ENTER_MS))` and `fadeOut(tween(EXIT_MS)) + shrinkVertically(tween(EXIT_MS))`, using the default ease curves.
- [ ] **Step 5: Implement `OptionGroup`** as `Reveal` around a `Column` with `Modifier.fillMaxWidth().background(colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).drawBehind { thin rule on the left edge, 2.dp wide, colorScheme.outlineVariant }.padding(start = 12.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)` and `verticalArrangement = Arrangement.spacedBy(8.dp)`. Read the colors from `MaterialTheme` before `drawBehind`.
- [ ] **Step 6: Run** the test again. Expected: PASS. Run `./gradlew assembleDebug`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 7: Commit** `OptionMotion.kt` and the test only. Message: `android: option group and reveal motion`.

### Task 2: Use the groups in the sound settings

**Files:**
- Modify: `app/src/main/java/com/k1monfared/metronome/ui/Components.kt` (function `SoundSettings`, currently around lines 100-120)

**Interfaces:**
- Consumes: `OptionGroup(visible, content)` from Task 1.

- [ ] **Step 1: Replace `if (sound.beeps) { ... }`** with `OptionGroup(sound.beeps) { ... }`. Keep the two `Dropdown` calls and the watch note exactly as they are.
- [ ] **Step 2: Replace `if (sound.vibrates) { ... }`** with `OptionGroup(sound.vibrates) { ... }`, keeping the "Vibration strength" label and the `Choice`.
- [ ] **Step 3: Close open dropdown menus on hide.** In `Dropdown`, add `LaunchedEffect`-free handling: since the whole group leaves composition, `open` state is dropped with it. Confirm by reading that `Dropdown` keeps `open` as local `remember` state, so no change is needed. Record the result in the commit message.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest assembleDebug`. Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5: Manual check on the owner's phone.** Install the debug build, toggle Sound and Vibrate on and off, quickly and slowly, and confirm the block fades and expands, the content below slides, and nothing else moves. Repeat with Settings, Accessibility, "Remove animations" on (content must appear and disappear, instant is fine) and with font size at maximum.
- [ ] **Step 6: Commit** only your hunks. Message: `android: group sound options and animate them in and out`.

### Task 3: Move and animate "Land on the beat"

**Files:**
- Modify: `app/src/main/java/com/k1monfared/metronome/ui/EditorScreen.kt` (the `Column` body and `LandOnBeat`)

**Interfaces:**
- Consumes: `Reveal(visible, content)` from Task 1.

- [ ] **Step 1: Move** the `LandOnBeat` call to after the `Section("Feedback on this phone") { ... }` block.
- [ ] **Step 2: Replace** `if (activeBeat >= 0) LandOnBeat(vm)` with `Reveal(activeBeat >= 0) { LandOnBeat(vm) }`. No rule or tint here, since it is a section and not a group under a toggle.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest assembleDebug`. Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 4: Manual check.** Start and stop playback and confirm that "Land on the beat" fades in at the bottom and nothing above it moves. Scroll to the bottom while it is hidden and confirm no jump when it appears.
- [ ] **Step 5: Commit** only your hunks. Message: `android: land on the beat moves below feedback and animates`.

### Task 4: Record the pattern for the other apps

**Files:**
- Modify: `android/decisions.log` (append, loglog format)

- [ ] **Step 1: Append** a decision entry with the timings, the tinted block with a left rule, the placement rule (new things appear below their trigger, never above), and the test steps from Task 2. Use commas and colons only.
- [ ] **Step 2: Commit.** Message: `android: record the option group pattern`.

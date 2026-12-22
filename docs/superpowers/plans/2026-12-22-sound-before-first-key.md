# Sounds before the first key press — implementation plan

**Goal:** a Play is heard at once when the browser allows it, and otherwise at the player's next key press, click or touch.

**Spec:** `docs/superpowers/specs/2026-12-22-sound-before-first-key-design.md`

## Task 1: harness (RED)
- `.superpowers/sound-gate/harness.js` (git-ignored): extracts `BOOTSTRAP_SCRIPT` from `SoundPlayer.java`, serves a
  page with a generated WAV tone, runs Chromium (`--autoplay-policy=document-user-activation-required`) and records
  every `Audio` the script creates.
- Cases: `playsAtOnceAfterAnEarlierClick` (click, then install the script, then play), `refusedPlayStartsAtTheNextKey`,
  `stopDropsAWaitingCopy`, `stopAllDropsAWaitingCopy`, `aSoundThatWasNeverRefusedStillStops`.
- Expected against today's script: the first two fail, the rest pass.

## Task 2: script (GREEN)
- `SoundPlayer.BOOTSTRAP_SCRIPT`: drop the `unlocked` flag; on `NotAllowedError` keep the copy waiting; a listener on
  `keydown`, `pointerdown`, `touchstart` (capture, not once) starts all waiting copies; `stop`/`stopAll` drop them.
- Rename `armFirstInteractionGate()` to `installScript()`; update `SoundPlayerTest`'s test name and its javadoc.
- Harness: all cases pass. Full Maven suite: same count as the last run of `main` (3231).

## Task 3: docs
- Handbook 11a (the Note on browsers), spec 07 or 04 wherever the skipping is described, `AGENTS-engine.md` if it says
  so, CHANGELOG (Changed).
- Commit on `feature/sound-before-first-key`.

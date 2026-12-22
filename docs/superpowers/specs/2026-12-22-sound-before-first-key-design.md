# Sounds before the player's first key press — design

## Why
A Play in the opening room was always silent: the play screen dropped every Play that came before the player's first
key press, click or touch on that screen (design of 2026-11-05, "no retry, no queueing"). The owner's game
"Murder at Ravenmoor Hall" wanted a song on arrival and had to move the Play into its `start` command. The owner wants
opening sounds to work.

## Goal
- A Play is heard at once whenever the browser allows it. In particular the click on **Run Adventure** counts: the app
  never reloads the page on the way to the play screen, and browsers remember an interaction for the whole page.
- A Play the browser refuses is not lost: it starts at the player's next key press, click or touch.
- A Play with 0, leaving the play screen, the end of the game and a restart cancel a waiting sound, as they stop a
  playing one.

## Non-goals
- No "press a key to begin" screen; the game's opening stays as it is.
- Sounds stay out of saved games.
- No change for authors apart from the handbook's text.

## Approaches
1. **Count the interaction the page already has** (the click on Run Adventure). On its own, the sound is still skipped
   after a reload or a direct link.
2. **Play late instead of never**: a refused Play waits for the next key press. On its own, the opening sound is always
   a moment late, even where the browser would have allowed it.
3. **A start screen** before the opening description: always on time, but an extra step in every game.

The owner chose **1 and 2 together**.

## How
Only the small script `SoundPlayer` installs in the page changes:
- It no longer keeps its own "has the player interacted yet" flag. It simply asks the browser to play. This covers
  approach 1 more exactly than asking `navigator.userActivation`: the browser that will refuse or allow is the judge,
  and Safari's rules differ from the others'. (Builder's call.)
- If the browser refuses (`NotAllowedError`), that copy waits. On every key press, click or touch the script starts the
  waiting copies again, from inside that event, which is what Safari requires. A copy refused again keeps waiting.
- A stop of that sound, and `stopAll`, drop waiting copies.

## Testing
The script runs only in a browser, and the project has no JavaScript tests. A harness under `.superpowers/sound-gate/`
(git-ignored) loads the script from `SoundPlayer.java` into a page in Chromium with the autoplay rule of real browsers
and checks: played at once after an earlier click; refused at first, then started by a key press; a stop and a stopAll
drop a waiting copy. The Java tests keep checking what the Java side sends. The owner tries the opening song in Safari.

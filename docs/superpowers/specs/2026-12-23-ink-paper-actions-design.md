# INK and PAPER actions — design

Status: approved by the owner on 2026-12-23.

## Why
The owner wants authors to set the colours of a running game, as PAW's `INK n` and `PAPER n` do: INK colours all output
from now on, PAPER colours the background.

## Goals
- Two new actions, **Ink** and **Paper**, usable wherever actions are.
- An author picks a colour by name, with a colour picker, or by typing a hex value; **Default** undoes the action.
- The colours in force are saved and restored with the game.

## Non-goals
- No BORDER, FLASH or BRIGHT, and none of PAW's colour numbers.
- No calculated colours, no colours from variables, no condition on a colour.
- No start colour in the adventure's settings: a Workflow I entry of the opening room can set it.
- No colours for single words inside a message.

## Approaches
1. **Actions** (chosen by the owner): own editor and checked input, PAW's style, and the colour changes exactly where the
   action stands. Costs two actions and two fields in the saved game.
2. **Variables** `INK` and `PAPER`: less work, saved automatically, can be calculated. But black (`000000`) is 0, the
   value of an unset variable; any number is accepted; and the screen would read it only once per turn.

Values: hex with named shortcuts (chosen by the owner) over decimal (unreadable) and PAW's 0-9 (few, to be memorised).

## What the player sees
- **Ink** colours everything the game writes from that point on: messages, descriptions, system messages and the
  question for the next input. Text already on the screen keeps its colour.
- **Paper** colours the whole play area at once: behind all text, older text included, and behind the picture (the
  owner's decision). The picture itself is not tinted: the paper shows in the space around it and through its
  transparent parts. If a turn sets the paper twice, the last one counts.
- A new or restarted game begins with both on Default.

Decided with the design:
- **Default ink on a coloured paper is black or white**, whichever is easier to read. Setting only Paper is therefore
  always readable. This text follows the paper: it changes when the paper does.
- **The player's own lines use the ink in force** when they are entered, so they stay readable on a coloured paper.
- **The input box and the Back button** keep the app's look.
- **A colour change inside a turn starts a new message bubble**, as a message with its own font does. Setting the colour
  already in force does not.

## What the author sees
One **Colour** field in each editor, required, with a preview:
- It offers Default and PAW's eight colours: Black `#000000`, Blue `#0000FF`, Red `#FF0000`, Magenta `#FF00FF`,
  Green `#00FF00`, Cyan `#00FFFF`, Yellow `#FFFF00`, White `#FFFFFF`.
- It also accepts a typed `#1A2B3C` or `1A2B3C`, in upper or lower case. Anything else is refused with a message.
- A small colour swatch beside it opens the browser's own colour chooser (`<input type="color">`), where the author picks
  a shade by eye; the choice fills in the same field. Whether it also has a pipette depends on the browser.
- Command lists show `INK RED`, `PAPER #1A2B3C` or `INK DEFAULT`: the name when the value has one.

**No contrast warning.** I had suggested one, but an editor sees one action and cannot know which other colour will be
in force. Instead, the Ink preview shows the colour on a light and a dark background, and a hint recommends setting Paper
too, because players can switch between light and dark mode.

## How
- **Data:** `InkActionData` and `PaperActionData` (`action.Ink`, `action.Paper`) with one text field, `colour`: `DEFAULT`
  or `#RRGGBB` in upper case. Names are only an editor convenience and are never stored. One small class owns the names,
  the parsing and the black-or-white choice.
- **Checking:** the mapping treats a missing colour as Default and rejects a malformed one with a
  `ConfigurationException`, as SystemMsg does for an unknown message. Only a checked value may reach the page's CSS.
- **State:** nullable `ink` and `paper` in `GameContext` and `GameSnapshotData`; `null` is Default, which also covers
  older saves.
- **Ink in the text:** a turn's text is joined into one string before it is shown. So `InkAction` sets the state and also
  returns a marker, a private-use character sequence like those in `FontMarkup`. It returns `continuesLine() == true`, so
  it adds no line break of its own. `FontMarkup` learns to split by font **and** ink, and `strip` removes both markers.
- **Paper** sets the state only. The run view reads it after each turn, as it does the picture, and sets it as the
  background of `playSection`, which holds both the picture and the text; neither may cover it with a background of
  its own.
- **Load** must put a marker for the restored ink in front of its text; otherwise "loaded" and the room description
  would still have the old colour.
- **Run view:** it starts a turn's text in the ink in force when the turn began, follows the markers, and shows the
  question in the ink in force at the end. `MessageListItem` accepts CSS classes but no inline style, so each ink used
  gets a class such as `run-ink-ff0000`, and the view adds its rule to a `<style>` element of its own.

### Known limit
When a later action of the same command fails, the engine shows only the failure text (existing behaviour). A marker
before it is lost too: the failure text keeps the old colour, and the new ink applies from the question on.

## Testing
- **Unit:** parsing, names and black-or-white choice; both actions; mapping, including missing and malformed colours;
  splitting and stripping with font and ink together; capture and restore, including a save without the new fields.
- **Through `GameLoop.processCommand`:** text before and after an Ink in one command; Ink in Workflow I, Workflow II and
  a Sub-workflow; an Ink with no text after it; an Ink followed by a failing action; Load.
- **Browserless view tests:** both editors; bubbles, classes and the background with and without a picture in the
  run view; restart back to Default.
- **By eye:** light and dark mode, a narrow and a transparent picture, in Safari as well.

## Documentation
`CHANGELOG.md`; specs 03, 04 and 07; the author handbook's Appendix A and Chapter 12 (the play screen).

## Size
A small-to-medium feature: two simple actions; most of the care goes into the ink markers and the run view.

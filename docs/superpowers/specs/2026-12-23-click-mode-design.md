# ClickMode action — design

Status: approved by the author. Date: 2026-12-23.

## Intent

The picture of the running game always accepts clicks (see `2026-10-18-clicked-condition-design.md`). The new action
**ClickMode**, akin to PictureMode, lets the author decide: ON accepts clicks in the picture area, OFF ignores them.

## Behaviour

- Two values, `ON` and `OFF`; no DEFAULT. **A game starts with OFF** (the author's decision).
- The action tells nothing and holds until another ClickMode changes it, across locations. It is part of a saved game;
  a save from before it existed loads as OFF.
- OFF: a click is ignored completely. No SM6, no turn, Workflow II does not run, a running countdown (Time action)
  carries on. Typing and the pictures are not affected.
- ON: clicks work as before, including SM6 on a miss. The mouse pointer is a hand over the picture.

## Consequence

Adventures that already use a Clicked condition need a ClickMode ON (for example in Workflow I) to react to clicks again.
They are not changed automatically.

## Approaches

- **Check in the run session, and the play screen follows it (chosen).** The engine side decides; the screen asks it
  before playing a click, so that an ignored click neither prints a prompt nor restarts the countdown.
- Check in the play screen only: smaller, but any other caller of the session could still click.

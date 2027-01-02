# 12. Testing & Running your adventure

Everything you've built comes together here: a live, playable session of
your adventure, right in the browser.

## Three doors, one room

You can reach the exact same play screen three different ways, and which
one you use only changes where **Back** takes you afterward and whether the
page title says "Test" or "Playing":

| You click… | From… | Back returns you to… | Page title |
|------------|-------|------------------------|------------|
| **Test** | The [Adventure Editor](04-the-adventure-editor.md) | The Adventure Editor | *"Test: {your title}"* |
| **Run Adventure** | [Your Adventures](03-your-adventures.md) | Your Adventures | *"Test: {your title}"* |
| **Run Adventure** | A Player's library (any role assigned as a player, including yours) | The Player's library | *"Playing: {your title}"* |

There is no functional difference between "testing" and "running" — it's
the identical engine, identical screen. "Test" is just the shortcut you
reach for while you're mid-edit; "Run Adventure" is the same thing from
your adventure list, or how a Player experiences your finished work.

![A diagram showing three launch points — Test on the Adventure Editor, Run Adventure on Your Adventures, and Run Adventure in a Player's library — all opening the same play screen, with Back returning to whichever one you came from](../images/diagrams/test-gate-flow.svg)

## Before Test unlocks

Recapping from [Chapter 4](04-the-adventure-editor.md): **Test** stays
disabled until your adventure is saved, has no pending unsaved edits, and
has a start location. If it's greyed out, its tooltip tells you why.

**Run Adventure** on Your Adventures / a Player's library also needs
a selected row, and the selected adventure must have a start location (the
tooltip says so when it doesn't).

## The play screen

A scrolling transcript above a single text input. The moment the screen
opens, it automatically runs `look` for you, so the first thing you see is
your starting location's description, spoken by **Narrator**. From then on,
whatever you type is echoed into the transcript under your own username,
and the game's response appears as the next Narrator line.

The transcript and the text input use the adventure's **Run Font**, chosen in the
[Adventure Editor](04-the-adventure-editor.md#the-fields). Adventures that never
picked one keep the application's normal font. A clean look (*Inter*, *Lora*), a
fantasy one (*MedievalSharp*, *Cinzel*), a futuristic one (*Oxanium*, *Asimovian*, *Audiowide*, *Share Tech
Mono*), a blackletter one (*UnifrakturMaguntia*), a typewritten or old-print one (*Special Elite*, *Courier Prime*, *IM Fell
English*) or a handwritten one (*Caveat*, *Carattere*, *Island Moments*) is a per-adventure choice. A [message](10-messages.md) can also have a
font of its own, which then wins over the Run Font for that message only, within
the same transcript entry. The buttons, the picture panel and every
editor screen always keep the standard font.
The fonts are bundled with the application, so they look the same on every
player's machine and need no internet connection. Characters outside the Latin
alphabet (for example Cyrillic or Greek) are drawn in a system font instead.

When the current location (or a **Picture** action) has a [picture](11-pictures.md)
to show, a picture panel appears above the transcript, scaled to fit. It
updates after every command and disappears when there's nothing to show.
You can click the picture: the game then runs Workflow II with the cell you hit, see
[Clicking the picture](09-workflow.md#clicking-the-picture). If the adventure uses a
**Time** action, the game also moves on when you do nothing for a while, see
[When the player does nothing](09-workflow.md#when-the-player-does-nothing).

**Back**, above the transcript, exits the session — see the table above for
where it sends you.

### Colours

Two actions change the colours of the play screen, as in PAW:

- **Ink** colours everything the game writes from then on. Text already in the transcript keeps its colour. If the
  colour changes in the middle of a turn, the rest of the turn appears as a separate entry.
- **Paper** colours the background behind the transcript and the picture, all of it at once. A picture that fills the
  whole width hides it, except where the picture is transparent.

What you type is shown in the current ink, too. The input box and the **Back** button keep their normal look.

**Default** takes a colour back. On a coloured paper the default ink is black or white, whichever is easier to read, so
a Paper alone is always readable. An Ink alone is not: players can switch between light and dark mode, so set a Paper
with it.

To begin a game in colour, put Paper and Ink into a [Workflow I](09-workflow.md) entry of the opening room. The
room's description is told first, so it still has the default ink. The colours are part of a saved game.

If a later action of the same command fails, its message still appears in the old ink; the new one starts with the
next question.

## What you can type

The engine adds no words of its own to the game (apart from the save/load
slot numbers). `look`, `inventory`, `help`, `quit` and the rest are
understood only if your [vocabulary](07-vocabulary-and-words.md) contains
them, and what they do comes from the
[Responses](09-workflow.md#responses-a-fallback-for-a-typed-command) you've written for them — see
[Looking, inventory, help and quit](07-vocabulary-and-words.md#looking-inventory-help-and-quit)
for a basic set. A word without a Response answers *"I can't do that."*; an unknown word is simply ignored.

Everything is driven by what you've actually built: `take`,
`drop`, `wear`, and `remove` only work on items you've marked
containable/wearable, and any custom verbs only work where you've built
[commands](08-commands-actions-and-conditions.md) or
[exits](05-locations-and-exits.md#exits) for them.

### Chaining commands, and "it"

You can string several commands into one line with **`and`**, **`then`**, or
a full stop:

```
take lamp and light it. go north
```

Each piece runs in order. If one of them fails or isn't understood, the rest
of the line is abandoned. A piece with no verb of its own borrows the verb
from the piece before it (`take lamp and sword`), but never from an earlier line:
just `lamp` is answered with *"I was not able to understand any of that…"*. And **`it`** refers to the
last thing you mentioned (`examine key. take it`). These need a Conjunction word
(`and`, `then`) and a Pronoun word (`it`) in your vocabulary.

> **Note:** `save` and `load` are **not** available inside a test/run
> session. A session here is scoped to one adventure, played start to
> finish in one sitting — it's meant for trying things out and giving
> Players a straightforward play experience, not for a long-running,
> resumable game.

## Quitting

Typing `quit` (or `exit`/`bye`) ends the session — you'll see a farewell
line and the text input disables itself. It does **not** automatically
navigate you anywhere; click **Back** when you're ready to leave.

## What's next

[Chapter 13](13-tips-and-current-limits.md) rounds up honest notes on
what's still rough — worth a skim before you build something around a
screen that isn't quite finished yet.

# 11. Pictures

A **Picture** is an image you upload to your adventure so players see it next
to the text. During play, the current picture appears in a panel above the
transcript; when there's no picture to show, the panel simply isn't there.

You can attach a picture to a location (its **default picture**), or show any
picture at a chosen moment with a **Picture** action. Both are covered below,
after the screens where you manage the images themselves.

## The pictures list

**Pictures** on the [Adventure Editor](04-the-adventure-editor.md) opens a
list of your adventure's pictures — a running **Pictures: N** count, plus
**Edit Picture** (enabled once you select a row), **Create Picture**, and
**Back** on the left; a **Find picture** search field (filters by name) and the
grid itself on the right. The grid shows a small **Preview** of each image, its
**Name**, and **Used** — how many places currently show it. With no pictures
yet it reads *"No pictures found. Upload some to bring locations to life."*

Double-click a row to edit it, or right-click for **Edit**, **Find Usage**, and
**Delete**.

**Delete** is refused while the picture is still in use: instead of the
confirmation dialog you're shown the list of places that use it, so you can
clear them first. A picture counts as used when it is a location's default
picture or the adventure's [world map](05-locations-and-exits.md#the-world-map),
or when a **Picture** or **Overlay** action uses it anywhere — in a location's
commands or exits, in an item's commands (whether the item lies in a location
or is carried in the player's pocket), or in any of the three
[workflow](09-workflow.md) lists. An unused picture asks for confirmation and
is then removed for good.

## The picture editor

| Field | Notes |
|-------|-------|
| **Name** | Required. A label for you — it's what you pick in the **Default Picture** and **Picture** drop-downs. It doesn't have to be unique. |
| **Upload** | One image: **PNG, JPEG or WebP**, **smaller than 2 MB**. A preview appears as soon as the upload succeeds. |

The preview has the same 20 × 20 grid over it as the [world map](05-locations-and-exits.md#the-world-map), so
you can see where the area of a [**Clicked** condition](09-workflow.md#clicking-the-picture) lies. Move the mouse
over the picture and the cell under it is highlighted; click a cell and a message tells you its position, for
example *"Location 7 : 3"*: **X** (the column, counted from 0 at the left) is 7 and **Y** (the row, counted from 0 at
the top) is 3. The cells cover the picture exactly as in the running game.

Adventure Builder looks at the file's actual contents, not its name. A file
that merely *ends* in `.png` but isn't really a PNG, JPEG or WebP image is
refused with *"The uploaded file is not a recognized PNG, JPEG, or WebP
image."*. One that's too large (over 2 MB) is refused with *"File is Too
Big."*.

The usual [Cancel / Reset / Back / Save bar](05-locations-and-exits.md#the-standard-editor-button-bar)
applies. **Save** stays disabled until the picture has a name **and** an image,
and something has changed — so you can't save a picture without an image. A
freshly uploaded image is only *staged* until you press **Save**; **Reset**
throws it away. To replace the image of an existing picture, open it and upload
a new file. Leaving with an unsaved name or a staged upload asks for
confirmation first.

## Showing a picture

There are three ways, and they work together.

### A location's default picture

The [location editor](05-locations-and-exits.md#the-location-editor) has an
optional **Default Picture** drop-down listing your adventure's pictures by
name. A location with a default picture shows it to the player like this:

| When | What happens to the picture |
|------|-----------------------------|
| The player arrives at the location **for the first time** | The default picture is shown. |
| The player arrives at it **again** | No picture is shown, and whatever was showing is **cleared** — the panel disappears. |
| The player types `look` (or `l`, `desc`) | The default picture is shown, **every** time. |

That is the **DEFAULT** behaviour; the [PictureMode action](#the-picturemode-action) changes it.

> **Note:** A location's picture is only shown if the player can see. If the
> location is too dark, there's no picture. "Too dark" means the location's
> **Lighting (Lumen)** plus the light of every lit item — lying in the room *or*
> carried in the pocket — adds up to less than **10**. A location's default
> lighting is 50, so this only affects places you've deliberately made dark; a
> lit lamp in the player's pocket brings the picture back.

### The Picture action

A **Picture** action ("Show a picture to the player until the next move, look,
or picture action") shows one picture of your choice at that moment. Add it to
any command's list of actions like any other action (see
[Chapter 8](08-commands-actions-and-conditions.md)) — in a location or item
command, an exit, or a [Workflow I, Workflow II or Response](09-workflow.md)
entry. Pick the picture from the required **Picture** drop-down; in the
command's action list it appears as `PICTURE <name>`.

The picture stays up until the player moves to another location, looks, or a
different Picture action runs.

> **Tip: show a picture on every arrival, not just the first.** Set the
> picture mode to **ON** (see below). For one location only, add a
> **Workflow I** entry ([Workflow I](09-workflow.md#workflow-i-runs-when-a-location-is-described))
> with a **Player At** precondition for the location and a **Picture** action.
> Workflow I runs *after* the location's own picture has been set, so
> yours wins — and it comes back on every visit.

### The PictureMode action

A **PictureMode** action ("Decide when a location's picture is shown on
arrival") takes one argument, picked from the required **Mode** drop-down. It
changes the rule in the table above for every location from then on, until
another PictureMode action runs; in the command's action list it appears as
`PICTUREMODE <mode>`. A game starts in **DEFAULT**.

| Mode | When the player arrives at a location |
|------|---------------------------------------|
| **ON** | The location's default picture is shown on **every** arrival, however often the player has been there. |
| **OFF** | No picture is shown on arrival, and whatever was showing is **cleared**. |
| **DEFAULT** | The default picture is shown on the **first** arrival only; on later arrivals the picture is cleared. |

In every mode a `look` shows the location's default picture and a **Picture**
action shows its own, and a location too dark to see never shows its picture.
The mode is part of a saved game; a game saved before the action existed loads
in DEFAULT.

## The ClickMode action

A **ClickMode** action ("Decide whether the player can click the picture") takes one argument, picked from
the required **Mode** drop-down. It holds everywhere until another ClickMode action runs; in the command's
action list it appears as `CLICKMODE <mode>`. A game starts with **OFF**.

| Mode | When the player clicks the picture |
|------|------------------------------------|
| **ON** | The click is a turn and runs [Workflow II](09-workflow.md#clicking-the-picture), where a **Clicked** condition can answer it. The mouse pointer over the picture is a hand. |
| **OFF** | Nothing happens: no answer, no turn, and a running **Time** countdown carries on. |

To allow clicks from the start of the game, put a ClickMode **ON** into a
[Workflow I](09-workflow.md#workflow-i-runs-when-a-location-is-described) entry: it already runs when the opening
location is described. With a **Player At** precondition you can switch clicks on in one location, but they
stay on when the player leaves, until a ClickMode **OFF** runs. The mode is part of a saved game; a game saved before
the action existed loads with clicks off.

## Laying a picture over another (the Overlay action)

An **Overlay** action lays one of your pictures over a part of the picture
on show, for example an open door over the closed one the player just
[clicked](09-workflow.md#clicking-the-picture). Add it to any command's list
of actions like any other action. It takes:

| Field | Notes |
|-------|-------|
| **X** | The column where the area starts, 0 at the left to 19 at the right, on the same 20 × 20 grid as the [picture editor](#the-picture-editor) |
| **Y** | The row where the area starts, 0 at the top to 19 at the bottom |
| **Width** | How many cells the area spans to the right; at most 20 − X, so from column 16 at most 4. A new action starts with 1 |
| **Height** | How many cells the area spans downwards; at most 20 − Y. A new action starts with 1 |
| **Overlay picture** | The picture to lay over the area |

In the command's action list it appears as `OVERLAY <x> <y> <width> <height> <name>`.
For example, `OVERLAY 3 4 2 5 open door` covers columns 3 and 4 in rows 4 to 8.

- The overlay is stretched to fill its area, whatever its own proportions.
- A width or height of 0 is accepted, but such an overlay shows nothing.
- A later overlay on exactly the same area replaces the earlier one. Any other overlay is drawn on
  top of the earlier ones, even where they overlap.
- A click on an overlay counts as a click on the cell under the mouse, so a **Clicked** condition still fires.
- The action shows no text. It does nothing if no picture is on show.
- The overlays go when another picture is shown (a move, or a **Picture** action with a different
  picture) and stay after a `look`. Coming back to a location does not bring them back.
- They are not saved with a saved game: a loaded game shows none.

## What players see

The picture panel sits above the transcript on the
[play screen](12-testing-and-running.md#the-play-screen). It scales the image
to fit — at most 640 × 480 pixels — and updates after every command. Moving,
looking, Picture actions and Overlay actions are the only things that change
it; a command that just answers a question leaves the current picture alone.

## What's next

You've now covered every editing screen.
[Chapter 12](12-testing-and-running.md) covers actually playing what you've
built.

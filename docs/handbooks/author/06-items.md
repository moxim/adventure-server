# 6. Items

Items are the things in your world a player can look at — and often pick
up, carry, drop, or wear.

## Two ways to see your items

- **Items** on the Adventure Editor opens **every item in the
  adventure**, with a **Starts in** column: a location, "your pocket",
  "Contents of …" for something another item holds, or "Not placed". The
  search finds these words, too. **Create in** offers the same places for a
  new item. **Not placed** is selected at first: such an item is nowhere
  when the game starts, until a **Create** action brings it in.
- **Manage Items** on a *location* editor (via **Locations** →
  select a location) opens just that location's items.

Either grid shows **Adjective**, **Noun**, **Short Description**, and
Yes/No columns for **Containable**, **Wearable**, and **Worn**.

## The item editor

| Field | Notes |
|-------|-------|
| **Adjective** | Optional, from your vocabulary. |
| **Noun** | Required, from your vocabulary. |
| **Short description** / **Long description** | What a player reads when they glance at, or examine, the item. |
| **Can be picked up / Is containable** | Check this to let players `take` it. |
| **Is wearable** | Check this to let players `wear` it. |
| **Is worn** | Whether it starts worn. |
| **Can hold things** | Check this for a bag, a chest or a character: other items can then be in it. |
| **Maximum number of things** | How many it takes, 10 unless you change it. |
| **Maximum weight** | The most it takes up with `take`; empty means no limit. A **Move Item** action ignores it. |
| **Item ID** / **Adventure ID** | Read-only identifiers. |
| **Starts in** | Read-only: where the item is when the game starts. A location, "your pocket", "Contents of …" for something another item holds, or "Not placed". |

**Manage Commands** on this screen takes you to the item's own commands —
same [command editor](08-commands-actions-and-conditions.md) used
everywhere else. It's disabled until you've saved the item at least once —
commands attach to the saved item, so there's nothing to attach them to yet
on a brand-new, unsaved one.

> **Note:** There's no "parent container" picker on this screen. An item
> starts where you created it, if it is placed at all. To have it start
> somewhere else, use **Move to…** in an item list (see below). To move it
> during the game, use a **Move Item** action (see the
> [Action reference](appendix-a-action-and-condition-reference.md)).

**Back**, **Cancel** and **Save** take you to the list you came from: all
items if you opened or created the item there, otherwise the items of its
location. That still holds after a visit to **Manage Commands**.

## Moving an item

Right-click an item in any item list and choose **Move to…**. Pick where it
should start: not placed, your pocket, a location, or an item that holds
things. The move is saved at once, and what the item holds moves with it. A
place that already holds its maximum number of things refuses it. An item
that leaves your pocket no longer starts worn.

## Items that appear during the game

An item that is **Not placed** is nowhere when the game starts: the player
cannot see, take or name it until a **Create** action brings it in. For a
ghost that appears when the player rings a bell:

1. In the list of all items, leave **Create in** on **Not placed** and create
   the ghost. Leave **Can be picked up** unticked, so nobody can take it.
2. In the location with the bell, add the command `ring bell` with a
   **Create** action: the ghost as the item, that location as the
   destination.
3. Give the ghost commands of its own, such as `ask ghost`. They work once
   the ghost is there.

The destination can also be your pocket, for something the player is given.
Tick **Can be picked up** for such an item if the player should be able to put
it down again; without it, they can never drop it.

## Items that hold things

Tick **Can hold things**, save, and open the item again: **Contents** lists
what is in it and lets you create things there. What an item holds goes with
it wherever it goes, adds to its weight, and light from it still shines. The
player cannot reach into it: the commands of the things in it do not run. A
**Move Item** action moves things in and out, with **Contents of …** as the
destination, and **AutoTake2** takes out what the player names (see
[Chapter 9](09-workflow.md#taking-things-out-of-something)).

When the player examines the item, the game adds what is in it to the long
description: *"The bag holds:"* and the list, or *"nothing."* if it is empty
(system messages 85 and 53, which you can reword). This goes for characters too, so
the player sees what a character carries.

Being able to hold things and **Can be picked up** are separate: a cat can
carry a coin and still be something you cannot pick up.

An item cannot be deleted, and **Can hold things** cannot be unticked, while
something is in it. Unticking is also refused while a command still names its
contents.

## Orders

**Orders (n)** on the item editor lists what the item does when the player
tells it to with the **Speak** action (see
[Chapter 8](08-commands-actions-and-conditions.md#characters-you-can-give-orders)).
An order is edited like a command, but you choose its noun freely: `get ~` is
"get anything". It is enabled once the item has been saved.

## Checking "Can be picked up"

Checking **Can be picked up / Is containable** only flags the item as
something that can be carried and put in containers. It does **not** create
any `take` or `drop` commands for the item.

To let players actually pick things up and put them down, add a few
**Responses** once for the whole adventure, using the wildcard noun `~`
(*"any item"*) and the automatic actions **AutoTake**, **AutoDrop**, **AutoWear** and
**AutoRemove** — see
[Chapter 9](09-workflow.md#one-response-for-every-item-the-wildcard-noun) and
the [Action reference](appendix-a-action-and-condition-reference.md).

> **Note:** If you built an adventure with an earlier version, its items may
> still carry old, hand-generated `take`/`drop` commands. Those are ordinary
> item commands and keep working, and because item commands are tried before
> Responses, they win over the wildcard Responses for that item. Delete them
> in **Manage Commands** if you'd rather have the Responses handle it.

## What's next

Items only feel real once your vocabulary has words to describe them with —
[Chapter 7](07-vocabulary-and-words.md) covers vocabulary next.

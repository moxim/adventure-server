# 9. Workflow I, Workflow II & Responses

Everything in [Chapter 8](08-commands-actions-and-conditions.md) is scoped
to one location or item. **Workflow** entries are the opposite: they apply
no matter where the player is. There are three kinds, and they behave
differently:

| Kind | When it runs | If its preconditions aren't met |
|------|--------------|--------------------------------|
| **Workflow I** | Automatically, right after a location's description is shown — when the player arrives there by moving, and again on every `look` | Does nothing that time — no error (unless a precondition carries its own failure message, which is then shown) |
| **Workflow II** | Automatically, after **every input** the engine handles — and each part of an `and` / `then` sentence counts as its own command - and when a timeout fires| Still runs — and any message it's set up to show appears **every time** |
| **Response** | Only when the player types a command that **matches it exactly** *and* nothing in the current location or the player's pocket already handles that verb | The turn just fails for that verb (*"I can't do that"*, unless a precondition supplies its own message) |

All three are reached from the [Adventure Editor](04-the-adventure-editor.md)
with the buttons **Workflow I**, **Workflow II** and **Responses**. All three
screens look and work the same way. The list page shows a grid of entries with
**Create** and **Back** buttons; double-click a row, or right-click it for
**Edit**, to open that entry on its own page, and right-click → **Delete** to
remove it (a dialog asks for confirmation first). The entry's page is the exact
same **Verb / Adjective / Noun** pickers and **Preconditions & Actions** editor
from [Chapter 8](08-commands-actions-and-conditions.md) — same
Add/Up/Down/Remove controls, same **Negate** checkbox, same rules — with
**Reset**, **Back** and **Save** buttons. Saving takes you back to the list.

There's no Command Chain concept in any of these screens — a Workflow entry
doesn't share a verb/adjective/noun with variants the way a location command
can. Each one stands alone.

A fourth button, **Sub-workflows**, holds tables of your own that run only
when an action calls them; see [Sub-workflows](#sub-workflows).

## Workflow I: runs when a location is described

**Workflow I** opens the screen headed *"Workflow I for {your title}"*.
Its own reminder says that *"a Workflow I entry runs automatically after a
location's description is shown"* — and that the **Verb / Adjective / Noun**
are *not* matched against what the player types, they only label the entry for
you. The **Verb** is not required here either.

Use Workflow I for anything that belongs to *being in a place* rather
than to a typed command: an ambient line ("Waves slap against the jetty."), an
event the first time someone enters, or a [picture](11-pictures.md) you want on
every visit.

- **When it runs.** After the description of the location is printed, so the
  description comes first and the output of your Workflow I entries follows
  it. That happens when the player **arrives by moving** (including the
  automatic arrival when the play screen opens) and again on every explicit
  **`look`**.
- **It fires every time.** Looking around again fires it again; arriving a
  second time fires it again. If you want something to happen only once,
  guard it yourself — for example, an action that sets a variable the first
  time, plus a variable condition that checks it.
- **It applies to the whole adventure, not one location.** Add a **Player At**
  precondition to limit an entry to a particular location. A precondition that
  isn't met just means nothing happens that time; as with Workflow II, though,
  if the precondition is set up to show a message on failure, you'll see it.

> **Note:** Arrival by moving always fires it. The *explicit `look`* path can
> be bypassed in three cases: you've defined your own Response for the verb
> `describe`; a location or item command matches `describe` / `look`; or you've
> attached a **Describe** action to one of your commands. In those cases a
> `look` runs your version instead and Workflow I isn't triggered by
> it.

## Workflow II: runs every turn

**Workflow II** opens the screen headed *"Workflow II for {your title}"*,
with its own reminder:

> *"Workflow II entries run automatically every turn. The verb / adjective /
> noun combos are not evaluated against the player's input and serve only as a
> hint for you. Therefore, you must add preconditions to control when they
> fire."*

Use Workflow II for anything that should tick along in the background — a
recurring hazard, a running score or turn check, a condition that ends the
game the moment it becomes true. The **Verb** is *not* required here (an
entry doesn't need to match typed input — it just runs).

> **One turn, several runs.** Workflow II runs once *per command*, not once per
> line typed. If the player types `take key and open door`, that's two
> commands, so every entry runs twice that turn. Keep that in mind for an
> entry that counts turns or changes a score.

The most common surprise:

> **Note:** A Workflow II entry whose preconditions **fail** is not silent. If
> one of its preconditions is set up to show a message on failure (or you've
> built it to always print something), that message appears **every single
> turn** the precondition doesn't hold — not just once. Keep these entries
> narrow, and check what happens on the *failing* path, not just the passing
> one. If you want "only say something when a specific command is typed," you
> want a **Response**, not a Workflow II entry.

### Clicking the picture

A player can also **click the picture** in the running game, once you allow it: a game starts with
clicks switched **off**, and a [ClickMode action](11-pictures.md#the-clickmode-action) with **ON** switches
them on. Without it no `Clicked` condition ever applies. On a click the game runs
Workflow II, and nothing else: it reads no words, so Responses and the commands of locations and
items do not take part. A Workflow II entry reacts to the click with the **Clicked** condition, which
takes an area: the picture is divided into a 20 × 20 grid like the world map, **X** is the
column (0 at the left to 19 at the right) and **Y** the row (0 at the top to 19 at the bottom).
The area goes from the cell **X0**, **Y0** (its top left) to the cell **X1**, **Y1** (its bottom right),
and both belong to it. For a single cell, enter the same column as X0 and X1 and the same row as Y0 and Y1.

For example, the picture shows a door in the columns 3 to 5 and the rows 4 to 8: add a Workflow II entry with the
precondition `Clicked 3, 4, 5, 8` and a Move Player action to the room behind the door. Clicking the
door moves the player, clicking elsewhere does not. To show the door open instead, lay a picture
over the door with an [Overlay action](11-pictures.md#laying-a-picture-over-another-the-overlay-action).

- Every click on the picture is a turn (the `TURNS` variable goes up by one, before Workflow II
  runs, like a typed command), whether or not an entry answers it.
- A click is answered when an entry with a `Clicked` condition for an area with that cell applied (its other
  preconditions held), whether or not it printed anything and even if one of its actions then
  fails (the game then tells the failure instead of "not understood").
- Any other click is not understood. The game answers "I was not able to understand any of that.
  Please try again." (system message 6), then the usual "What now?" question.
  Entries without a `Clicked` condition run on every click, as they do after every typed command.
- While a click is handled the words of the last typed command are forgotten, so a leftover
  preposition cannot make an entry fire. An entry with a negated `Clicked` never counts as a
  click that was understood.
- A click does not run Workflow I by itself. A Move Player or Look action inside a clicked
  entry describes the location as usual and so runs Workflow I.
- Clicks in the empty margin around a picture that is shown smaller than its frame are ignored.
- `Clicked` is offered here and in [sub-workflow](#sub-workflows) entries, which Workflow II may
  call, but not in Responses, Workflow I and location or item commands: a click does not run those
  by itself.
- Once the game is over the picture can no longer be clicked.

### When the player does nothing

Normally the game waits for the player as long as it takes. The **Time** action lets it
move on by itself: after the given number of seconds without input it says *"Time passes..."*
(system message 35), runs **Workflow II** and asks its usual question again. As with a
click, it reads no words, so Responses and the commands of locations and items do not take
part. A Workflow II entry reacts to it with the **Timeout** condition.

For example, a troll that grows impatient:

1. Switch the timeout on. Workflow II runs only after input, so do it in a **Workflow I** entry
   (or a Response): `Player At` the troll's bridge, action `Time 20`. Workflow I fires on
   every arrival and every `look`, which here only sets the same time again.
2. Add a Workflow II entry with the preconditions `Player At` the bridge and `Timeout`, and a Message
   *"The troll taps its foot."*
3. Switch it off where the player leaves the troll behind: a Workflow I entry there with
   `Time 0`.

- The countdown **repeats**: every 20 seconds of waiting brings another round, until a
  `Time 0` or the end of the game. The game text keeps growing while the player is away.
- With **Only while nothing has been typed** checked, the countdown runs only while the input
  is empty; once the player starts a line, they can take their time. Clearing the input starts
  a new countdown. Unchecked, every key press starts it again, so it can run out in the middle
  of a line. What was typed stays in the input.
- Submitting a line or clicking the picture starts a new countdown.
- The countdown pauses while the browser tab is hidden and starts afresh when the player
  comes back.
- A timeout is a turn: the `TURNS` variable goes up by one, before Workflow II runs. So a game
  that ends after 50 turns also ends for a player who only waits.
- **Every** Workflow II entry runs on a timeout, not only those with a `Timeout` condition. Add a
  negated `Timeout` to an entry that should run only after the player did something, for example
  one that counts the player's own moves, without the timeouts, in a variable of yours.
- A precondition with a failure message shows it on every timeout too.
- The words of the last typed command are forgotten during a timeout.
- A timeout does not run Workflow I by itself. A Move Player or Look action inside a
  Workflow II entry describes the location as usual and so runs it.
- To word *"Time passes..."* differently, change system message 35.

## Responses: a fallback for a typed command

**Responses** opens the screen headed *"Responses for {your title}"*,
with its own reminder:

> *"A response is a fallback: it fires only when the player's verb (and
> adjective/noun, if set) matches exactly and nothing in the current
> location or the player's pocket already handles that verb. The verb is
> required."*

Use Responses for adventure-wide commands that nothing else defines: a
custom `help` text, a `pray` verb that works anywhere, a `score` command —
or, with the wildcard noun `~`, take/drop/wear/remove for every item at once
(see [below](#one-response-for-every-item-the-wildcard-noun)).
The **Verb** *is* required. When the player types something that matches a
Response's verb (and adjective/noun, if you set them):

- The engine first looks for a command on the current location or on an item
  in the room / the player's pocket. If it finds one, that's the turn — the
  Response is **not** consulted.
- Only if nothing local matches that verb does the Response get its turn. If
  its preconditions pass, it runs. If they don't, the turn fails for that
  verb (*"I can't do that"*, or whatever message a failing precondition
  carries).

So a Response only "wins" a verb that no location or item command claims.
**help** / **inventory** / **quit** / **look**/**describe** are ordinary
Responses too (see
[Looking, inventory, help and quit](07-vocabulary-and-words.md#looking-inventory-help-and-quit)).
If *you* give a location or an item a command with the same
verb/adjective/noun as one of your Responses, that local command wins and
the Response won't fire there.

## One Response for every item: the wildcard noun

Set a Response's **Noun** to `~` and it answers for **any** noun the player
types — including none, and including words the game doesn't know. It's the
same idea as the `_` in the original Professional Adventure Writer: *"`GET _`
matches whatever the player wants to get."* A Response for an exact noun
(say `take lamp`) always beats the `~` one.

Pair it with the automatic item actions, which find the item the player named
by themselves (carried items first, then the ones in the room):

| Response (verb + noun) | Action | What the player sees |
|------------------------|--------|----------------------|
| `take` + `~` | **AutoTake** | *"I now have the …"*; *"I already have the …"*; *"There isn't one of those here."*; *"I can't carry any more things."*; *"I can't do that."* if the word isn't an item |
| `drop` + `~` | **AutoDrop** | *"I've dropped the …"*; *"I can't. I am wearing the …"* (it won't drop what you're wearing); *"I don't have the …"* (it's here, not carried); *"I don't have one of those."* |
| `wear` + `~` | **AutoWear** | *"I am now wearing the …"*; *"I'm already wearing the …"*; *"I can't wear the …"*; *"I don't have the …"*; *"I don't have one of those."* |
| `remove` + `~` | **AutoRemove** | *"I've removed the …"*; *"I'm not wearing the …"*; *"I am not wearing any of those."* |

**When two items share a noun** (a *blue suit* and a *neoprene suit*), the actions
look where the command makes sense first: **AutoTake** looks at what is *in the room*,
**AutoDrop**, **AutoWear** and **AutoRemove** at what the player *carries*. If that place
holds only one such item, that is the one. If it holds several and the player gave no
adjective, the game asks — *"Which suit should I take?"* — and the player answers by typing
the adjective (`take neoprene suit`). A few details:

- A typed adjective always wins: `take neoprene suit` takes the neoprene suit from the room
  even while a blue one is in the pocket, and says *"I already have the neoprene suit."* if it
  is the one carried.
- Only items that can take part count. `remove suit` considers just what is worn, `wear suit`
  just what is wearable and not yet worn, `drop suit` skips what is worn, and `take suit` skips
  items that cannot be picked up.
- Items that look the same (same adjective and noun) are not a question; the game picks one.
- If the match is only in the *other* place, the game says so instead of guessing: `drop suit`
  with the suit lying in the room answers *"I don't have the suit."*

Add each as its own Response (Verb, Noun `~`, and a single AUTO action — they
take no settings). The first time you open a Response for editing, the `~` noun
is added to your vocabulary for you. One caveat: because items' own commands
are tried first, an item that still has its own `take` or `drop` command
answers itself and the wildcard Response never sees it. Such hand-built item commands pick
between same-noun items by the same rules as the automatic actions (take prefers what is in the
room, drop/wear/remove what is carried, a typed adjective wins, and wear/remove only consider
items that can be put on or are worn), as long as they use the **Take**, **Drop**, **Wear** and
**Remove** actions.

## Commands for everything at once

With **Do All**, `take all` takes whatever lies here. The action runs the typed command again for every item that fits:
`take all` becomes `take lamp`, `take coin` and so on. So it needs the `~` Responses above, and next to them one
Response each:

| Response (verb + noun) | Action | **Which things** |
|------------------------|--------|------------------|
| `take` + `all` | **Do All** | Things here that can be picked up |
| `drop` + `all` | **Do All** | Carried things that can be dropped |
| `wear` + `all` | **Do All** | Carried things that can be worn |
| `remove` + `all` | **Do All** | Worn things |

Put the noun `all` into your vocabulary first; `everything` makes a good synonym.

- Things that don't fit are passed over without a word: `take all` doesn't mention the statue, and `drop all` keeps on
  what the player wears.
- Your special cases still count. If `take ticket` has a Response of its own, `take all` uses it for the ticket.
- The thing named second is left out: `take all except lamp`, or the bag itself in `put all in bag`.
- If something is too heavy, the game says so and goes on. Only *"I can't carry any more things."* ends it.
- A refusal is told only once, even if several things are refused with the same words.
- If there is nothing to do, the game says *"There is nothing here for that."*
- It all counts as one turn.

`put all in bag` is a Do All with "Carried things that can be dropped", together with a `put ~` Response that has
**Move Item** with *the item the player typed*. Give both the preconditions **Preposition** `in` and **Noun 2** `bag`;
otherwise `put all in chest` fills the bag, too.

Don't name an item `all`: Do All can't take it.

A character can be told `take all`, too: give it the same entries as **Orders**. Do All isn't offered in Workflow I and
II, where nothing was typed that it could repeat.

### Taking things out of something

**AutoTake** doesn't look into bags. **AutoTake2** does: you choose one place, and it takes the item the player typed out
of that place. For `take coin out of bag` and `take all out of bag`, add two more Responses with the same words as the
two you have, and give those two a precondition, so that only one of each pair applies:

| Response | Preconditions | Action |
|----------|---------------|--------|
| `take` + `~` | **Preposition** `out`, **Noun 2** `bag` | **AutoTake2**, from the bag |
| `take` + `~` | **Preposition** `out` with **Negate** ticked | **AutoTake** |
| `take` + `all` | **Preposition** `out`, **Noun 2** `bag` | **Do All**, "Things in a certain place that can be picked up": the bag |
| `take` + `all` | **Preposition** `out` with **Negate** ticked | **Do All**, "Things here that can be picked up" |

For a chest, add the two Responses for the bag once more, with `chest`.

- Don't use **Break** instead of the negated condition. If the coin isn't in the bag, AutoTake2 says so and its Response
  ends there, before the Break. The ordinary **AutoTake** would then run as well, and pick up another coin from the floor.
- Put `out` into your vocabulary as a preposition. Leave `of` out of it, or make it a synonym of `out`. The game keeps
  only the last preposition of a line, so an `of` of its own would hide the `out`. Make `from` a synonym of `out`, too, for players who type
  `take coin from bag`; a word the game doesn't know is skipped, and it would take a coin that lies here.
- If the coin isn't in the bag, the game says *"I already have the coin."*, *"The coin isn't in the bag."* when it lies
  here, or *"There isn't one of those in the bag."*
- What you take out of a bag you carry doesn't get heavier: only the number of things you carry goes up.
- AutoTake2 doesn't check that the bag is here. For a chest that can't be picked up, add a **Here** condition to its two
  Responses. A bag is either here or carried, never both, so make its two Responses twice: once with **Here** and once
  with **Carried**.
- The place can be a location or your player's pocket, too. The pocket is for **Orders**: a robot told `take lamp` can
  take it from the player.

### Saving and loading

The same wildcard lets players keep their progress. Create the verbs `save` and `load` in your vocabulary, then add
two Responses, each with a single action that takes no settings:

| Response (verb + noun) | Action | What the player can type |
|------------------------|--------|--------------------------|
| `save` + `~` | **Save Game** | `save` (first free slot), `save 3` (slot 3, replacing what was there) |
| `load` + `~` | **Load Game** | `load` (lists the saved games), `load 3` (restores slot 3) — or `load`, then just `3` |

Every player has 10 slots per adventure; the list reads *"1. The Demo - 2026-10-07 13:43:45"*. A load puts the game
back in place — locations, items, what is worn, lights, variables — and describes where the player is. If you change the
adventure after a player saved, things that no longer exist are skipped and a save whose location is gone says it can no
longer be loaded. Items you added after the save stay where they are. Numbers above 10 are not words to the game, so
`save 11` behaves like a plain `save`.

Things to know:

- The slot numbers `1` to `10` are the only words the engine adds to the game's vocabulary itself. If you have already used one of those
  words yourself (as a verb or a synonym), your meaning wins and that slot number can't be typed.
- Each save remembers which version of the adventure builder last saved your adventure. When a player loads a game
  and the version has changed since, the game adds a short note saying so.
- Players can't delete a save, only overwrite it. A save is private to the player and the adventure.
- The wording of all these messages (*game saved*, *no free slot*, ...) can be changed in [Chapter 10:
  Messages](10-messages.md).

## Sub-workflows

A **sub-workflow** is a table of entries with a name, which runs only when a **Call** action calls
it. It lets you keep one check, or one character's behaviour, in one place and use it from several
commands. It is the counterpart of PAW's extra process tables.

### Making one

The **Sub-workflows** button of the Adventure Editor opens *"Sub-workflows for {your title}"*. The
list shows each table's **Name**, its number of **Entries** and who it is **Used by**. **Create**
asks for a name, which must be unique in the adventure (upper and lower case count as the same).
Double-click a table, or right-click it for **Open**, to see its entries. The right-click menu also
has **Rename** (the calls keep working), **Find Usage** and **Delete**. A table that is still called
from somewhere else cannot be deleted: the *"Cannot delete sub-workflow"* dialog lists the callers.
Calls from the table's own entries don't count.

A table's entry list works like the Workflow II list, with one difference: **the order matters**.
The entries stand in the order you made them, the list cannot be sorted by a column, and **Move up**
and **Move down** move the selected entry (saved at once). A new entry goes to the end; editing an
entry keeps its place. In an entry, verb, adjective and noun are all optional, the noun `~` is
offered, and so are the **Clicked** and **Timeout** conditions. Save it with
**Save Sub-workflow entry**.

### Which entries run

The caller decides:

| The table is called from | What runs |
|--------------------------|-----------|
| a Response, a location or item command, or a character's order | The entries whose words match the typed ones |
| Workflow I or Workflow II | Every entry; the words are only your notes |

A table called by another table does what its caller does. A character's order always matches the
words of the order, even if Workflow I or II made the character speak, and the character is the one
acting in the called table too.

Either way the entries run **from top to bottom**, each one whose preconditions pass.

An entry matches when its verb, adjective and noun are the typed ones. With the noun `~` it matches
any noun, or none; its adjective must then be the typed one or be left empty. Without `~`, an empty
adjective does not stand for any adjective: a `turn dial` entry does not answer `turn brass dial`. Unlike in Responses,
`~` is **not just a fallback**: such an entry runs wherever it stands in the list, also after an
exact one has run. An entry without a verb never matches typed words, so it only runs when Workflow I
or II calls the table.

> **Note:** Inside a sub-workflow an entry whose preconditions are not met is skipped **without a
> word**. This also holds for **Carried**, **Here** and **Worn**, which do print their message in
> Responses and Workflow II. If the player should hear *"You don't have the lamp."*, give that its
> own entry above the one that does the work: the negated condition, a **Message** and **Exit**.

### Call and Exit

**Call** runs the table you pick. When the table is done, the calling command carries on with its
next action, even if no entry applied. A command that does nothing but call a table in which nothing
applies therefore says nothing at all, so a catch-all entry at the end is often worth having.

**Exit** (PAW's `DONE`) leaves the table at once: no later action of its entry and no further entry
runs. In a sub-workflow the caller then carries on. In Workflow I and Workflow II it skips the
entries that would still have run (those two run in alphabetical order of verb, adjective and noun).
In a Response, a location or item command or an order it does what **Break** does.

**Break** stops only later entries *with the same words* (all entries without words count as having
the same words). `turn dial` and `turn ~` are different words, so only **Exit** keeps the second one
from running.

A few things to know:

- If an action inside a sub-workflow fails (say, a **Take** that cannot be done), the table ends
  there, its failure text is shown, and the caller carries on as if the call had worked. In Workflow
  I and II a failing action stops only its own entry.
- When a later action of an entry fails, the text that entry had already produced is lost, including
  what a **Call** in it printed. This holds in every table, not only in sub-workflows.
- Calls can be nested 10 deep. An 11th call does not run; the game says *"Sub-workflows call each
  other too deeply."* (system message 83, which you can reword). A table that calls itself needs a
  precondition that ends the repetition.
- Deleting words, items, locations, messages, pictures, sounds and variables is refused while a
  sub-workflow entry still uses them, as for any other command.

### Example: turning things

The player can turn a dial; turning anything else leads nowhere. Add the Response `turn ~` with one
action, **Call** `turn things`, and give the sub-workflow *turn things* two entries, in this order:

| Verb + noun | Preconditions | Actions |
|-------------|---------------|---------|
| `turn dial` | Here: dial | Message *"The dial clicks round."*, **Exit** |
| `turn ~` | none | Message *"Nothing to turn."* |

`turn dial` next to the dial answers *"The dial clicks round."*. Without the **Exit**, the second
entry would run as well and add *"Nothing to turn."*; a **Break** would not help, because the words
differ. `turn dial` with no dial there skips the first entry silently and answers *"Nothing to
turn."*.

## What's next

Workflow entries often want to print text — [Chapter 10:
Messages](10-messages.md) covers building a reusable library of it, and
editing the engine's own built-in messages — or show an image;
[Chapter 11: Pictures](11-pictures.md) covers that.

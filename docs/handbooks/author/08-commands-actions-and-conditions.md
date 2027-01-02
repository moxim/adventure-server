# 8. Commands, Actions & Conditions

This is where gameplay actually happens. A **Command** says: *when the
player types this verb (plus optional adjective/noun), and these
conditions hold, do these things.* Everything from "take the key" to
"say the magic word to open the door" is built here.

## Where commands live

Commands are scoped to wherever you opened **Manage Commands** from — a
location, or an item. This screen shows a read-only grid: **Verb**,
**Adjective**, **Noun**, **Preconditions**, and **Actions**, summarizing
every command in that scope, alongside **Create** and **Back** buttons. There
is nothing to save on this screen: each command is edited, and saved, on its own
page.

- **Create** opens a blank command editor.
- **Double-click a row**, or right-click it for **Edit**, to open the full
  editor for that command.
- A command's preconditions and actions are written as short lines, for
  example `NOT_HERE dragon`, `VAR score >? 3`, `SETVAR door_open = 1`,
  `MOVE key TO pocket` or `MESSAGE The door creaks open`. Items and locations
  appear under their names, the player's pocket as `pocket`, and a Message by its
  summary. A `?` means that the field has not been filled in yet.
- Right-click a row for **Delete** to remove just that one variant. A
  **Delete Command** dialog asks you to confirm first.

## The command editor

### Verb / Adjective / Noun

Three pickers at the top, drawn only from words already in your
[vocabulary](07-vocabulary-and-words.md) — you can't type a new word here.
**Verb** is required; **Adjective** and **Noun** are optional, letting you
build commands as specific as `unlock rusty door` or as general as `look`.

### The Command Chain

Here's the part that surprises new authors: a location or item can have
**more than one command with the exact same verb/adjective/noun**. The
Command Chain grid lists every variant sharing that trigger. Its
**Preconditions** and **Actions** columns show all of each variant's
preconditions and actions, one per line, just like the list of commands, so
you can tell the variants apart at a glance.

At play time, Adventure Builder walks the chain **in order** and runs
**every variant whose preconditions all pass**, one after the other; their
messages are shown together. A **Break** action in a variant stops the walk
there, so the variants below it do not run. This is how you make one verb
behave differently depending on game state — e.g. `open door` can have one
variant for "door is locked" (with a `Not Carried: key` precondition, a message
explaining you need the key, and a **Break** at the end) and another, later
variant with no precondition at all that actually opens it. Without the
**Break**, a player without the key would be told the door is locked *and*
see it open.

![A flow diagram showing how a typed command resolves: look up the words, find the command on a carried item, the location, its directions or the items there, otherwise in the Responses, walk the command chain in order, run every variant whose preconditions pass until a Break or Exit, show the texts or say why nothing worked, then run Workflow II and go on with the next command on the line](../images/diagrams/command-resolution-flow.svg)

**To add a new variant to an existing chain**, click **Create** from the
commands list and give the new command the *same* Verb/Adjective/Noun as
the chain you want to extend, then **Save** — it's appended to that chain
rather than replacing it. **To reorder or remove variants**, right-click a
row in the Command Chain grid (inside the editor): **Move Up** / **Move
Down** change the order the engine tries them in (greyed out at the ends),
and **Delete** removes that one variant. Nothing of this is stored before you
press **Save**; until then **Reset** brings back the old order and the deleted
variants. Order matters — the engine runs the
variants from top to bottom, so put your more specific, precondition-gated
variants above the catch-all one, and end each of them with a **Break** so the
catch-all does not run as well.

> **Note:** A typical chain is a "take the key" command: one variant that
> fires when the player already has it (*"I already have the key."*, ending in
> a **Break**), one for when it's not actually here (also ending in a **Break**),
> and a variant that succeeds. For taking,
> dropping, wearing and removing, the **AutoTake / AutoDrop / AutoWear / AutoRemove**
> actions in [Chapter 9](09-workflow.md#one-response-for-every-item-the-wildcard-noun)
> do that whole job for every item at once, so you don't have to build such a
> chain by hand for each one.

### Preconditions

An ordered list of checks — see the
[Action & Condition reference](appendix-a-action-and-condition-reference.md)
for the full set. Add one via the **Add Condition** dropdown, which lists
every kind alphabetically. Each row:

- Expands (**Details**) to show/edit its fields.
- Has **Up** / **Down** buttons to reorder it (greyed out at the ends), and **Remove** to delete it.
- Has a **Negate** checkbox — check it to flip the condition, so the
  precondition passes when the check would normally *fail*. This is how you
  express "NOT" — there's no separate "Not" entry in the dropdown; every
  condition can be negated in place instead.

The **Clicked** condition (a click in an area of the picture) appears in the dropdown only when
you edit a Workflow II entry or a sub-workflow entry, see [Chapter 9](09-workflow.md#clicking-the-picture).

All the preconditions on one command variant are combined with **AND** —
every one of them must pass. There's no OR; if you need "either of these
two things," build it as two separate command-chain variants instead, each
with one of the conditions.

### Actions

A second ordered list, added via the **Select Action Type** dropdown, which
lists every kind alphabetically — see the
[Action & Condition reference](appendix-a-action-and-condition-reference.md)
for the full set. Same **Up**/**Down**/**Remove** controls
as preconditions, and a newly added row opens expanded so you can fill it in
straight away. All actions in the list run in order — this is how one command
can both print a message *and* move the player *and* update a variable in a
single turn. A **Break** action stops the rest of the list (and the rest of
the command chain) right there — handy for "if this precondition-gated
variant fired, don't fall through to the variants below it."

## Characters you can give orders

A character is an ordinary item with **Orders**. Tick **Can hold things** if it
should be able to carry something (see [Chapter 6](06-items.md)).

1. Add your word for talking (`say`) to the vocabulary, and a Response `say ~`
   with the **Speak** action.
2. Give the character orders. An order is a command like any other, with
   preconditions and actions; the noun `~` stands for anything.
3. The player writes the order in quotation marks: `say to cat "get coin and
   drop key"`.

While an order runs, the character is the one acting: **Take**, **Drop**, the
Auto actions, **Examine** and **Inventory** use what the character carries and
the place the character is in, and so do the **Carried** and **Here**
preconditions. Everything else — **Player At**, **Move Player**, **Look**,
**Ability** — still means the player. An order nobody has written is answered
with *"I can't do that."*, and one in words the game doesn't know with *"I was not able to
understand any of that. Please try again."* Typing `get coin` never runs a character's order.

## Variables

A variable is a named whole number your commands can set, change, print and
compare — a score, a counter, a flag. You create one by typing a new name in a
**Set Variable** action; there is nothing to declare first. The adventure's
**Variables** button opens a list of every variable your commands name, with
its starting value (variables that only a location's or item's command names
have none here: the first **Set Variable** that runs creates them) and how
many actions and conditions use it. Every game starts with each listed
variable at its starting value. Right-click a variable and choose **Find
Usage** to see where, or **Delete** to remove it. A variable that a command
still names cannot be deleted. **Remove unused** deletes every variable
that no command names, after you confirm the list. The engine's own variables
(`VISITED`, `TURNS`, `PROMPT` and the two timeout settings) are not listed.

## Deleting things a command depends on

Covered in the earlier chapters — Adventure Builder refuses to delete a
location, item, vocabulary word or variable that a command still references,
listing what's using it (actions and conditions both count). Deleting the *command itself* (via the commands list's
right-click **Delete**) asks for confirmation in a **Delete Command** dialog
before it removes that one variant.

## What's next

Commands you build in a location only fire while the player is in that
location. For rules that apply *everywhere* — an ambient event that ticks
every turn, or an adventure-wide override of a typed command — see
[Chapter 9: Workflow I, Workflow II & Responses](09-workflow.md).

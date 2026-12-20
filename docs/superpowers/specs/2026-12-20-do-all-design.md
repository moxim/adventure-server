# Do All: "take all", "drop all", "wear all", "remove all"

## Intent

A player expects `take all` to work. Today an author has to write one entry per item, as the transferred PAW game
"The Ticket" does: a new item is left out until somebody adds an entry for it. PAW solves this with `DOALL`. The
builder gets the same as an action, **Do All**.

What exists today (2026-12-20):

- `all` is an ordinary noun an author can add to the vocabulary.
- `take ~`, `drop ~`, `wear ~` and `remove ~` with the Auto actions already serve every item one at a time.
- A command is dispatched inside `GameLoop.runOneCommandSucceeded`: commands of the pocket and the location first,
  then the Responses. No action can reach that.
- Speak already runs several sentences one after another and puts the player's words back afterwards.

## Goals

- One Response per verb handles all items, also those added later.
- What an author wrote for a certain item (`take ticket`: the bird flies off) applies within `take all` as well.
- Things the command cannot work on are skipped silently (*decided by the user*): what cannot be picked up, dropped,
  worn or removed gets no answer.
- It works for characters, too: `say to robot "take all"`.

## Non-goals

- `take all` without the author writing a Response for it.
- Actions that take the typed item **out of a holder**, or put it in with one step (PAW's AUTOT and AUTOP); see
  "A limit to know about".
- Loops over locations or over things that cannot be picked up ("examine all").

## Anti-goals

- A game that hangs because one Do All starts another.
- A question ("Which coin should I take?") or a wall of refusals in answer to `take all`.

## Approaches considered

- **A. Run the command again for each item, as if typed** (PAW's way): *recommended*. One action, and all existing
  Responses and item commands apply. The dispatch has to move out of the game loop.
- **B. For each item, call a sub-workflow.** Needs no change to the dispatch, but every author has to build a table
  first, and the normal `take` Responses and item commands are bypassed.
- **C. Four fixed actions (Take All, Drop All, ...).** Easiest to use, but they ignore what the author wrote for a
  certain item, and every further verb needs another action.

## Design

### The action

Do All has one setting, **Which things**. The choice says where to look and which things are skipped, so the engine
never has to guess what a verb means:

| Which things | Looks at | Takes only | PAW |
|---|---|---|---|
| Things here that can be picked up | the place the actor is in | *Can be picked up* | `DOALL 255` |
| Carried things that can be dropped | what the actor carries | not worn | `DOALL 254` |
| Carried things that can be worn | what the actor carries | wearable and not worn | `DOALL 254` |
| Worn things | what the actor carries | worn | `DOALL 253` |
| Things in … that can be picked up | a chosen location or item that holds things | *Can be picked up* | `DOALL locno` |

```
take all      ->  Do All: things here that can be picked up
drop all      ->  Do All: carried things that can be dropped
wear all      ->  Do All: carried things that can be worn
remove all    ->  Do All: worn things
put all  + preposition "in" + second noun "bag"  ->  Do All: carried things that can be dropped
```

### What happens

1. The list is made once, in the order the things lie there. Without it, dropping and taking would change the list
   while it is worked through.
2. A thing named by the second noun (and second adjective, if typed) is left out, as in PAW: `take all except lamp`,
   and `put all in bag` never puts the bag into itself.
3. Before its turn each thing is looked at again: if an earlier one moved it or made it unsuitable, it is skipped.
4. The typed noun and adjective are replaced by the thing's own (a Response, order or sub-workflow entry without an
   adjective answers all the same, before one with `~`); verb, preposition, adverb and second noun stay. Then
   the command is dispatched like a typed one: item and location commands first, then the Responses.
5. The texts are collected, one line each, and returned as the action's text. If a command ends the game, what was
   said before is still told (`QuitException.after`).
6. Afterwards the typed words are back, also when something went wrong, so later actions and Workflow II see `all`.

**Which thing is meant.** Two coins share their words, so the words alone are not enough. While a thing has its turn,
the game context remembers the thing itself. `NamedItems`, which all Auto actions, "the item the player typed" and its
conditions use, then finds only that one. `CommandExecutor` likewise considers only that item's own commands besides
those of the location. Speak clears it for its orders, which name things of their own.

**Break and Exit** in the command for one thing end only that command; the next thing follows.

**Refusals** (too heavy, say) are told, and the next thing follows. A refusal with the same text is told only once: a
full bag answers `put all in bag` with one "The bag is full.". Only full hands (SM27) end the loop, as in PAW.

**Nothing to do:** the new system message SM84, "There is nothing here for that.", which the author can reword.

**Result:** the action always succeeds, so later actions of the same command run, and so does `go west` in
`take all and go west`.

**Turns:** it is one turn. Workflow II runs once, at the end.

**No Do All inside another.** A second one while the first is running does nothing and writes a warning to the log.

**Characters.** While a character carries out an order, "here" and "carried" are the character's, and the command is
run again among that character's Orders, not among the Responses. The character itself is never among the things.

**Workflow I and II.** There is no typed command to repeat. The action is not offered in these two tables; reached
through a sub-workflow called from there, it does nothing and writes a warning to the log.

### Where the code goes

- `CommandDispatcher` (new, in `server/engine`): the dispatch taken out of `GameLoop`, returning the result instead of
  telling it. The game loop, Do All and Speak use it; counting turns and telling stay in the loop.
- `DoAllAction` and `DoAllActionData` (`action.DoAll`, with the choice and, for the last one, the id of the place).
  The place counts as a reference, so it cannot be deleted while in use, and the import gives it its new id.
- `DoAllActionEditor`: the choice, and the place picker of the Create editor, shown only for the last choice.
- The words of a sentence (`SpeakAction.Words`) move to a class both actions use.
- The command lists show `DO ALL here`, `DO ALL carried`, `DO ALL wearable`, `DO ALL worn`, `DO ALL in bag`.

### A limit to know about

*Solved since by the action AutoTake2, see `2026-12-20-auto-take-2-design.md`.*

`take all out of bag` finds the things in the bag, but `take ~` then does not: AutoTake looks only at what is here or
carried, never inside a holder. So this works only with a Response for each thing, as in The Ticket, until the builder
has a counterpart of PAW's AUTOT. That would be a small feature of its own. `put all in bag` works today, through Move
Item with "the item the player typed".

## Testing

- **Engine:** each choice, and what it skips; the second noun; two things with the same words; a special Response for
  one thing; a command on the item itself; full hands end it, too heavy does not; a thing moved by an earlier one; Break
  and Exit; nothing to do; Quit half-way keeps the texts; the typed words are back for Workflow II; one turn; Do All
  inside Do All; a character; from a Workflow table.
- **Storage:** save and load, export and import with the place's new id, usage tracking of the place.
- **Views (browserless):** the editor for each choice; not offered in Workflow I and II.
- **The Ticket:** replace its "everything" tables with Do All. The existing play-throughs must pass unchanged.
- **In the browser, Safari included:** add `take all` to a demo adventure and play it.

## Documentation

Spec 04, handbook chapters 7 and 9 and appendix A, `AGENTS-engine.md`, the changelog.

## Calls made while writing, not discussed yet

1. One choice instead of a place plus a filter, so an author cannot combine things that make no sense.
2. `take all` with nothing to take answers with SM84. PAW says nothing.
3. The action always succeeds, also when it found nothing or every thing was refused.
4. Taking things out of a holder by their typed name is left for later.
5. The same refusal is told once, and a character leaves itself out (both found while writing the plan).

# Sub-workflows, CALL and EXIT — design

Status: approved (2026-12-10).

## What and why

Authors can only put global logic into Workflow I, Workflow II and Responses. PAW lets them move logic into further
process tables and call those with `PROCESS`, so that one check or one character's behaviour lives in one place. This
is the last step of that work. The characters design of 2026-12-08 left it out on purpose.

We add:

- **Sub-workflows**: any number of named tables of entries, per adventure.
- **CALL**: an action that runs one of them and comes back.
- **EXIT**: an action that leaves a table early.

**Not part of this:** `DOALL`, PAW's `NOTDONE` and `OK`, a wildcard for the verb, tables shared between adventures,
and Move up / Move down in Workflow I, Workflow II or Responses.

## Behaviour

### An entry

An entry is what the other tables hold: verb, adjective, noun, preconditions, actions. All three words are optional,
and `~` is offered as the noun. The Clicked and Timeout conditions are offered, because Workflow II may be the caller.
An entry without a verb never matches typed words, so it only runs when Workflow I or II is the caller.

### Which entries run: the caller decides

| The table is called from | What runs |
|--------------------------|-----------|
| a Response, a location or item command, an item's order | Every entry whose words match the typed ones, exactly or through `~` |
| Workflow I or Workflow II | Every entry; the words are only the author's notes |

A table called from a table behaves like its caller. What counts is the nearest table that is not a sub-workflow:

- Workflow I can run in the middle of a Response (a Move Player or Look action). Its calls run every entry; after it,
  the Response goes on matching.
- An order always matches words (the order's words), also when Speak was reached from Workflow II.

In both cases the entries run **top to bottom, in the order of the author's list**, until EXIT. This is PAW's rule;
the caller only decides whether the words filter the entries.

An entry matches when the verb is the same and either adjective and noun are the same, or the noun is `~` (any noun,
or none) and the adjective is the same or empty. These are the words a Response answers to, but here `~` is **not only
a fallback**: it runs wherever it stands in the list. A `turn dial` entry therefore needs EXIT if a later `turn ~`
entry ("Nothing to turn.") should not run as well. Responses and orders themselves stay as they are.

### CALL

`CALL wizard moves`. When the table is done, the calling entry carries on with its next action.

- CALL carries on even if nothing in the table applied.
- It passes on everything the table's entries say.
- A failing action inside the table ends the table, as EXIT does. Its text is shown and the caller carries on.
  (My call, see below.) Unmet preconditions only skip their entry.
- Calls can be nested 10 deep, as in PAW. An 11th call does not run: it fails with a new system message, `SM83`
  "Sub-workflows call each other too deeply.", and a warning is logged.

### EXIT and BREAK

**EXIT** stops its entry at once (later actions do not run) and runs no further entry of the table.

- In a sub-workflow, control returns to the caller, which carries on.
- In Workflow I and Workflow II it skips the remaining entries.
- In Responses, location and item commands and orders only one group of entries (same words) ever runs, so there
  EXIT does what BREAK does.

**BREAK** keeps its meaning: no further entry *with the same words* runs. Entries without words all count as having
the same words. `turn dial` and `turn ~` are different words, so only EXIT keeps the second from running.

## What the author sees

- The adventure editor gets a fourth button, **Sub-workflows**, after Responses.
- **Sub-workflows screen:** name, number of entries, "Used by". Create, rename, delete, back. Names are required and
  unique within the adventure.
- Deleting a table that is called from somewhere else is refused and lists the callers, as for words and items. Calls
  from its own entries do not count.
- **One table:** the Workflow II list and entry screens, except that the list is shown in the author's order, cannot
  be sorted by column, and has **Move up** and **Move down**. A new entry goes to the end; editing keeps the place.
- **CALL** is offered in every action list and picks a table from a drop-down of names. **EXIT** has no settings. They
  read `CALL wizard moves` and `EXIT` in the grids.

Addresses, following the existing ones:

```
author/adventures/:adventureId/subworkflows
author/adventures/:adventureId/subworkflows/:subWorkflowId
author/adventures/:adventureId/subworkflows/:subWorkflowId/new
author/adventures/:adventureId/subworkflows/:subWorkflowId/:commandId/edit
```

## Approaches

| | Where the tables live | Trade-off |
|---|---|---|
| **A (picked)** | In `WorkflowData`, next to the three tables | Smallest change; screens, export and import mostly reused |
| B | Their own database collection | Only pays off for shared tables; needs its own delete, export and import handling |
| C | Built like an item's Orders | Those screens are tied to a location and an item; the tables would look unlike Workflow II |

## How it is built

- **Data:** `WorkflowData.subWorkflows`, a list of (`id`, `name`, `commands`). Existing adventures load with an empty
  list. CALL stores the id, so renaming is safe. Export and import need no change: import renumbers document ids only.
- **Running:** the engine's `Workflow` keeps each table in list order. "Match words or run every entry" is set by
  whoever starts a table (Workflow I and II: every entry; orders: match) and restored afterwards; matching is the
  default. Matching filters the list; `CommandLookup`, which picks a single group of entries, stays for Responses and
  orders.
- **EXIT** is carried on the execution result, from action to command to table, not by an exception, so that earlier
  text is kept. CALL returns a fresh result, so an EXIT never reaches the caller.
- **Checks:** `ActionScanner` must walk every sub-workflow. The delete and usage checks for words, items,
  locations, messages, pictures, sounds and variables all go through it, so they then count an entry's actions, its
  preconditions and its own words. It also finds the callers of a table.
- **A missing table** (damaged data) does nothing and logs a warning.
- **Documentation:** handbook chapter 9 and appendix A (noting that CALL is PAW's `PROCESS` and EXIT its `DONE`),
  the specs, `CHANGELOG.md`, `AGENTS-engine.md`.

## Calls I made that you should check

1. A failing action ends the table but does not stop the caller, as in PAW. Workflow I and II differ: there it stops
   its own entry only, and stays so.
2. BREAK in a sub-workflow keeps today's meaning, so for entries without words it skips all later entries without words.
3. The limit of 10 nested calls and its message `SM83`.

## Left to the builder

Class names, how the list screens are shared with the existing ones, and how the editor texts are worded.

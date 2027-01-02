# 04 — Runtime Engine

## Purpose

This chapter explains how the system *plays* an adventure: how a typed line becomes
a *sequence* of parsed sub-commands, how each is dispatched, and how `Action` and
`PreCondition` co-operate through the engine's data model. It also catalogs every
concrete `Action` (22) and `PreCondition` (11) so a rebuild reproduces the
behaviour faithfully. Of these, 16 Actions and 10 PreConditions are directly
selectable in the authoring UI (see
[`07-ui-and-navigation.md` § Action editor factory](07-ui-and-navigation.md#action-editor-factory));
`NotCondition` is applied structurally via a per-row **Negate** toggle
instead of being one of the 11 selectable kinds.

The data shapes that back this chapter are documented in
[`03-domain-model.md`](03-domain-model.md). The persistence path that loads them
is in [`05-persistence-and-mappers.md`](05-persistence-and-mappers.md).

## Top-level turn pipeline

A single player turn flows through the engine like this:

```
input string ("take sword and kill ogre.  drop it.")
   │
   ▼
Parser.handle(line) → CommandSequence
   ├─ withSpacedTerminators: split "." into its own token
   ├─ tokenise (Scanner, lowercase); unknown tokens skipped
   ├─ vocabulary.findWord(token) → Word; resolve synonym → canonical word
   ├─ CONJUNCTION word (and / then) or "." closes the current sub-command
   ├─ per sub-command, populate a SimpleSentence(verb, adjective, noun);
   │    PRONOUN "it" → last noun+adjective (else UnresolvedReferenceException)
   └─ closeSentence: infer a missing verb from the previous sub-command of the line
   ▼
List<GenericCommandDescription>       ← one per conjunction/period-separated segment
   │
   ▼  for each sub-command, in order (stop at the first that fails):
   │
   ├─ GameContext.runWorkflowTwo()         ← Workflow II (the SM2 to SM5 prompt is added by `AdventureRunSession`, not here)
   │                                        run once BEFORE each sub-command,
   │                                        not once per typed line
   ├─ empty-verb check → SM6 ("I was not able to understand any of that…"); stop the sequence
   ├─ TURNS + 1                           ← one turn per valid sub-command, counted before dispatch (see TURNS below)
   ├─ CommandDispatcher.dispatch(cmd)     ← the two steps below; for a character its Orders instead
   ├─ CommandExecutor(pocket, location, itemInTurn).execute(cmd)      ← LOCAL dispatch, tried first
   │      ├─ pocket.getMatchingCommandChain(cmd)  +  location.getMatchingCommandChain(cmd)
   │      ├─ ItemChainResolver: item-level take/drop chains pick their item like AutoTake/AutoDrop
   │      ├─ reduceCommandChains: drop empty → reduce by adjective → reduce by noun
   │      │                       → keep only the best-ranked tier
   │      ├─ 0 chains  → FAILURE, message = SM8 ("I can't do that.")
   │      ├─ >1 chains → FAILURE, SM60 ("What should I <verb>?") / SM61 (input noun given)
   │      └─ exactly 1 → chain.execute()  (SUCCESS if any command in the chain applied, else FAILURE)
   ├─ FALLBACK — only if local dispatch returned FAILURE whose message == SM8.defaultText()
   │      (i.e. nothing local matched the verb at all — both the gate here and the
   │       0-chains path use SM8.defaultText(), so an author-edited SM8 can't break it):
   │      └─ GameContext.respondTo(cmd)  ← Workflow Responses table
   │             (all author-defined; the engine plants none)
   │             exact (verb,adjective,noun) match; non-FAILURE ends the sub-command
   ▼
per sub-command, in GameLoop.runOneCommandSucceeded:
   non-FAILURE → tell(resultMessage); continue the sequence
   FAILURE     → tell(resultMessage) if non-empty, else tell(SM8); stop the sequence
```

Ordering note: `CommandExecutor` (the current location + the player's pocket)
is consulted **first**; Workflow **Responses** are a *fallback* reached only
when no local command chain matched the verb at all — `CommandExecutor`
returned `FAILURE` whose message equals `SystemMessageKey.SM8.defaultText()`
(*"I can't do that."*), the sentinel the 0-chains path writes. Both the
0-chains write and `GameLoop`'s gate use `.defaultText()`, so an author who
edits `SM8` in their catalog does not disturb the fallback. A local command that
*does* match — even one that then fails its preconditions, or is ambiguous
(`SM60`/`SM61`) — is reported as-is and the Response is never tried. The
`help` / `inventory` / `quit` / `describe` Responses an author defines work
because no location or item normally defines those verbs; but an authored
**location or item** command now *shadows* a Workflow Response that shares
its `(verb, adjective, noun)` — previously the Response always pre-empted
local dispatch. (Earlier revisions ran Responses before local dispatch, and
the Workflow II pass sat above `Parser.handle` and fired once per typed line.)

`QuitException` and `UnresolvedReferenceException` short-circuit:

- `QuitException` — caught in `GameLoop.processCommand`: tell what the turn had said before it quit
  (`getTextSoFar()`), then the farewell (`SM14`), and return `QUIT` (the loop ends). Everything that collects texts
  while it runs commands (command, chain, the Workflow tables, sub-workflows, arriving, looking, speaking) catches the
  exception and rethrows it with its own texts in front (`after`), so no text is lost.
- `UnresolvedReferenceException` — thrown by `Parser` when `it` has no
  antecedent: caught in `GameLoop.processCommand`, tell the message, `CONTINUE`.
- Any other `RuntimeException` is not caught by the engine (`processClick` and `processTimeout` let it through
  as well): it passes through `AdventureRunSession` to `AdventureRunView`, which shows *"Error during game play: …"*
  with the exception's message, and the game goes on. The view also logs the exception at ERROR (the engine does not).
  The text that turn had produced is not shown, and what the turn had already changed stays changed.
  `CommandOutcome.ERROR` is never returned.

`GameLoop.processCommand(String)` is the **only** per-line entry point for typed input (a click on the picture has its own, `processClick`, and so has a timeout, `processTimeout`, both below). The
former `GameLoop.run(BufferedReader)` console read-loop has been deleted with
the CLI runner; `processCommand` now calls `GameContext.runWorkflowTwo()`
itself — once for **each** parsed sub-command of the line — rather than
relying on the caller to do it first. A conjunction-joined turn
("take x and drop y") therefore runs every Workflow II entry once per
sub-command.

### Clicks on the picture: `GameLoop.processClick`

A click on the picture is a second input stream. `GameLoop.processClick(int column, int row)`
(reached through `AdventureRunSession.submitClick`, with the same game-over and
"ended in another tab" guards as `submit`) runs **Workflow II** only: no
parsing, no `CommandExecutor`, no Responses, no Workflow I of its own. (A MovePlayer
or Look action inside a clicked Workflow II entry describes the location and so runs
Workflow I as always, while the click is still recorded.)

**Click mode.** `GameContext.clickMode` (`ClickMode`: `ON`, `OFF`; never `null`, a `null` set means `OFF`) decides
whether a click counts at all. It starts as `OFF` for every run, is set by `ClickModeAction` and is part of a saved
game (`GameSnapshotData.clickMode`; a save without one restores as `OFF`). While it is `OFF`,
`AdventureRunSession.submitClick` returns an empty result without prompt and never reaches `GameLoop.processClick`:
no turn, no SM6. The run view asks `acceptsClicks()` first, so an ignored click leaves the countdown alone.

1. `GameContext.beginClick(column, row)` records the cell (the 20 × 20 grid of the
   picture, counted from 0, column from the left, row from the top), empties the typed
   fields (verb, adjective, noun, preposition, adverb, noun 2, adjective 2) so that
   leftovers of the last typed command cannot satisfy a condition, and resets the
   "handled" flag.
2. `runWorkflowTwo()` runs as always (every Workflow II entry is tried, not only those with a
   CLICKED condition). `ClickedCondition.check()` is true only while a click in its
   area is recorded, so it is never true on a typed turn.
3. **Hit or miss.** `PreCondition.commandApplied()` is a default no-op that
   `GenericCommand.execute()` calls on each of its preconditions once all passed, just
   before its actions run (a failing action does not undo the hit; its text is told
   instead of SM6). `ClickedCondition` reacts by `GameContext.markClickHandled()`.
   `NotCondition` does not pass the call on, so `NOT_CLICKED` never makes a hit. Every
   click, hit or miss, increases `TURNS` by one before Workflow II runs (as a typed
   phrase with a verb does, so a Turns action in the clicked Workflow II entry shows the click);
   a miss tells **SM6** first. The
   Workflow II messages follow. `AdventureRunSession` then adds the usual prompt.
4. `endClick()` runs in a `finally`. `QuitException` ends the game, as in
   `processCommand`. Nothing is parsed, so there is no `UnresolvedReferenceException` to catch.

The click is not part of a saved game: `GameStateSnapshotter` does not read it.

### Timeouts: `GameLoop.processTimeout`

PAW's TIME is the third input stream: the player did nothing. `GameLoop.processTimeout()`
(reached through `AdventureRunSession.submitTimeout`, with the same game-over and "ended in
another tab" guards as `submit`) runs **Workflow II** only, like a click:

1. `GameContext.beginTimeout()` sets the timeout flag and empties the typed fields.
2. **SM35** ("Time passes...") is told, then `runWorkflowTwo()` runs every Workflow II entry;
   `TimeoutCondition.check()` is true only while the flag is set.
3. `endTimeout()` runs in a `finally`. `QuitException` is handled as in `processCommand`.
   `AdventureRunSession` adds the usual prompt.

`TURNS` is **not** increased (PAW's flowchart counts only the phrases it found;
`TODO: Review needed` in `processTimeout`).

**Settings.** `TimeAction` writes two variables, `TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY`
(1 or 0), for a duration from 0 to `InputTimeout.MAX_SECONDS` (999); a missing or other value
changes nothing. `RunLoader.load` sets both to 0 for every run, which
overwrites authored variables of those names. Being variables, they are part of a saved game; a
save without them leaves the current values. `AdventureRunSession.inputTimeout()` returns
`Optional<InputTimeout>`: empty when the game is over or the seconds are 0 or less, the seconds
capped at 999, any non-zero `TIMEOUT_START_ONLY` as true. The engine never waits itself: the
countdown runs in the browser, see
[`07-ui-and-navigation.md` § The input timer](07-ui-and-navigation.md#the-input-timer).
PAW's options 2 and 4 (timeouts on "More." and ANYKEY) have no counterpart.

## Core API contracts

The engine talks in terms of small interfaces in `com.pdg.adventure.api`:

| Interface | Contract |
|-----------|---------|
| `Action` | `ExecutionResult execute()`, `String getActionName()`, `default boolean continuesLine()` (false), `default boolean isExit()` (false; true for `ExitAction`). The unit of side effect. Always returns a non-null result. |
| `PreCondition` | `ExecutionResult check()`, `String getName()`. Returns `SUCCESS`/`FAILURE` and a message. |
| `Command` | A `CommandDescription` + an ordered `List<PreCondition>` + an ordered `List<Action>` (`GenericCommand`, the sole implementation). `execute()` runs preconditions in order and stops at the first failure (returning that failure); if all pass, it runs every action in order — a single failing action aborts the rest and returns that action's failure immediately (marked `actionFailed`), an `isExit()` action ends the list and marks the result `exit`. Unless an action failed, all non-blank action result messages (up to an Exit or a Break, if there is one) are joined into one SUCCESS result — with a line separator between two texts unless the earlier action `continuesLine()` (see [§ Joining action texts](#joining-action-texts)). There is no separate "follow-up actions" concept; every action is just the next entry in the same list. |
| `CommandDescription` | A 3-slot key `(verb, adjective, noun)`; equality is by joined-string spec. |
| `CommandChain` | An ordered list of `Command`s sharing one description; `execute()` runs, in order, every command whose preconditions pass, and stops after the first one that contains a `BreakAction` or whose result is marked `exit` (the chain's result is then marked too). |
| `HasCommands` | Implemented by anything that can match command descriptions: `Thing`, `GenericDirection`. Wraps a `GenericCommandProvider` via `CommandHandler`. |
| `Actionable` | The combination of `HasCommands` and ability to apply a command directly (used for the player's pocket and the current location). |
| `Containable` / `Container` | Items live in containers; containers expose `add`, `remove`, `contains`, `listContents`, `getMatchingCommandChain` (descends into children). |
| `Visitable` | Implemented by `Location`; tracks `timesVisited` and `lumen`. |
| `ExecutionResult` | `{ State, String resultMessage, boolean commandHasMatched, boolean exit, boolean actionFailed }`. `exit` says the table being run has to stop; `actionFailed` tells a failed action from unmet preconditions. It is set on a command's result, and `GenericCommandChain` passes it up when none of its commands applied and one of them failed in an action; the chain's text is then that action's reason (of the last such command), even when a later command of the chain only failed its condition. Workflow I and II show a chain's text only if it applied or an action failed: as in PAW, an entry whose condition fails drops silently to the next one, even when the condition has a failure text (Here → SM26). Responses surface the same text: a failing action's reason, else the last failure text. `State` is declared `FAILURE, SUCCESS` (a commented-out `UNSPECIFIED` placeholder sits first, reserved for a future tri-state; nothing depends on the ordinal order today). Every `PreCondition`, the `Wear`/`Remove` actions, `GenericCommandChain.execute` and `Location.applyCommand` now set the state **explicitly on both the pass and fail branch** instead of leaning on `CommandExecutionResult`'s `FAILURE` default — a readability/robustness pass with no behavioural change. |

## The Parser

`server/parser/Parser.java` owns line → `CommandSequence` translation. A
`CommandSequence` (`server/parser/CommandSequence.java`) is an immutable
`record(List<GenericCommandDescription> commands)` — one entry per
conjunction- or period-separated **sub-command**, in execution order (not to
be confused with a `CommandChain`, which is several candidates for the *same*
verb/adjective/noun).

`Parser.handle(String)`:

0. **Quotations are taken out first.** Any of `" “ ” „ « »` opens one, the next
   closes it, and the end of the line closes an open one. Each is parsed by a
   `Parser` of its own (so `it` and left-out verbs do not cross the quotation
   marks) and kept in `GenericCommandDescription.getQuoted()` of the sentence it
   opens in; a separator directly before it does not end that sentence. A blank
   quotation holds nothing. `GameLoop` puts the list in
   `GameContext.getQuotedSentences()` for each sub-command.
1. `withSpacedTerminators` rewrites each `"."` to `" . "` so the whitespace
   `Scanner` yields it as its own token (a `"."` can't be a vocabulary word).
2. Lower-case, then tokenise with `java.util.Scanner`.
3. For each token: `Vocabulary.findWord(token)` → `Optional<Word>`; unknown
   tokens are silently skipped. A word with a synonym is replaced by its
   canonical form, `Word.root()`: the end of the chain of synonyms, however long it is.
   Whatever is stored and compared with typed words goes through the same method on load, so
   making a word a synonym later does not cut off what already uses it: commands
   (`CommandDescriptionMapper`), the nouns and adjectives of items and locations (`DescriptionMapper`) and the
   Noun2, Adjective2, Preposition and Adverb conditions (`ConditionMappings`). The texts still show the author's
   word (`Describable.getShownNoun()` / `getShownAdjective()`, `GenericDirection.setShownWords`). Entries whose words
   come to mean the same form one chain; for items and locations (`CommandProviderMapper`) the order of the joined
   parts is that of the stored map, which the author does not control. Workflow I and II sort their entries by the root
   words, so a new synonym can move an entry.
4. A `"."` token, or a resolved word of type `CONJUNCTION` (`and`; `then` is
   its synonym), **closes the current sub-command** — if it has any content,
   it is finished via `closeSentence` and a fresh `SimpleSentence` starts.
5. Otherwise `populate` the current `SimpleSentence` by `Word.Type`:
   `VERB → verb`, `NOUN → noun`, `ADJECTIVE → adjective`; `PRONOUN` (`it`)
   sets `noun`/`adjective` from the parser's remembered last noun+adjective,
   or throws `UnresolvedReferenceException` if there is none yet.
6. `closeSentence` builds each `GenericCommandDescription(verb, adj, noun)`:
   if the sub-command has a noun but no verb and a previous sub-command of the
   **same line** had a verb, that **verb is inferred** from the previous one. A line
   never inherits the verb of an earlier line (PAW does), so a noun alone is answered with SM6; the
   one exception is a slot number after the list of saved games, see
   [Saving and loading games](#saving-and-loading-games). It then updates
   the remembered `lastVerb` / `lastNoun` / `lastAdjective` from what was
   parsed (regardless of whether execution later succeeds).
7. A turn with nothing recognisable still yields exactly one (empty)
   sub-command, preserving `GameLoop`'s bare-verb contract.

The parser now **does** split on conjunctions/periods and resolves `it`, but
still does not handle multi-noun objects, prepositions ("put X in Y"), or
articles — see [Known gaps](#known-gaps).

An unrecognisable sub-command surfaces as a `GenericCommandDescription` with
an empty verb; `GameLoop.runOneCommandSucceeded` checks for that and emits
`SystemMessageKey.SM6` (*"I was not able to understand any of that. Please try
again."*), then stops the rest of the sequence.

## CommandHandler and command lookup

Every `Thing` and `GenericDirection` composes a `CommandHandler`
(`server/parser/CommandHandler.java`):

- Wraps a `GenericCommandProvider` (a map of command-spec → `CommandChain`).
- Adds, removes, and queries commands.
- `applyCommand(description)` runs every matching chain in turn and returns
  the last result, with `commandHasMatched` flagged. (`CommandExecutor` is the
  primary entry point at runtime; `applyCommand` is used by tests and
  inner-thing dispatch.)

## CommandExecutor

`server/parser/CommandExecutor.java` dispatches **one sub-command**:

1. Collect chains matching it from the **player's pocket**.
2. Append chains from the **current location** (which descends into directions
   and items).
3. `ItemChainResolver.narrow` (a no-op unless the candidates include take/drop/wear/remove
   chains and a noun was typed) makes the commands **authored on items** pick the same item
   the [Auto item actions](#auto-item-actions-autotake-autodrop-autowear-autoremove) would. A
   chain counts as a take, drop, wear or remove chain if it contains a `TakeAction`,
   `DropAction`, `WearAction` or `RemoveAction` (a chain built from other actions is left to
   the ranking below) **and the item itself holds that chain**; the item comes from the action.
   A chain authored elsewhere, e.g. on a location ("wear neoprene suit" at the west dunes),
   is left to the ranking too, whatever container the item is in. The origin of each chain (pocket or
   location) is known from which of the two lookups returned it. Then: a typed adjective keeps
   only the items with exactly that adjective when any exists in either container (otherwise it
   is ignored); take **honours the location**, the others **the pocket** — the candidates from
   the other container are dropped when the honoured one has any; items with the same
   adjective and noun collapse to one chain. For wear and remove only *fitting* items count
   (wear: wearable and not worn; remove: worn), so wearing one suit and carrying another
   removes the worn one. When the honoured container has no candidate the executor answers
   itself, from the typed noun (or the item's description when it is a single item): for take
   and drop only if the other container holds several distinct items — `SM25` ("I already have
   the suit.") / `SM49` ("I don't have the suit."); for wear and remove always, since an item
   that is not carried can be neither worn nor taken off — `SM49` / `SM50`. Carried suits none
   of which fit also get a noun answer (`SM50` for remove, `SM29`/`SM40` for wear). A clash
   among fitting items in the honoured container is left to the passes below, which end in
   `SM61`. A bare verb with no noun is not touched.
4. `reduceCommandChains` narrows the remaining candidates in four passes:
   - **drop empty chains** (no commands);
   - **`reduceByAdjective`** — `GenericCommandProvider` treats an empty
     stored adjective as a wildcard. Drop chains with a non-empty,
     non-matching adjective; then, if any *exact*-adjective chain remains,
     also drop the wildcards so the specific one wins;
   - **`reduceByNoun`** — same wildcard/specificity rule for the noun (a
     bare `jump` chain must lose to a `jump sea` chain when the input names
     the sea);
   - **`reduceToBestRankedChains`** — when several candidates still overlap,
     rank each by how strongly its *own* currently-satisfied,
     precondition-gated commands back it and keep only the best tier:
     **1** = has a gated command whose actions really do something;
     **2** = nothing discriminating (an unconditional branch, or a real
     branch with no precondition of its own); **3** = has only a gated
     *excuse* (informational-only actions explaining why this candidate is
     wrong). Uses `PreCondition.isDeterministic()` (a `ChanceCondition` is
     skipped, never pre-rolled) and `Action.isInformationalOnly()`. A tie
     across all candidates is left as genuine ambiguity.
5. 0 chains → failure, `SystemMessageKey.SM8` (*"I can't do that."*).
6. >1 chains → failure; `SM60` (*"What should I &lt;verb&gt;?"*, no input
   noun) or `SM61` (input noun given), each `String.format`-filled.
7. exactly 1 → `chain.execute()`, returned as-is (no `clarifyExecutionOutcome`
   on this path). `GenericCommandChain.execute` returns `SUCCESS` if **any**
   command in the chain applied — joining only the non-blank result messages
   of the commands that succeeded — otherwise `FAILURE` carrying the last
   command's failure message.
8. On the 0/>1 paths only, `clarifyExecutionOutcome` fills an empty
   `resultMessage` (FAILURE → SM8; its `SUCCESS → SM15 "OK."` branch is
   unreachable, since those paths always carry `FAILURE`). The single-match
   path is no longer normalised: `GameLoop.runOneCommandSucceeded` returns
   early for any non-FAILURE result and tells its message verbatim, so a
   successful command whose actions produced no text now prints a **blank
   line** where the old `GameLoop` tail would have substituted `SM15
   "OK."`. An *empty* FAILURE message is still replaced with `SM8`.

The message templates are deliberately generic so the surrounding game text
supplies most of the narrative.

## Workflow I, Workflow II and Responses

The `Workflow` (`server/engine/Workflow.java`) holds three
`TreeMap<CommandDescription, …>` tables, plus the [sub-workflows](#sub-workflows) as lists. The domain names for the *authored*
entries in them are **Workflow II**, **Workflow I** and **Responses**
([`03-domain-model.md` § Workflow](03-domain-model.md#workflow)); the engine
names for the maps are `workflowTwo`, `workflowOne` and `responses`.

- **`workflowTwo` (Workflow II)** — every entry executed once
  *after each parsed sub-command* (`GameLoop.processCommand` calls
  `GameContext.runWorkflowTwo()` after dispatching it, successful or not), in a deterministic order: alphabetical by verb, then adjective,
  then noun (an explicit `Comparator`, not the `TreeMap`'s own key
  ordering). The author's Workflow II entries are layered on by
  `WorkflowMapper.populate`.
- **`workflowOne` (Workflow I)** — run whenever the current
  location's description is (re)shown, via `GameContext.runWorkflowOne()` →
  `Workflow.runWorkflowOne()`, which **returns** the matched entries'
  joined message rather than telling it. Two callers append it *after* the
  description: `MovePlayerAction` (arrival by movement, after the arrival
  description) and `LookAction` (the action an author puts in their
  `describe` / `describe here` Response, so an explicit look re-fires them). They re-fire on every redescribe by
  design; an author who wants "only once" adds a guard condition. The table is
  adventure-wide, so an entry is scoped to a location with a *player is at*
  precondition. **Known limitation:** the explicit-look path is bypassed when
  a location / pocket command matches `describe` / `look` (it wins
  before the Response is consulted), or when a `DescribeAction` is attached to
  a command instead of a `LookAction`; firing on arrival by movement is unaffected. The author's Workflow I entries are layered on by `WorkflowMapper.populate`.
- **`responses` (Responses)** — consulted only as a *fallback*,
  after `CommandExecutor` (pocket + current location) has been tried and
  returned `FAILURE` with the `SM8` sentinel text — i.e. only when nothing
  local matched the sub-command's verb at all. Match by exact
  `CommandDescription` first; failing that, by **wildcard noun** (see below).
  The engine plants **no** Responses; every one comes from the author's
  `WorkflowData` via `WorkflowMapper.populate`. A playable adventure typically
  defines (the words `describe`, `inventory`, `help`, `quit` and their synonyms are
  taken from the author's vocabulary; the engine seeds none of them):

| Verb | Typical Response |
|------|------------------|
| `help` | `MessageAction` with the help text. |
| `inventory` | `InventoryAction` listing the player's pocket. |
| `quit` | `QuitAction` (raises `QuitException`), usually after a `MessageAction`. |
| `describe` (and `describe here`) | `LookAction`: the current location's look description (`Location.getLookDescription()` — the full text), sets the current picture, then appends the Workflow I output. |
| `describe ~` | `ExamineAction`: the long description of the named item that is carried or here, else the `SM26` message. |

  There is no built-in `load` Response — an adventure is loaded only when a run
  starts (`AdventureRunSessionFactory` via `RunLoader`).

Because Responses are now a post-`CommandExecutor` fallback rather than an
interceptor, an authored **location or item** command that shares a
Response's `(verb, adjective, noun)` wins over that Response (local dispatch
succeeds, or fails with a *specific* message, so the fallback is never
reached). A Response is consulted only for verbs with no local handler; when
it is reached, a non-FAILURE result ends the sub-command, and a FAILURE
result (including the default empty `CommandExecutionResult` when no Response
matched) falls through to `GameLoop`'s FAILURE handling (its message if any,
else `SM8`). The runtime map is named `responses` and its lookup is
`Workflow.respondTo(cmd)` / `GameContext.respondTo(cmd)`. (The *persisted*
model field on `WorkflowData` keeps its older name `interceptorCommands` — a
document-schema rename is a separate migration.)

### Wildcard noun `~`

`VocabularyData.WILDCARD_NOUN` (`"~"`) is the engine's equivalent of PAW's
`_` ("any word") in a Response. `Workflow.respondTo` resolves a Response in
this order and takes the first hit:

1. exact `(verb, adjective, noun)`;
2. `(verb, adjective, "~")`;
3. `(verb, "", "~")`.

`~` also matches an **empty** input noun. That is deliberate: `Parser` silently
drops words that are not in the vocabulary, so `take xyzzy` reaches the engine
as a bare `take` — PAW's "unknown word" case, which likewise triggers `GET _`.
An exact Response therefore always beats a wildcard one. (`Workflow.workflowTwo`
also contains an unrelated sentinel keyed `("~", "~", "~")` — the turn prompt;
Workflow II and Responses are separate tables, so they never collide.)

`~` is a real, persisted NOUN `Word` in each adventure's vocabulary, because a
command's noun is a `@DBRef` and `CommandDescriptionMapper` resolves it with
`findWord(...)`. `VocabularyData.ensureWildcardNoun()` creates it on demand
(its own "does it exist?" guard rather than a seeded-once flag, so adventures
that pre-date it pick it up, and an existing same-text word is never retyped);
the Response and sub-workflow entry editors (`SingleCommandEditorView`, types
`RESPONSE` and `SUB_WORKFLOW`) call it on load, and it is saved with the adventure. `WordEditorDialogue` refuses to
rename, retype or turn `~` into a synonym.

### Sub-workflows

`Workflow` keeps each sub-workflow as a list of (words, `Command`) in the author's order
(`addSubWorkflow`, `addSubWorkflowEntry`), keyed by id; no chains are built. `CallAction` calls
`GameContext.callSubWorkflow(id)`, which hands `Workflow.call` the words of the sub-command being
dispatched.

- **Which entries run** is decided by whoever started the nearest table that is not a sub-workflow, held
  in a flag that is set for that run and restored afterwards. `runWorkflowOne` and `runWorkflowTwo` set *every entry*;
  `whileMatchingWords` (used by `SpeakAction` for each order) and the default (Responses, location and
  item commands) set *matching*. A table called from a table inherits it; a Workflow I that runs in
  the middle of a Response runs every entry in its calls, and the Response goes on matching afterwards.
- **Matching** is `CommandLookup.matches(entry, typed)`: the verb is the same and either adjective and
  noun are the same, or the entry's noun is `~` and its adjective is the same or empty. An entry
  without a verb matches nothing. Unlike `CommandLookup.find`, `~` is no fallback.
- **The entries run top to bottom**, in both modes. Their non-blank messages are joined with line
  separators. An entry with unmet preconditions is skipped **without its message**.
- An entry whose result is marked `exit` ends the table. One marked `actionFailed` ends it too, after its
  message is taken. A successful entry that contains a `BreakAction` skips later entries with the same
  words.
- **For a table that ran, `call` returns a fresh `SUCCESS` result**, so neither the exit mark nor a failure reaches the caller,
  which carries on with its next action.
- **Depth:** at most `Workflow.MAX_CALL_DEPTH` (10) calls inside one another, as in PAW. An 11th does not
  run: it returns `FAILURE` with `SM83` and logs a warning, so for the table that made it this is a failing
  action. An unknown id does nothing and logs a warning.

In Workflow I and II an exit result ends the table (`getExecutionResult`) without marking the table's own
result, and a failing action stops its own entry only.

## Pictures

`GameContext` carries one piece of picture state, `currentPictureId`
(`getCurrentPictureId()` / `setCurrentPictureId(id)`): the id of the picture
the play screen should show, or `null` for none. It is session state only — the
engine never reads it back. `AdventureRunView.refreshPictureDisplay()` hands it to
`PictureDisplay.show`, which compares it with what it last drew, after the opening arrival and after every submitted
line, and shows or hides the picture panel (an id that matches no picture — one
deleted meanwhile, say — just hides the panel).

Four things write it:

| Writer | When | Value set |
|--------|------|-----------|
| `MovePlayerAction` | The player walks into a location (including the opening arrival of a run) | By `GameContext.getPictureMode()` (below): DEFAULT — `Location.getArrivalDescription().pictureId()`, the location's default picture on the **first** visit only and `null` on every repeat visit, which *clears* whatever was showing; ON — `Location.getVisiblePictureId()` on every visit; OFF — `null` |
| `describe` / `describe here` Response with a `LookAction` | An explicit look / describe | `Location.getLookDescription().pictureId()` — the default picture **every** time |
| `PictureAction` | An author-placed action | Its own `pictureId`, kept until the next move, look or Picture action |
| `PictureModeAction` | An author-placed action | Nothing now: it sets the picture mode, which only `MovePlayerAction` reads |

**Overlays.** `GameContext` also holds the pictures laid over areas of the picture on show.
`showOverlay(column, row, width, height, pictureId)` (called by `OverlayAction`) records one for the cells of the
20 × 20 grid (`PictureGrid.SIZE`) that start at (column, row) and span width × height; it does nothing if no
picture is on show, a value is missing, the width or height is below 1, or the area reaches off the grid.
A later overlay on exactly the same area replaces the earlier one and goes on top; any other, overlapping or not,
is added on top. `getOverlays()` returns them oldest first. `setCurrentPictureId` clears them when the id changes (setting the same id, as a look does, keeps them;
they are not remembered for a picture that is shown again later),
and `GameStateSnapshotter.restore` calls `clearOverlays()`: overlays are not part of a saved game.
`AdventureRunView` draws them in a layer over the picture, each stretched to its area; the layer lets clicks
through to the picture.

**Picture mode.** `GameContext.pictureMode` (`PictureMode`: `ON`, `OFF`, `DEFAULT`; never `null`, a `null`
set means `DEFAULT`) decides what an arrival shows. It starts as `DEFAULT` for every run (reset with the other context
state in `AdventureRunSessionFactory`) and is part of a saved game (`GameSnapshotData.pictureMode`; a save without one
restores as `DEFAULT`). It does not touch `LookAction` or `PictureAction`, and the darkness gate below applies in every mode.

**Ink and paper.** `GameContext.ink` and `.paper` (`GameColour`, `null` = default, the start value of every run) are part
of a saved game (`GameSnapshotData.ink`, `.paper` as `#RRGGBB`; missing or malformed restores as default). The run view
starts a turn's text in the ink in force before the turn, follows the markers in it, and writes the question in the ink
in force after it. The paper is read after each turn, like the picture. `LoadGameAction` puts a marker in front of its
text when the restored ink differs. `SpeakAction` does not frame a reply that has no visible text, and keeps ink
markers at the edges of a reply outside the frame, so the whole sentence is in the reply's ink. Known limit: when a
later action of the same command fails, only the failure text is told, so a marker before it is lost; the failure text
keeps the old colour and the new ink starts with the question.

Both description methods return a `Location.LocationDescription(text,
pictureId)` record. In both, the picture is withheld (`null`) when the player
cannot see: `Location.getPerceivedLight()` — the location's own `lumen` plus
the `lumen` of every light-emitting item lying in the location *or* carried —
is below `MINIMUM_LIGHT_TO_SEE` (10). A location's default `lumen` is 50, so
only authored darkness hides a picture.

Other describe paths — `ExamineAction` and author-placed
`DescribeAction`s — never touch the picture. `PictureAction` is
`isInformationalOnly()` (like `MessageAction`): when the dispatcher ranks
candidate commands, a gated command made only of informational actions counts as
an *excuse*, not a real action (see [§ CommandExecutor](#commandexecutor)).

## Wiring conventions

The engine plants no global commands: `help`, `inventory`, `quit`, `describe` and
the rest are Responses the author defines (see [§ Workflow](#workflow)). The
wirings below are part of the game's behaviour.

### Look / describe

Things are not given an individual `describe` command. Describing works through
author-defined workflow Responses instead (see [§ Workflow](#workflow)):

- `describe` / `describe here` (`LookAction`) emit the current `Location`'s
  `getLookDescription()` — the full `getLongDescription()` text plus the
  location's picture — and then run Workflow I.
- `describe ~` (`ExamineAction`, see [§ Examining things](#examining-things)) emits the long description of the
  named item that is carried or here.

Both always yield the **full** description. Only `MovePlayerAction` uses the
visit-aware `Location.getArrivalDescription()`. Which of them also sets the
picture, and when, is covered in [§ Pictures](#pictures).

### Take / Drop (with worn handling)

> **Scope note.** This is the former console / demo-adventure wiring, which no longer exists in code.
> The authoring UI's `ItemEditorView` no longer generates take/drop commands for
> items; browser-authored adventures use the `~` Responses with the AutoTake / AutoDrop
> / AutoWear / AutoRemove actions instead (see
> [§ Auto item actions](#auto-item-actions-autotake-autodrop-autowear-autoremove)).

For each item, `setUpTakeCommands(item)` registers four commands on the item:

1. **`get` (already-carried)** — `MessageAction(SystemMessageKey.SM25, filled
   with the item description)` — *"I already have the %s."*. Pre-condition:
   `CarriedCondition`.
2. **`get` (success)** — `TakeAction` (delegates to `MoveItemAction(item, pocket)`).
   Pre-conditions: `Not(Carried)` AND `HereCondition`.
3. **`drop` (worn)** — `DropAction`, then a second action appended to the
   same command's action list, `RemoveAction` (move to current-location
   container, then un-wear). Pre-condition: `WornCondition`.
4. **`drop` (plain)** — `DropAction`. Pre-conditions: `Not(Worn)` AND
   `Carried`.

This is the canonical example of a multi-action command: dropping a worn
item performs the drop AND the unwear in one player turn, because
`RemoveAction` is simply the second entry in that command's `actions` list
(`dropAndRemoveCommand.addAction(...)`) — see
[§ Core API contracts](#core-api-contracts) for how `execute()` walks that
list.

### Wear / Remove

`setUpWearCommands(item)` flips `isWearable=true` and registers:

1. **`wear`** — `WearAction`. Pre-condition: `Carried`.
2. **`remove`** — `RemoveAction`. Pre-condition: `Carried`.

### Examining things

A thing carries no examine command of its own. An author's `describe ~` Response
(`ExamineAction`, a noun-driven action like AutoTake) resolves the noun the player typed
against the pocket and then the current location and emits that item's
`getLongDescription()`; with no such item it emits `SM26`. The long description of an item that
can hold things ends with `SM85` ("The %s holds:") and its `listContents()`, or `SM53` ("nothing.")
if it is empty; what those things hold in turn is not listed. A `DescribeAction` that names the item prints the same.
Because Responses are only a fallback, an item or location command for the same verb and
noun still wins.

### Acting on the typed item

Move Item, Destroy and Light normally name their item; the Carried, Here and Worn conditions do too. Each
can instead be set to *the item the player typed* (`typedItem` in its data class; the business
objects expose `isTypedItem()` and a `typedItem(...)` factory). Take, Drop, Wear and Remove have no
such box: AutoTake, AutoDrop, AutoWear and AutoRemove are their typed forms, and Examine is Describe's.

The three actions resolve the noun and adjective of the current sub-command like AutoDrop
(`AbstractNounItemAction.findTypedItem`): the actor's pocket first, then where the actor is. An item that
merely lies there counts, too; an author who wants only carried items adds a Carried condition. Several kinds
of item in the pocket are `SM61`; among several that all lie where the actor is, the first is taken without a
question. No noun, or an item that is known but not here,
is `SM28`; a noun that is no item is `SM8`. The conditions use `NamedItems.in(container)`: Carried
looks in the actor's pocket (`SM28` on failure), Here in the actor's place (`SM26`), Worn at the
worn items of the pocket (`SM50`). The typed adjective narrows the choice whenever an item has it.
This lets one `give ~` Response, with a second-noun condition, serve every item.

### Workflow

The engine adds nothing here: the author's Workflow I, Workflow II, Responses and Sub-workflows
are layered on by `WorkflowMapper.populate` (see
[§ Workflow I, Workflow II and Responses](#workflow-i-workflow-ii-and-responses)).

A `describe` / `describe here` Response with a `LookAction` shows
`gameContext.getCurrentLocation().getLookDescription()`, whose text is
always the **full** description; the action also stores the description's
picture id in `gameContext.currentPictureId` and appends the Workflow I output.
`Location` splits the concerns:

- `getLongDescription()` — the full description (`super.getLongDescription()`
  plus exits and visible items). Used by every *explicit* describe/examine
  path: the `ExamineAction` and author-placed `DescribeAction`s, and — via
  `getLookDescription()`, which pairs it with the picture — the `LookAction`.
- `getArrivalDescription()` — visit-aware: the full description on the first
  visit (`timesVisited == 0`), the short description on every later visit,
  plus exits and items — paired with the location's picture on the first
  visit only. Used only by `MovePlayerAction` when the player walks in.

`MovePlayerAction` still increments `timesVisited` *after* reading the arrival
description, so the first walk-in shows the long form and the next shows the
short one. An explicit describe never touches the counter.

## Action catalog

Every `Action` extends `AbstractAction` (which extends `IdedAction`) and is
constructed with a `MessagesHolder`. `getActionName()` returns the simple class
name; equality is name-based, intentionally allowing two distinct instances of
the same kind to behave equivalently. Fixed engine feedback text now comes from
`SystemMessageKey.SMnn.defaultText().formatted(...)` rather than
`MessagesHolder` negative-id lookups; the SM ids below are the current wiring.

The main kinds, all author-placeable:

| Action | One-line role |
|--------|---------------|
| `MessageAction(text)` | Emit a literal text as SUCCESS. |
| `DescribeAction(supplier)` | Emit `supplier.get()` (used for thing & location descriptions). AI augmentation is wired but commented out. |
| `TakeAction(item, pocket, msgs)` | Move `item` into the pocket via `MoveItemAction`; emits `SM36` (taken) / `SM26` (not here). Used by the `get` command. |
| `DropAction(item, container, msgs)` | Move `item` into the supplied container via `MoveItemAction`, and automatically remove it from its parent container; emits `SM39` + the item description, and the item is no longer worn. If the container refuses it, the result is that of `MoveItemAction` (e.g. `SM54`, full) and the item stays carried, and worn if it was. Used by the `drop` commands. |
| `AutoTakeAction(gameContext, allItems)` | **AutoTake.** Resolve the item from the typed noun and take it — see [§ Auto item actions](#auto-item-actions-autotake-autodrop-autowear-autoremove). |
| `AutoTake2Action(place, placeName, gameContext, allItems)` | **AutoTake2** (PAW's AUTOT). Take the typed item out of one place — see [§ AutoTake2](#autotake2). |
| `AutoDropAction(gameContext, allItems)` | **AutoDrop.** Resolve the item from the typed noun and drop it into the current location. |
| `AutoWearAction(gameContext, allItems)` | **AutoWear.** Resolve the item from the typed noun and wear it (delegates to `WearAction`). |
| `AutoRemoveAction(gameContext, allItems)` | **AutoRemove.** Resolve the item from the typed noun and take it off (delegates to `RemoveAction`). |
| `SaveGameAction(gameContext, snapshotter, savedGameService)` | **SaveGame.** Save the running game into the typed slot or the first free one — see [§ Saving and loading games](#saving-and-loading-games). |
| `LoadGameAction(gameContext, snapshotter, savedGameService)` | **LoadGame.** List the player's saves, or restore the typed slot in place. |
| `LightAction(item, lumen)` | Set the item's light level absolutely; emits `SM66`. |
| `PictureModeAction(mode, gameContext)` | Set `gameContext.pictureMode`; always SUCCESS with no text (informational-only). |
| `ClickModeAction(mode, gameContext)` | Set `gameContext.clickMode`; always SUCCESS with no text (informational-only). |
| `InkAction(ink, gameContext)` | **INK.** Set `gameContext.ink` and return an ink marker (`FontMarkup.inkMarker`), so the text after it is in the new colour; `continuesLine()`, informational-only. `null` is the default ink. |
| `PaperAction(paper, gameContext)` | **PAPER.** Set `gameContext.paper`; always SUCCESS with no text (informational-only). `null` is the default. |
| `PictureAction(pictureId, gameContext)` | Set `gameContext.currentPictureId` so the play screen shows that picture; always SUCCESS with no text (informational-only). |
| `OverlayAction(x, y, width, height, pictureId, gameContext)` | Call `gameContext.showOverlay` to lay the picture over that area of the picture on show; always SUCCESS with no text (informational-only) — see [§ Pictures](#pictures). |
| `DoAllAction(scope, place, gameContext)` | **Do All** (PAW's DOALL). Repeat the typed command for every item that fits — see [§ Do All](#do-all). |
| `CallAction(subWorkflowId, gameContext)` | **Call** (PAW's PROCESS). Return `gameContext.callSubWorkflow(id)` — see [§ Sub-workflows](#sub-workflows). Authorable via the "Call" action editor. |
| `ExitAction()` | **Exit** (PAW's DONE). Silent `SUCCESS` with `isExit()` true: ends the command's action list and the table being run. Authorable via the "Exit" action editor. |
| `SpeakAction(gameContext, allItems)` | **Speak.** Finds the addressee by the typed noun among items with Orders (the actor's place first, then what it carries; `SM81` if several differ, `SM82` if the thing has no orders, `SM26`/`SM8` if it is not there). For each quoted sentence it sets that sentence's words, makes the addressee the actor and runs its Orders (`CommandLookup`, inside `whileMatchingWords`, so a Call in an order picks entries by the order's words), framing the answer with `SM78` (the article is part of the message); an empty verb answers `SM6`, an unknown order `SM8`; the first failure ends the rest. Words and actor are restored afterwards. `SM79` without a quotation (so a Speak inside an order cannot recurse), `SM80` without a noun. |
| *(the actor)* | While a character carries out an order, `GameContext.getActor()` is that character: Take, Drop, the Auto actions, Examine, Inventory and the Carried and Here conditions then use its contents and the place it is in (`getActorContainer` / `getActorPlace`). An actor that holds nothing or is nowhere gets `SM8` (Examine only needs it to be somewhere). Workflow I always run for the player. |
| `MoveItemAction(item, dest, msgs)` | The primitive: add the item to `dest`, then remove it from its parent if any; an item `dest` refuses stays where it was. An item that really moved is no longer worn. Emits `SM56` (moved) / `SM54` (full) / `SM65` (refused). |
| `WearAction(wearable, msgs)` | If `isWearable && !isWorn`, set `isWorn=true`, `SUCCESS` + `SM37`; else `FAILURE` + `SM40`. Interpolates `thing.getStrippedBasicDescription()` (article-less — the `SMnn` texts already carry *"the %s"*). |
| `RemoveAction(wearable, msgs)` | Inverse of `WearAction`; clears `isWorn`; `SUCCESS` + `SM38` / `FAILURE` + `SM41`. Also interpolates the *stripped* (article-less) description. |
| `MovePlayerAction(destination, gameContext, variableProvider)` | Set `gameContext.currentLocation = destination`, run `DescribeAction` over `destination.getArrivalDescription()` (visit-aware: long on first visit, short thereafter), set `gameContext.currentPictureId` by the picture mode (DEFAULT: from that description; ON: `destination.getVisiblePictureId()`; OFF: none), record the `VISITED` variable, increment `timesVisited`, then append the Workflow I' output. |
| `InventoryAction(pocketSupplier)` | Return the carried-items header (`SM9`) followed by `pocket.listContents()`, one per line, as its result message. |
| `DiagnoseVariableAction(name, vars)` | **DIAGNOSE_VAR.** Return `name : value` as its result message, e.g. `VISITED : 14`, with the variable's current value. A variable that does not exist prints a hyphen (`ghost : -`) and is not created. Always `SUCCESS`. |
| `DiagnoseVariablesAction(vars)` | **DIAGNOSE_VARS.** Return every variable currently in the shared provider as `name : value`, one per line in a single message, sorted by name ignoring case; a single hyphen if there are none. Always `SUCCESS`. |
| `TimeAction(seconds, onlyWhileNothingTyped, vars)` | **TIME.** Write the timeout settings into `TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY` (see [§ Timeouts](#timeouts-gameloopprocesstimeout)). A missing duration or one outside 0 to 999 changes nothing. Silent, always `SUCCESS`. Authorable via the "Time" action editor. |
| `TurnsAction(vars)` | **TURNS.** Return "You have taken x turn(s)." as its result message where x is the `TURNS` variable (0 if it does not exist): `SM17`, the number, `SM18`, `SM19` unless x is exactly 1, `SM20` — see [§ The TURNS variable](#the-turns-variable). |
| `QuitAction()` | Throw `QuitException`, whose message is the farewell `SM14`. Texts said before it in the same turn are told first. |
| `SetVariableAction(name, value, vars, msgs)` | Write `Variable(name, value)` into the `VariableProvider`. 
The variable itself is *defined* at authoring time (`AdventureData.variables`); at load, `AdventureMapper.mapToBO` 
has `VariableMapper` put each authored variable at its start value into the run's own `VariableProvider` (one stored
without a value starts at 0), so every game starts from the authored state. `RunLoader` then sets `TURNS`, `PROMPT`,
`TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY` to 0, also when the author defined a variable of one of these names. |
| `MesAction(text/messageId, ...)` | **MES.** Same as `MessageAction` (literal or catalog lookup, with font), but `continuesLine()` is true. Authors see it as "Msg". |
| `PrintAction(name, vars)` | **PRINT.** Return the variable's current value as a plain number; `continuesLine()` true, informational-only. An unknown variable throws `ConfigurationException`. |
| `AddVariableAction(first, second, vars)` / `SubtractVariableAction(first, second, vars)` | **ADD / MINUS** (via `AbstractTwoVariablesAction`). Read both variables, write `second + first` / `second - first` into the second; the first is unchanged; always `SUCCESS`, no text. Either variable unknown → `ConfigurationException` ("Variable X does not exist!"). The result is not clamped (PAW keeps a flag within 0..255). |
| `ListAtAction(container)` | **LISTAT.** Prints the container's `listContents()` (the item list form of a location, no heading such as SM1 or SM9), or SM53 "nothing." if the container is empty. Always `SUCCESS`; ends its line like any ordinary action. The mapper resolves the container id with `requireMappedContainer`, so a location's container and the pocket both work. |
| `NewLineAction()` | **NEWLINE.** Result text is a line separator and `continuesLine()` is true, so `GenericCommand` keeps it (a blank text is only dropped for ordinary actions) and adds no separator after it. After a line-continuing action (Msg, SystemMsg, Print) it ends their line; after an ordinary action it leaves an empty line. Alone in a command it prints nothing, because the run session drops blank lines. |
| `SysMesAction(messageKey)` | **SYSMESS.** Shows the text of a `SystemMessageKey`, looked up when the action runs, so it carries the running adventure's own wording (overrides bound for the turn). `continuesLine()` is true, as in PAW. The mapper throws `ConfigurationException` for an unknown key id. Authors see it as "SystemMsg". |
| `RandomAction(name, vars)` | **RANDOM.** Write a random integer from 0 to 99 inclusive into the variable. A variable that does not exist is created — no `ConfigurationException`. Always `SUCCESS`, no text. |
| `IncrementVariableAction(name, vars, msgs)` | Read the variable, parse it as an integer, write `+1`. |
| `DecrementVariableAction(name, vars, msgs)` | Same, `-1`. |
| `CreateAction(thing, containerSupplier, gameContext)` | Put `thing` into the supplied container with `Container.place`, which unlike `add` does not ask `isContainable()`, then take it out of the one it was in. A container that is full (`SM54`) or inside the thing itself (`SM65`) refuses it, and it stays where it was; a thing that is already there stays there. Anywhere but in the pocket the thing is no longer worn. Emits `SM58` only if `GameContext.playerNoticesChangeIn(container)`; otherwise the thing is placed without a message. Authorable via the "Create Item" action editor. |
| `DestroyAction(thing, gameContext)` | Remove `thing` from its current parent container. Emits `SM57` only if `GameContext.playerNoticesChangeIn(parent)`, asked before the removal; otherwise the thing is removed without a message. Authorable via the "Destroy" action editor. |
| `GameContext.playerNoticesChangeIn(container)` | Whether the player would notice a change in a container: it is the player's pocket (felt even in the dark) or the item container of the current location, unless that location is too dark to see (`Location.isTooDarkToSee()`). Any other container, a chest or bag included, goes unnoticed. Location and pocket are read on every call, as the player moves. |
| `BreakAction(msgs)` | Stop execution of the current command chain immediately and return the supplied message as SUCCESS. Used to short-circuit multi-action chains when a condition is met. Authorable via the "Break" action editor. |

### Joining action texts

`GenericCommand.execute()` collects the result messages of its actions in order. A line separator is inserted between two texts **unless the previous contributing action returned `continuesLine() == true`**; only `MesAction`, `SysMesAction`, `PrintAction` and `NewLineAction` do (PAW's MES, SYSMESS, PRINT and NEWLINE, which print without a new line; MESSAGE ends the line). Blank texts are skipped, except that a blank-but-non-empty text from a line-continuing action (a lone space) is kept as the separator before the next text. The rule applies within one command's action list only — joins further up (`GenericCommandChain`, `Workflow`, the run view) do not carry it, and font changes still start a new bubble in the run view.

Actions that show text (`Turns`, `Diagnose Variable(s)`, `Inventory`) return it as their result message instead of calling `GameContext.tell` themselves, so their text takes its place among the other actions' texts; a direct `tell` would appear before the command's collected output.

### The PROMPT variable

PAW's flag 42 (which fixes the question asked for input) is one ordinary variable,
`VariableProvider.PROMPT_VARIABLE_NAME` (`PROMPT`), listed by `VariableChoices` next to `VISITED` and `TURNS`.

- **Start.** `RunLoader.load` sets it to 0, for every run, including a run that takes over
  from another; the factory also hands the shared provider to `AdventureRunSession`.
- **Reading.** `AdventureRunSession.prompt()` reads it each time a question is needed (after the opening room and after
  every turn, so a Workflow II entry that set it already steers that turn's question). `promptKeyFor(value)`: below 2
  (0, the start value; 1; negatives) leaves the choice to a random pick of SM2 to SM5; 2 to 5 pick that system message;
  above 5 wraps around with `2 + (value - 2) % 4` (6 is SM2, 7 SM3, 8 SM4, 9 SM5, 10 SM2, ...). The text is read through
  `defaultText()`, so the adventure's overrides apply. A session built without a provider (tests) always picks at random.
- **Saved games.** Like every variable it is part of the snapshot.
- **Differs from PAW.** PAW only honours a flag value that is a valid message number; wrapping above 5 and treating 1
  and negatives as "not set" is this project's choice.

### The TURNS variable

PAW counts every valid phrase the parser extracts in flags 31 and 32; here that count is one ordinary variable,
`VariableProvider.TURNS_VARIABLE_NAME` (`TURNS`), which authors can read in the variable conditions and write with
Set / Increment / Decrement Variable like any other (`VariableChoices` lists it next to `VISITED`).

- **Start.** `RunLoader.load` sets `TURNS` to 0 after the adventure is loaded, for every
  run, including one that takes over from another run in the same browser session.
- **Counting.** `GameLoop.runOneCommandSucceeded` calls `VariableProvider.increment` once per sub-command, right
  after the empty-verb check and before dispatch, as PAW does before it scans the response table. So input that was
  not understood (SM6) is not a turn; each phrase of a conjunction-joined line is one; a phrase that then fails is
  still one, and the phrases after the failing one are never attempted and so not counted. The command being run
  already counts, so `TURNS` is 1 while the first command executes.
- **Loops without a provider.** The two-argument `GameLoop` constructor counts into a provider of its own that nobody
  reads; the factory passes the run's own `RunContext.variables()`.
- **Saved games.** The snapshot stores every variable, so a loaded game continues from the saved count.
- **Printing.** `TurnsAction` joins `SM17`, the number, `SM18`, `SM19` (omitted for exactly 1) and `SM20` with no
  separator of its own: the spaces are part of the texts (`SM17` ends in one, `SM18` starts with one), so an adventure
  that rewords them must keep them. All four are read through `defaultText()`, so the adventure's overrides apply.

### Action behavioural detail

- **`MessageAction`** has two forms in practice: a literal string supplied at
  construction (used widely) and a runtime lookup against
  `MessagesHolder.getMessage(id)`, where `id` is the message's own id (the
  key `RunLoader` registers it under). An id with no registered
  message is used as the literal text.
- **`DescribeAction`** uses a `Supplier<String>` so the description is computed
  at execute time. The current implementation simply returns
  `target.get()`; the commented-out `fillThroughAI(...)` calls Spring AI
  Ollama with a fantasy-novelist system prompt to elaborate on 100 words. A
  rebuild SHOULD make this a configurable enhancement layer rather than an
  inlined branch.
- **`MoveItemAction`** is the only action that mutates the world's container
  graph. Capacity is enforced via `Container.getMaxSize() vs getSize()`.
- **`MovePlayerAction`** also describes the destination — moving and looking
  are deliberately one user-perceptible event.
- **Loading an adventure** is no action: `RunLoader` builds every run from
  the stored adventure (see
  [§ AdventureRunSession](#adventurerunsession-the-in-browser-play-surface)).
  The old player-facing `load <ulid>` command went away with the CLI runner.

### Auto item actions (AutoTake, AutoDrop, AutoWear, AutoRemove)

Modelled on PAW's `AUTOG`/`AUTOD`/`AUTOW`/`AUTOR` (see
`docs/specs/ProfessionalAdventureWriter_TechnicalGuide.html`). Unlike
`TakeAction` etc., they are **not bound to one item**: they take the item from
what the player typed. The intended use is a single Response keyed on the
wildcard noun (see [§ Wildcard noun](#wildcard-noun-)) — e.g. `take ~ → AutoTake`,
`drop ~ → AutoDrop`, `wear ~ → AutoWear`, `remove ~ → AutoRemove` — which then serves
every item in the adventure. They carry no parameters (`AutoTakeActionData`
etc. are empty).

All four extend the package-private `AbstractNounItemAction`, which reads
`GameContext.getCurrentVerb()` / `getCurrentNoun()` / `getCurrentAdjective()` (set per
sub-command by `GameLoop`) and resolves the item with `resolve(honoured, other, suitable)`.
Each action **honours one container first**: AutoTake the **location**, AutoDrop, AutoWear
and AutoRemove the **pocket**. Only a clash *inside* the honoured container is ambiguous;
the other container is consulted solely to explain why nothing happened. The steps:

1. *Candidates* are the items of both containers named by the typed noun. A typed adjective
   narrows them to the exact-adjective ones whenever any exists in either container,
   otherwise it is ignored (the same leniency as `ItemIdentifier`).
2. If the honoured container holds candidates, the **suitable** ones decide — containable
   (AutoTake), unworn (AutoDrop), wearable and unworn (AutoWear), worn (AutoRemove). Items
   with the same adjective count as one (two identical coins are not a question). One distinct
   item → `FOUND`; several → `AMBIGUOUS` (`SM61`, "Which suit should I take?", built from the
   typed noun and the current verb); none suitable → `UNSUITABLE` (the refusal below).
3. Otherwise candidates in the other container → `ELSEWHERE`; none at all → `NONE`
   (`isKnownObject()` then asks the adventure-wide `allItems` registry whether the noun names an
   object at all).

Messages name the item by its description when one distinct item is meant, and by the typed
noun when several were possible. Ambiguity is reported *before* "pocket full" (`SM27`).
Example, the demo's "blue swim suit" and "neoprene suit":

| Command | Blue suit | Neoprene suit | Result |
|---------|-----------|---------------|--------|
| `take suit` | here | carried | takes the blue suit (`SM36`) |
| `take suit` | here | here | `SM61` — the player must type an adjective |
| `take suit` | carried | carried | `SM25` ("I already have the suit.") |
| `drop suit` | carried | here | drops the blue suit (`SM39`) |
| `drop suit` | carried | carried | `SM61`; with one of them worn, the unworn one is dropped |
| `remove suit` | worn | carried | removes the blue suit — only worn items count |
| `take neoprene suit` | carried | here | takes the neoprene suit — the adjective beats the container |

Failures return `FAILURE`, so a `GenericCommand` stops its chain, and `GameLoop` prints the
message. `ExamineAction` shares the base class but still uses the simple `findIn`
(pocket, then location, first match wins); it does not ask which.

| Situation | AutoTake | AutoDrop | AutoWear | AutoRemove |
|-----------|-------|-------|-------|-------|
| success | `SM36` (moved to pocket via `MoveItemAction`) | `SM39` (moved to location) | `SM37` | `SM38` (stays in pocket) |
| several distinct, suitable items in the honoured container | `SM61` | `SM61` | `SM61` | `SM61` |
| already in the target state | only carried → `SM25` | — | worn → `SM29` | carried/here but not worn → `SM50` |
| item is in the other container only | (carried: `SM25`) | here → `SM49` | here → `SM49` | here → `SM50` |
| item exists in the game, but elsewhere | `SM26` | `SM28` | `SM28` | `SM23` |
| no noun (incl. an unknown word) | `SM26` | `SM28` | `SM28` | `SM23` |
| noun names no item (a plain vocabulary word) | `SM8` | `SM8` | `SM8` | `SM8` |
| other refusals | only non-containable items match → `SM8`; pocket full → `SM27` | only worn items carried → `SM24` (**refuses**; `DropAction` silently un-wears) | carried but not wearable → `SM40` | — |

Deliberate gaps and choices relative to PAW:

- **Carry limits.** Taking is refused with `SM27` (number of things) or `SM43` (weight), see `CarryLimits`. An item
  inside something the actor carries, at any depth, is not weighed, because its weight counts already.
- **AutoRemove has no `SM41`/`SM42` case.** Only wearable items can be worn, and
  worn items stay in the pocket and already count toward its limit, so
  removing never needs extra room.
- **`SM8` for a non-item word in AutoRemove** is an extension by analogy; PAW's
  AUTOR text specifies only the `SM23` case.
- **Precedence.** Responses are consulted only after local (location/item)
  dispatch fails with the `SM8` sentinel, so an item that still carries its
  own `take`/`drop` commands answers first. `ItemEditorView` no longer
  generates those commands; adventures rely on the AUTO* Responses (or
  hand-built commands) instead.

### AutoTake2

`AutoTake2Action` (PAW's `AUTOT`) extends `AbstractNounItemAction`, too, but has a parameter: the place. It honours the
**place**, then looks in the actor's container, then where the actor is; the last two only explain why nothing is taken.
A typed adjective narrows all three. The item goes to the actor.

| Situation | Answer |
|-----------|--------|
| in the place | `SM36`, or a refusal of `CarryLimits` (`SM27`, `SM43`) |
| several distinct ones in the place | `SM61` |
| in the place, but not containable, or worn by the player | `SM8` |
| only carried, or the place is the actor's own container | `SM25` |
| only where the actor is | `SM45` |
| elsewhere, or no noun | `SM52` |
| the noun names no item; the actor holds nothing or is nowhere | `SM8` |

- The texts name a location by its own description, not by that of its item container ("Items of …"), and the player's
  pocket as `pocket`. `ItemActionMappings` passes the name in.
- The action does not check that the place is within reach (nor does PAW).
- A refusal ends the command before a `BreakAction` in it. An entry for the normal `take ~` in the same Response must
  therefore be kept off by a negated `Preposition` condition, not by Break.

### Do All

`DoAllAction` answers `take all` and the like. It runs the typed command once more for each item that fits, each
time through `CommandDispatcher`, so an item's own commands, the location's and the Responses (for a character: its
Orders) apply as if the player had typed `take lamp`.

| `DoAllScope` | Items |
|---|---|
| `HERE` | in the actor's place, `isContainable` |
| `DROPPABLE` | carried by the actor, not worn |
| `WEARABLE` | carried by the actor, wearable and not worn |
| `WORN` | worn by the actor |
| `INSIDE` | in the given place, `isContainable` |

- **The list** is made once, in the order the items lie there. Items that do not fit are passed over without a word.
  Left out are also the acting character, items without a noun, and the items the second noun names
  (`take all except lamp`, `put all in bag`); with a second adjective only those that have it, or else those
  without an adjective (`take all except red coin` takes a blue coin).
- **Each turn** replaces noun and adjective only; verb, preposition, adverb and the second words stay. The player did
  not type that adjective, so a Response, order or sub-workflow entry without one answers as well: after the exact
  entry, before those with `~` (`CommandLookup.findForItemInTurn`, `matchesItemInTurn`). An item that an
  earlier turn moved or changed, so that it no longer fits, is passed over.
- **The item in turn** (`GameContext.getItemInTurn()`) is what the typed words mean: `NamedItems` finds only that one,
  and `CommandExecutor` leaves out the commands of other items. Two equal coins are both taken, without `SM61`.
  `SpeakAction` clears it while orders are carried out.
- **Texts** are joined line by line. A refusal with a text already told is not told again: a `FAILURE`, or an action
  that failed in a called sub-workflow (`GameContext.isRefusedInSubWorkflow()`, as the call itself succeeds). The text of
  `SM27` ends the loop; no other refusal does. No item at all answers `SM84`.
- **Break** and **Exit** end only the command of the one item. **Quit** ends the game and keeps the texts so far.
- The result is always `SUCCESS`. It is one turn: `TURNS` rises by one, and Workflow II runs once, with the words the
  player typed. They are restored even when a command throws.
- Inside another Do All, or while Workflow I or II runs every entry (also through a sub-workflow), there is no command
  to repeat: it does nothing and logs a warning. The editor does not offer it in Workflow I and II.

An item inside a holder is not found by the automatic actions, so for `INSIDE` the author writes the Responses that take
each item out.

## PreCondition catalog

All conditions extend `AbstractCondition` (which extends `IdedAction` and
implements `PreCondition`). `getName()` returns the simple class name. Composite
conditions wrap others.

### Item / location predicates

| Condition | Returns SUCCESS when… |
|-----------|----------------------|
| `CarriedCondition(item, gc)` | `gc.pocket.contains(item)`. Failure message SM28 (default text `"I don't have one of those."`). |
| `WornCondition(wearable, gc)` | `wearable.isWorn() == true` and it is in the pocket or with the actor: an item that lies somewhere or is not placed is not worn. Failure message SM50 (default text `"I'm not wearing the %s."`), filled with `getStrippedBasicDescription()` (article-less). |
| `HereCondition(item, gc)` | `gc.currentLocation.contains(item)`. Failure message SM26 (default text `"There isn't one of those here."`). |
| `ItemAtCondition(item, location, gc)` | The item is at the named location. |
| `PlayerAtCondition(location, gc)` | `gc.currentLocation.equals(location)`. |
| `ClickedCondition(x0, y0, x1, y1, gc)` | `gc.isClickWithin(x0, y0, x1, y1)`: the click `GameLoop.processClick` is running is in that area of the picture grid, both corners included. Never true outside a click run; a missing coordinate or a last cell before the first never matches. No failure message. Its `commandApplied()` marks the click as handled (see [§ Clicks on the picture](#clicks-on-the-picture-gameloopprocessclick)). |
| `TimeoutCondition(gc)` | `gc.isTimeout()`: `GameLoop.processTimeout` is running Workflow II. Never true on a typed turn or a click. No failure message (see [§ Timeouts](#timeouts-gameloopprocesstimeout)). |
| `ChanceCondition(chance)` | A fresh random integer in `[1, 100]` (`new SecureRandom().nextInt(100) + 1`, injectable via a package-private constructor for testing) is `<= chance`. Re-rolled on every attempt — a 20% chance is "roughly one in five tries," not "one in five players." No failure message of its own. |

### Variable comparators

All extend `AbstractVariableCondition` which throws `ConfigurationException`
when the variable is not defined.

| Condition | Returns SUCCESS when… |
|-----------|----------------------|
| `EqualsCondition(name, value, vars)` | `vars.get(name).aValue() == value`. |
| `GreaterThanCondition(name, value, vars)` | `vars.get(name)` parsed as integer is > `value`. |
| `LessThanCondition(name, value, vars)` | `vars.get(name)` parsed as integer is < `value`. |
| `SameCondition(name1, name2, vars)` | The values of two variables are equal. |

### Composites

| Condition | Semantics |
|-----------|-----------|
| `NotCondition(inner)` | Inverts the inner result; clears the inner's message. It is the only composite — there is no `AndCondition` / `OrCondition`. In the authoring UI it is not a directly-selectable condition kind; every condition row carries a **Negate** checkbox, and `ConditionRow.toConditionData()` wraps the picked condition in a `NotConditionData` when checked, so authors never construct one explicitly. |

`Command.execute()` runs the condition list **in order** and stops at the first
failure, surfacing that condition's message. Authors can therefore order
conditions by message-quality, putting the most informative failure first.
All conditions in the list are combined with **AND**; "either of these"
logic is expressed as separate Command Chain variants (see
[§ CommandExecutor](#commandexecutor)) rather than an OR composite.

## GameContext and engine lifecycle

`GameContext` (`server/engine/GameContext.java`) is the runtime carrier:

- `currentLocation: Location`
- `pocket: Container`
- `workflow: Workflow`
- `workflowData: WorkflowData` — the author's Workflow entries, awaiting `WorkflowMapper.populate`.
- `tell(String)` / `show(Describable)` — output sinks.
- `setOutputSink(Consumer<String>)` — redirects `tell()`; default
  `java.lang.IO::println` (JDK 25's built-in `java.lang.IO`, implicitly
  imported). Passing `null` restores the default.
- `setUpWorkflows()` — instantiates a fresh `Workflow`.
- `runWorkflowTwo()` / `respondTo(cmd)` — delegate to the workflow.
- `callSubWorkflow(id)` / `whileMatchingWords(run)` — delegate to the workflow too, see [§ Sub-workflows](#sub-workflows).

- `beginClick(col, row)` / `endClick()` / `isClickWithin(firstCol, firstRow, lastCol, lastRow)` / `markClickHandled()` / `isClickHandled()` — the click being run by `GameLoop.processClick`; see [§ Clicks on the picture](#clicks-on-the-picture-gameloopprocessclick).
- `beginTimeout()` / `endTimeout()` / `isTimeout()` — the timeout being run by `GameLoop.processTimeout`; see [§ Timeouts](#timeouts-gameloopprocesstimeout).
- `currentNoun` / `currentAdjective` — the primary noun and adjective of the sub-command being dispatched (`setCurrentNoun` / `setCurrentAdjective`), set fresh by `GameLoop.processCommand` before each sub-command alongside preposition, adverb, `noun2` and `adjective2`. Actions receive no arguments, so the AUTO* actions read the typed noun from here.

`Workflow.runWorkflowTwo()` walks all `workflowTwo` entries **in alphabetical (verb,
adjective, noun) order** and tells each result; `GameLoop.processCommand`
invokes it once per parsed sub-command. `Workflow.runWorkflowOne()` walks
`workflowOne` the same way but returns the joined message instead of
telling it (see [§ Workflow](#workflow-i-workflow-ii-and-responses)). `Workflow.respondTo(cmd)` looks up an
exact `CommandDescription` match in `responses` and returns its `execute()`
result, or a default `FAILURE` `CommandExecutionResult` when nothing matches —
`GameLoop` calls this only after `CommandExecutor` has failed with the `SM8`
sentinel.

There is **no CLI runner** anymore — `MiniAdventure` and `AdventureClient`
were deleted, and there is no custom `IO` class (`Adventure.run()` survives
as a vestigial stub with its old `GameLoop` wiring commented out). The only
adventure boot today is `AdventureRunSessionFactory.start(AdventureData, RunOwner)` —
see the next section.

## Saving and loading games

The author binds a Response for the verb `save` (noun `~`) to **SaveGame** and one for `load` (noun `~`)
to **LoadGame**; the wildcard noun also matches "no noun".

- `save` takes the lowest free slot of the player's 10 for this adventure (refused when all are taken),
  `save N` overwrites slot N silently, `load` lists the saves as `N. <title> - yyyy-MM-dd HH:mm:ss`, and
  `load N` restores slot N in place and describes the location. After the list, and after a number
  without a saved game, the next line may be just the number: **LoadGame** calls `GameContext.expectSlotNumber()`, and
  `GameLoop.processCommand` takes the remembered verb (`takeSlotVerb()`) for that one line. After `save` a number alone
  is not understood, so it cannot overwrite a slot.
- A `GameStateSnapshotter` captures a `GameSnapshotData` (current location and picture id; every known item id;
  the ordered contents of each registered container; worn flags; lumen; per-location visit counts; variables).
  Placement is read from the containers, not from `getParentContainer()`, because `DestroyAction` leaves that
  pointer stale. `restore` is best-effort: it checks the saved location first (and changes nothing if it is gone),
  takes every known item out of its container, sets each saved container's contents in order, reapplies the item
  state, visits and variables, and moves the player. Ids that no longer exist are skipped; what the save does
  not mention is left alone.
- `SavedGameData` (Mongo collection `savedgames`) has the deterministic id `<userId>:<adventureId>:<slot>`, so
  saving into a slot is an upsert. `SavedGameService` implements the slot rules; the player comes from the
  `GameContext.RunIdentity` the factory sets. A save records the adventure's `builderVersion`; `load` appends a
  warning when both versions are known and differ.
- All texts are `SystemMessageKey`s, `SM68`–`SM77` (saved, no free slot, invalid slot,
  unavailable outside a play session, list header, no saved games, restored, empty slot,
  cannot load, version note). They were descriptive ids (`SAVE_DONE`, `LOAD_LIST_HEADER`, ...)
  before the Sonar clean-up renumbered them into the `SMnn` scheme; stored per-adventure
  overrides are keyed by `SystemMessageKey.id()`.

## AdventureRunSession: the in-browser play surface

`server/engine/AdventureRunSession.java`, `AdventureRunSessionFactory.java` and `RunLoader.java`
give `AdventureRunView` (the Vaadin play screen — see
[`07-ui-and-navigation.md`](07-ui-and-navigation.md)) a turn-based API over the
engine, without touching `GameLoop`/`GameContext` directly:

1. `AdventureRunSessionFactory.start(String adventureId, RunOwner)`:
   - Refuses with `RunAlreadyActiveException`, before reading anything, when
     this browser session already has an active run (`ActiveRun`).
     `startReplacingActive` is the explicit takeover and `release(RunOwner)`
     ends a run (owner-checked; it only releases — the run's state goes with
     its session).
   - Reads the latest saved version of the adventure once
     (`AdventureService.findAdventureById`); an unknown id, like an adventure
     without locations, throws `AdventureNotRunnableException` ("Adventure
     '<id>' could not be loaded to run — check it has at least one
     location."), which the view shows as an error notice.
   - Has `RunLoader.load(adventureData, runIdentity, overrides)` build a fresh
     `RunContext` — its own `World`, `GameContext`, `Vocabulary`,
     `VariableProvider` and `MessagesHolder` — with the adventure's
     system-message overrides bound throughout. In this order: messages
     filled (text and font); the adventure mapped into the run's world; start
     location = `currentLocationId`, else (logged) the first location;
     current location and pocket set, every location's carried items = the
     pocket; workflow data; `TURNS`, `PROMPT`, `TIMEOUT_SECONDS` and
     `TIMEOUT_START_ONLY` set to 0; the `GameContext.RunIdentity` (player id,
     adventure id and title, builder version); base words; workflows set up
     and populated.
   - `registerBaseWords` adds only the slot numbers `1`–`10` as nouns directly
     on the `Vocabulary` (the parser drops unknown words, and SAVE/LOAD take
     their slot from the typed noun). Every other word — `describe` and its
     synonyms, `inventory`, `help`, `quit`, `and`/`then` (`CONJUNCTION`), `it`
     (`PRONOUN`) — comes from the author's own vocabulary; without them
     compound commands and pronoun back-references don't work. A run session is scoped to
     one adventure, so there is no adventure-switching / `load X` wiring.
   - `RunLoader` calls `workflowMapper.populate(game.getWorkflowData(), workflow, run)` —
     the author's own Workflow I, Workflow II, Responses and Sub-workflows
     (§ [Workflow](03-domain-model.md#workflow)); the engine plants none.
   - Returns an `AdventureRunSession` that owns the `RunContext` (`run()`)
     and wraps a fresh `GameLoop` over it. The caller must
     still render the opening room — the factory does not do this itself.
     `AdventureRunView` executes a `MovePlayerAction` through
     `session.runBound(...)` so the overrides apply.
2. `AdventureRunSession.submit(String input)`:
   - Installs a capturing `Consumer<String>` via `gameContext.setOutputSink(...)`,
     runs `gameLoop.processCommand(input)` (which now fires
     `gameContext.runWorkflowTwo()` itself, once per parsed
     sub-command — `submit` no longer calls it), collects the
     non-blank/non-prompt lines, and **always** clears the sink
     (`setOutputSink(null)`) in a `finally` block before returning.
   - Returns a `RunResult(List<String> lines, boolean gameOver, String prompt)`. `prompt` is the question that
     tells the player the game waits for input: one of system messages SM2 to SM5 ("What now?", "What next?", "What
     should I do now?", "What should I do next?"), picked at random with the session's overrides bound, via
     `AdventureRunSession.prompt()`; empty once the game is over. `AdventureRunView` shows it as the last line of the
     output, after the opening room and after every turn. The `PROMPT` variable steers the pick, see
     [§ The PROMPT variable](#the-prompt-variable).
   - Binds the session's system-message overrides
     (`SystemMessageKey.bindOverrides`) for the whole turn and unbinds in a
     `finally`.
3. `submitClick(column, row)` and `submitTimeout()` run a click or a timeout the same way, and
   `inputTimeout()` tells the view how long to wait for the player (see
   [§ Timeouts](#timeouts-gameloopprocesstimeout)).

Every run has its own `RunContext`, so runs never share engine state and
several players can play at once; Save and Load restore into the run that
mapped them. The only session-scoped (`@PerBrowserSession`,
`vaadin-session` scope) bean is `ActiveRun`, which enforces one game per
browser session. A closed tab normally
frees its run at once (Flow's unload beacon detaches the UI), but a browser
that doesn't deliver the beacon (Safari) or a crashed tab is only noticed
through missed heartbeats. `application.properties` sets
`vaadin.heartbeatInterval=15`, so such a UI is closed after about 45 seconds
(Vaadin's default of 5 minutes would take ~15), and until then
`AdventureRunView` offers 'End the other game and start here'. See
[Known gaps](#known-gaps).

## Exceptions used as control flow

| Exception | Where thrown | What it means |
|-----------|--------------|---------------|
| `QuitException` | `QuitAction` | The player has quit; `GameLoop.processCommand` tells the texts of the turn so far (`getTextSoFar()`), then the message (`SM14`), and returns `QUIT`. |
| `AdventureNotRunnableException` | `AdventureRunSessionFactory`, `RunLoader` | The adventure is unknown or has no location; the view shows the message. |
| `RunAlreadyActiveException` | `AdventureRunSessionFactory.start` | This browser session already has an active run; thrown before any state is touched. `AdventureRunView` answers with the takeover dialog (`view/adventure/RunTakeover`; opened once the view is attached). |
| `UnresolvedReferenceException` | `Parser.populate` | The pronoun `it` was used with no antecedent noun this session. Caught by `GameLoop.processCommand`, which tells the message and continues. |
| `AmbiguousCommandException` | (declared, used in domain helpers) | Multiple matches reduce to ambiguity; today the dispatcher emits a clarification message (SM60 / SM61) rather than throwing. |
| `ConfigurationException` | `AbstractVariableCondition.getVariable` and other setup paths | The adventure's data is internally inconsistent (missing variable, missing reference). |
| `ContainerFullException` / `NotContainableException` | (declared, never thrown) | `GenericContainer` answers with a failure result instead (`SM54`, `SM65`). |
| `ItemNotFoundException` | container ops | Self-descriptive. |

`QuitException` and `UnresolvedReferenceException` are intentionally used as control flow. There is no global `@ControllerAdvice`,
and apart from `RunAlreadyActiveException` none of the others is caught by name:
one thrown during a turn is handled like any other `RuntimeException` (see the
[turn pipeline](#top-level-turn-pipeline)).

## Source pointers

- `src/main/java/com/pdg/adventure/api/{Action,PreCondition,Command,CommandDescription,CommandChain,Container,Containable,Wearable,Visitable,Actionable,HasCommands,ExecutionResult}.java`
- `src/main/java/com/pdg/adventure/server/parser/{Parser,CommandSequence,CommandHandler,CommandExecutor,CommandMatcher,GenericCommand,GenericCommandDescription,GenericCommandProvider,GenericCommandChain,CommandExecutionResult}.java`
- `src/main/java/com/pdg/adventure/server/engine/{GameLoop,GameContext,Workflow,ContainerSupplier,AdventureRunSession,AdventureRunSessionFactory}.java` — note there is no `IO` class (JDK 25's `java.lang.IO` is the default sink).
- `src/main/java/com/pdg/adventure/server/action/*.java`
- `src/main/java/com/pdg/adventure/server/condition/*.java`
- `src/main/java/com/pdg/adventure/server/exception/*.java` — incl. `UnresolvedReferenceException`.
- `src/main/java/com/pdg/adventure/server/storage/message/SystemMessageKey.java` — engine-text catalog.
- `src/main/java/com/pdg/adventure/view/adventure/AdventureRunView.java` —
  the Vaadin consumer of `AdventureRunSession` (see
  [`07-ui-and-navigation.md`](07-ui-and-navigation.md)).

## Known gaps

- **Spring AI / Ollama enhancement.** `DescribeAction.fillThroughAI` is wired
  but never called (`DescribeAction.java:32`, the call is commented). The
  base URL is hardcoded (`http://www.pdg-software.com:11434`). A rebuild MUST
  inject the base URL via configuration, and SHOULD make the AI augmentation
  pluggable / opt-in per Adventure or per Location.
- **NLP parser.** The parser now splits a line into a `CommandSequence` on
  `and` / `then` / `.`, infers a missing verb from the previous sub-command of the line,
  and resolves `it` to the last-mentioned noun. It is still a token-bag with
  verb/adjective/noun slots: multi-noun objects, prepositions ("put X in Y"),
  and articles are unsupported. A pluggable interface should be defined so a
  future implementation can replace `Parser.handle` without ripple changes.
- **Saved games** are restored in place (see [Saving and loading games](#saving-and-loading-games)):
  an item the author added after a save keeps its current position on `load`,
  `save 11` behaves like a bare `save` (the parser drops unknown words), saves
  cannot be deleted by the player and are not removed when their adventure or user is
  deleted, an author vocabulary that already uses `1`–`10` as a verb or synonym keeps
  that meaning (the slot numbers are only registered when the word is free), the
  `savedgames` collection has no index on `(userId, adventureId)` so every save and
  load scans it, and the `VocabularyData.saveWord` / `loadWord` slots are still
  unused by the engine.
- **`AmbiguousCommandException`** is declared but not used by `CommandExecutor`,
  which emits a literal clarification string instead. Either retire the
  exception or route the message through it.
- **Engine state is per Vaadin session, not per tab.** Several concurrent
  games in one browser session are not supported (a second start is refused
  or must take over). Scoped beans can only be used on a thread with a bound
  Vaadin session, and session persistence/clustering (which would require
  the scoped beans to be serializable) is not supported.

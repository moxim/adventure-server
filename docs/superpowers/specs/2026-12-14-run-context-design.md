# An explicit run context for the play engine

## Intent

A running game's state is reached through Spring scoped proxies instead of being passed around. It works (see
`2026-10-07-session-isolation-design.md`), but nothing in the code shows what a run consists of, any class can inject
and change run state, the engine only works on a thread bound to a Vaadin session, and starting / ending a run is a
hand-maintained sequence of resets. The goal is clean code and clean architecture: a run is **one object** that is
created, used and dropped, and every piece of the engine gets the parts of it that it needs explicitly.

### Revisiting the October decision

The session-isolation design chose session-scoped proxies on purpose, with the goal "no change to the roughly 50
classes that reference `GameContext` / `AdventureConfig`, nor to the mappers". That was the right trade-off for
isolation alone. It is revisited now because:

- the cost has shrunk: actions and conditions already receive `GameContext` and the registries **through their
  constructors** — only the mappers inject them, and the action-condition-registries spec replaces the ~64 action /
  condition mapper classes with catalogue lambdas anyway;
- the costs of the proxies have become visible (below) and grow with every engine feature;
- the planned `player` / `backend` module split (AGENTS-overview) needs an engine that does not depend on Vaadin's
  session scope.

The isolation **behaviour** decided in October is kept unchanged: one game per browser session, `ActiveRun` with
`RunOwner`, the takeover dialog, owner-checked release, per-run system-message overrides.

## What exists today (2026-12-14)

- `GameContext` (467 lines, ~60 public methods) and six registries in `AdventureConfig` (`allLocations`, `allItems`,
  `allContainers`, `allWords`, `allMessages`, `allVariables`) are `@PerBrowserSession` scoped proxies.
  `GameContext` is used by 74 classes, `MapperSupporter` (which holds the registry proxies) by 78, `AdventureConfig` by
  24 (mostly action mappers). 14 test classes need `FakeSessionScopeConfig`.
- `GameContext` mixes five kinds of state: **world position** (current location, pocket, actor, actor container /
  place, workflow and workflow data), **turn words** (verb, noun, adjective, noun2, adjective2, preposition, adverb,
  quoted sentences), **input event** (click column/row/handled, timeout), **presentation** (output sink, picture id,
  picture mode, overlays, pending sound instructions) and **run identity**; plus workflow running
  (`runWorkflowOne/Two`, `respondTo`, `callSubWorkflow`).
- Starting a run (`AdventureRunSessionFactory.startRun`): `LoadAdventureAction.loadAdventure(id)` **reloads the
  adventure from the database** although the caller passed it in; it clears the registries by hand, maps, and signals
  **success by throwing `ReloadAdventureException`** (failure returns normally). `startRun` then resets four variables
  by hand. Ending a run: `clearRegistries` resets a hand-written list of registries and `GameContext` fields that has to
  stay in step with them.
- Singleton engine services reach run state through the proxies: `GameStateSnapshotter` (save/load), mappers,
  `VariableProvider`.
- `AdventureRunView` builds a `MovePlayerAction` itself to show the opening room.

## Goals

- A plain **`RunContext`** per run, created by the factory, owning everything a run has: the registries, vocabulary,
  variables, messages, and the parts of today's `GameContext`.
- Loading = a function from `AdventureData` to a ready `RunContext`: no exception for success, no clearing (each run
  starts from a fresh object). The factory reads the adventure once, so a run still starts from the latest saved
  version.
- Mappers and engine services stateless: run state is a parameter.
- `GameContext` split into its parts; each action / condition depends only on the parts it uses.
- Session scope only where it belongs: `ActiveRun` (which holds the current `AdventureRunSession` and thereby its
  context).

## Non-goals

- Changing game behaviour, the turn sequence or any action's semantics.
- A multithreaded engine: a run is still driven on the UI thread under the Vaadin session lock (input, clicks, the
  input timer via `UI.access`), as today.
- Replacing the system-message thread-local (`SystemMessageKey.bindOverrides`); the overrides move into the
  `RunContext` and the run keeps binding them around each step (`AdventureRunSession.runBound`).
- Immutable, per-turn game state (approach C).
- Saved-game format changes: the snapshot keeps its shape; only how the snapshotter gets the run changes.

## Anti-goals

- A new god object: `RunContext` is a small holder of parts, not `GameContext` renamed.
- Passing the whole `RunContext` into every action "to be safe": constructors take the parts they use.
- Any loss of the October isolation guarantees (tests from that work stay and pass).

## Approaches considered

- **A. Keep session scope, only split `GameContext`** into several `@PerBrowserSession` beans. Least churn, keeps the
  October decision whole; but the engine stays bound to Vaadin threads, mappers still depend on run state, and runs
  are still reset by hand.
- **B. Explicit `RunContext` per run** — *chosen by the user*. Plain objects built by the factory; stateless mappers
  that take the context; session scope only for `ActiveRun`.
- **C. Immutable game state per turn.** Elegant, but a rewrite of the engine and every action; out of proportion.

## Design

### 1. `RunContext` and its parts

```text
RunContext
 ├─ RunIdentity            (player, adventure id/title, builder version)        — immutable
 ├─ World                  locations, items, containers registries; pocket       — built by loading
 ├─ Position               current location, actor, actor container/place
 ├─ Vocabulary             the run's words (+ base words registered at start)
 ├─ VariableProvider       the run's variables (TURNS, PROMPT, TIMEOUT_* start at 0)
 ├─ MessagesHolder         the adventure's messages
 ├─ Map systemMessageOverrides
 ├─ TurnWords              verb, noun, adjective, noun2, adjective2, preposition, adverb, quoted sentences
 ├─ InputEvent             click column/row/handled, timeout
 ├─ Presentation           output sink, picture id, picture mode, overlays, pending sounds
 └─ Workflows              workflow data, workflow, runWorkflowOne/Two, respondTo, callSubWorkflow
```

Part names and exact boundaries are the builder's call; the five kinds of state listed above are the cut. Parts that
need each other get each other at construction (e.g. `Workflows` needs `TurnWords` for `whileMatchingWords`).
`GameContext` is removed at the end; during migration it can remain as a thin facade delegating to the parts, so
actions can move one at a time.

### 2. Loading

`RunLoader.load(AdventureData, RunIdentity) -> RunContext` (name the builder's call) replaces
`LoadAdventureAction.loadAdventure` plus the set-up in `AdventureRunSessionFactory.startRun`. Every behaviour of today
is kept, step by step:

| Today | After |
|---|---|
| Factory: `start(adventureData, owner)`; `LoadAdventureAction` then re-reads the adventure by id (`findAdventureById`) | The factory reads the adventure by id once (`start(adventureId, owner)`) and passes it to the loader. The run therefore still uses the **latest saved version** at start time, also for a takeover started minutes after the view loaded its copy. The view keeps its own read for access check, title and font. |
| Blank or unknown id → log "Available adventure …" list, return → factory throws `IllegalStateException("… could not be loaded — check it has at least one location.")` | Unknown id → `AdventureNotRunnableException` with the same message; the view's existing `catch (RuntimeException)` shows it as today. The log-only listing of all adventures is dropped. |
| No locations → log error, return → same `IllegalStateException` | `AdventureNotRunnableException`, same message. |
| `allMessages` cleared and filled from `adventureData.getMessages()` (text and font) | The fresh `MessagesHolder` of the new context is filled the same way. |
| Location / item / container registries cleared, then `adventureMapper.mapToBO` fills them as it maps | The mapper fills the fresh `World` of the new context; nothing to clear. |
| Start location = `currentLocationId`; if missing: error logs + fall back to the first location | Same, same logs. |
| `setCurrentLocation(start)`, `setPocket(pocket)`, every location `setCarriedItems(pocket)` (one shared pocket, so a carried light counts everywhere) | Same, on the context's `Position` / `World`. |
| `setWorkflowData(adventureData.getWorkflowData())` | Same, on the context's `Workflows`. |
| Success signalled by throwing `ReloadAdventureException` | The loader returns the context. |
| `startRun`: overrides bound while loading; TURNS, PROMPT, TIMEOUT_SECONDS, TIMEOUT_START_ONLY set to 0; run identity set; base words registered; workflows set up and populated | Same steps, same order, inside the loader. |
| `clearRegistries` on release | Removed: releasing drops the session and its context. |

- `ReloadAdventureException` and the success-by-exception path are removed.
- `LoadAdventureAction` is removed. *Checked 2026-12-14:* it is not an author-visible action (there is no
  `LoadAdventureActionData`, editor or mapper); its only user is `AdventureRunSessionFactory`.
- `clearRegistries` is removed: releasing a run drops its `AdventureRunSession`, and with it the context.

### 3. Stateless mappers

- Mapping takes the context: `mapToBO(data, RunContext)` for the adventure / location / item / command mappers, and
  `toAction(data, RunContext)` / `toCondition(data, RunContext)` in the action-condition-registries engine registry.
  Each mapping hands the parts the runtime object needs to its constructor (e.g. `new LookAction(ctx.position(),
  ctx.presentation())`).
- `MapperSupporter` loses its registry fields; what remains (mapper lookup, `requireMappedItem` / `Location` /
  `Container`) reads the context's `World`. If nothing remains, it is removed.
- `AdventureConfig`'s six registry beans are removed.

### 4. Engine services

- `GameStateSnapshotter` takes the `RunContext` as a parameter (`snapshot(ctx)`, `restore(ctx, snapshot)`); it stays a
  singleton.
- `Save` / `Load` game actions get the snapshotter and their context parts from their mapping.
- `VariableProvider`'s dependency on `AdventureConfig` is removed.

### 5. Session and view

- `@PerBrowserSession` remains only on `ActiveRun` (and anything else that is genuinely per browser session, not per
  run — the builder lists them).
- `AdventureRunSession` owns its `RunContext`; the view reads presentation state through the session
  (`session.presentation()`), not through `GameContext`.
- The opening-room rendering moves out of the view into the session (`session.openingLines()` or similar), so the view
  no longer constructs a `MovePlayerAction`.
- `FakeSessionScopeConfig` stays only for the `ActiveRun` / takeover tests; the other 13 test classes build a
  `RunContext` directly.

### 6. Order relative to the other specs

This spec changes the signature of the engine-side mapping. Therefore:

- **action-condition-registries, step 4** (engine registry) is done **with** step 2 below: its `ActionMapping` /
  `ConditionMapping` take the `RunContext` from the start, so the mappings are written once.
- adventure-persistence-simplification is independent (it changes storage, not the runtime).

## Delivery order

1. Introduce `RunContext` holding today's `GameContext` and registries as plain objects; the factory builds one per
   run; `ActiveRun` holds the session. Scoped proxies for `GameContext` and the registries removed; `GameContext`
   stays as one part for now. Loading rewritten (§2).
2. Mappers take the context (together with action-condition-registries step 4); `MapperSupporter` / `AdventureConfig`
   registries removed; snapshotter takes the context.
3. Split `GameContext` into its parts; migrate actions and conditions to the parts they use; remove `GameContext`.
4. View: presentation through the session; opening room moved into the session.

Each step keeps all tests green, including the October isolation tests (two sessions, takeover, owner-checked
release, per-run system-message overrides).

## Constraints

- JDK 25 for Maven. Behaviour must be identical in play; check a real run in Safari (AGENTS-verification): start,
  move, take/drop, picture clicks, timeout, save/load, takeover from a second tab.
- Watch the location-staleness trap in `GameLoop`: re-read the current location from `Position` per sub-command, never
  hoist it (AGENTS-engine).
- Docs in step: `docs/specs/04-runtime-engine.md` (run lifecycle, context), `05-persistence-and-mappers.md` (mapping
  takes the context), `AGENTS-engine.md` (run lifecycle), `AGENTS-architecture.md`; add a note to the session-isolation
  design that the mechanism (not the behaviour) is superseded; CHANGELOG.

## Left to the builder

- Part names and boundaries; whether `GameContext` survives as a temporary facade during step 3.
- The loader's name and where it lives.
- Which, if any, other beans stay per browser session.

# Run Context and Mapping Registry Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every run gets its own plain `RunContext` instead of session-scoped proxies, and actions and conditions are mapped by a registry of catalogue lambdas that take that context, replacing the 63 per-type mapper classes.

**Architecture:** `RunContext` holds the run's `World` (location / item / container registries), today's `GameContext` (unchanged, still one part), vocabulary, variables, messages and system-message overrides. A `RunLoader` builds it from `AdventureData`; mappers are stateless and take it as a parameter; `ActionMappingRegistry` / `ConditionMappingRegistry` collect catalogue beans. Only `ActiveRun` stays session-scoped. The spec orders the steps "per-run context, then mappers take it"; this plan does the mappers first (Task 3, with a transitional context built from today's scoped beans), because the singleton mappers hold the scoped `GameContext` proxy and the proxies cannot go before the mappers take the run as a parameter. Every checkpoint stays green, as the spec requires.

**Tech Stack:** Java 25, Spring Boot 4.1, Vaadin 25, MongoDB, JUnit 5 + AssertJ, Maven.

**Spec:** `server/docs/superpowers/specs/2026-12-14-run-context-design.md` (delivery steps 1 and 2) together with `server/docs/superpowers/specs/2026-12-13-action-condition-registries-design.md` §4 (engine registry). Splitting `GameContext` (run-context step 3) and the view changes (step 4) are **not** in this plan.

## Global Constraints

- Branch `refactor/run-context` from the head of `refactor/action-condition-registries` (after the commit of the two review minors). The user commits; tasks end at **checkpoints**: stop, report the pass count, propose the commit message.
- Maven: `cd server && JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn test`; wait for the editor's `mvn compile` hook first.
- IntelliJ MCP (project path `/Users/mafw/workroom/projects/adventurebuilder/server`): usages with `search_symbol` / `analyze_calls`, renames with `rename_refactoring`; `build_project` + `get_file_problems` after each task.
- "Behaviour must be identical in play" (spec). No change to game behaviour, the turn sequence, any action's semantics, or the saved-game format.
- The October isolation behaviour is kept: one game per browser session, `ActiveRun` with `RunOwner`, the takeover dialog, owner-checked release, per-run system-message overrides. `SessionIsolationTest` and the takeover tests stay and pass.
- `GameContext` is **not** split here; it becomes a plain object created per run (one part of `RunContext`).
- Watch the location-staleness trap in `GameLoop`: re-read the current location per sub-command, never hoist it (AGENTS-engine).
- Mapping bodies are transcribed, not redesigned. Rule for every lambda: `gameContext` → `run.game()`; `adventureConfig.allItems()` / `allLocations()` / `allContainers()` → `run.world().items()` / `locations()` / `containers()`; `getMapperSupporter().requireMappedItem(id, data)` → `run.world().requireItem(id, data)` (same for Location / Container); `getMapperSupporter().getMappedItem(id)` → `run.world().item(id)`; `getVariableProvider()` → `run.variables()`; `allMessages()` → `run.messages()`; `allWords()` → `run.vocabulary()`.
- The dev database is already migrated to aliases; this plan has no stored-form change and needs no migration. Verifying in the app may use the dev database. Never kill the owner's processes; stop only your own.
- Add `// TODO: Review needed — [reason]` where ambiguity is met.

## Review Focus

1. **Two browser sessions, two adventures at once** keep fully separate state (locations, items, variables, pictures) → Task 4 keeps `SessionIsolationTest` and adds `twoRunsHaveSeparateWorlds` to `AdventureRunSessionFactoryTest`.
2. **A late release by a superseded view** must not disturb the new run → Task 4 test `aLateReleaseAfterATakeoverLeavesTheNewRunIntact`.
3. **An adventure saved again after the view loaded it** (e.g. a takeover minutes later) must start from the latest saved version → Task 4 test `startUsesTheLatestSavedVersion`.
4. **An adventure that cannot run** (unknown id, no locations) must still be refused with today's message, shown by the view as "Could not start the adventure: …" → Task 4 tests `unknownAdventureIsNotRunnable`, `adventureWithoutLocationsIsNotRunnable`.
5. **Load after a takeover** restores the saved state into the **current** run, not the old one → Task 4 test `loadRestoresIntoTheCurrentRun` in `SaveLoadRealDispatchTest`.

---

### Task 1: `RunContext` and `World`

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/engine/RunContext.java`, `.../engine/World.java`
- Create (test support): `server/src/test/java/com/pdg/adventure/support/TestRuns.java`
- Test: `server/src/test/java/com/pdg/adventure/server/engine/WorldTest.java`

**Interfaces:**
- Produces: `public final class World` — `World()` (fresh maps) and `World(Map<String, Location>, Map<String, Item>, Map<String, Container>)` (wraps given maps, used in Task 3 only); `Map<String, Location> locations()`, `Map<String, Item> items()`, `Map<String, Container> containers()`; `void add(Location)`, `void add(Item)`, `void add(Container)`; `Location location(String)`, `Item item(String)`, `Container container(String)` (null if unknown); `Item requireItem(String anId, BasicData aReferrer)`, `Location requireLocation(...)`, `Container requireContainer(...)` — messages copied verbatim from `MapperSupporter.requireMapped*` ("Unknown item id '%s' referenced by %s '%s'. Known item ids: %s").
- Produces: `public final class RunContext` — constructor `RunContext(World, GameContext, Vocabulary, VariableProvider, MessagesHolder, Map<String, String> aSystemMessageOverrides)`; accessors `world()`, `game()`, `vocabulary()`, `variables()`, `messages()`, `systemMessageOverrides()` (unmodifiable copy). No other methods (anti-goal: no god object). The run identity stays on `GameContext` until the split (step 3).
- Produces (test): `TestRuns.empty()` → a `RunContext` with fresh parts and no overrides; `TestRuns.with(World)`.

- [ ] **Step 1: Write the failing tests** — `WorldTest`: `requireItemNamesTheBrokenReference` (unknown id → `IllegalStateException` whose message equals today's format with the referrer's simple class name and id), the same for location and container; `addRegistersById`; `lookupOfAnUnknownIdIsNull`.
- [ ] **Step 2: Run** `mvn -q test -Dtest=WorldTest` → compile failure.
- [ ] **Step 3: Implement** `World`, `RunContext`, `TestRuns`.
- [ ] **Step 4: Run** → PASS; `build_project` clean. No checkpoint: Task 1 shares its checkpoint with Task 2.

### Task 2: Engine mapping registries and catalogues

**Files:**
- Create in `server/src/main/java/com/pdg/adventure/server/mapping/`: `ActionMapping.java`, `ConditionMapping.java`, `ActionMappingCatalogue.java`, `ConditionMappingCatalogue.java`, `ActionMappingRegistry.java`, `ConditionMappingRegistry.java`, `ItemActionMappings.java`, `VariableActionMappings.java`, `MediaActionMappings.java`, `FlowActionMappings.java`, `ConditionMappings.java`
- Test: `server/src/test/java/com/pdg/adventure/server/mapping/ActionMappingRegistryTest.java`, `ConditionMappingRegistryTest.java`; one `<Name>MappingTest` per existing `mapper/action/*MapperTest` and `mapper/condition/*MapperTest` (same assertions, see Step 1)

**Interfaces:**
- Consumes: `RunContext`, `World` (Task 1); `TypeAliasTest.concreteSubclassesOf`.
- Produces: `interface ActionMapping<D extends ActionData> { Class<D> dataType(); Action toAction(D data, RunContext run); static <D extends ActionData> ActionMapping<D> map(Class<D>, BiFunction<D, RunContext, ? extends Action>) }`; `ConditionMapping` likewise with `PreConditionData` / `PreCondition` / `toCondition`.
- Produces: `interface ActionMappingCatalogue { List<ActionMapping<?>> mappings(); }`, `ConditionMappingCatalogue` likewise. Catalogues are `@Component`s; singleton services are constructor-injected (`FlowActionMappings(GameStateSnapshotter, SavedGameService)`).
- Produces: `@Component ActionMappingRegistry(List<ActionMappingCatalogue>)` with `Action toAction(ActionData, RunContext)` and `Optional<ActionMapping<?>> forType(Class<? extends ActionData>)`; `@Component ConditionMappingRegistry(List<ConditionMappingCatalogue>)` with `PreCondition toCondition(PreConditionData, RunContext)` and `forType`. Both: duplicate data type → `IllegalStateException` in the constructor; unknown type → `IllegalStateException("No mapping for action type: X")` / `"... condition type: X"`; **the registry sets the runtime object's id from the data id** (a grep on 2026-12-15 found no caller that relies on the id being unset; confirm first with IntelliJ usages of `getId()` on `Action` / `PreCondition` — if one does, stop and ask).
- `NotConditionData` has no catalogue entry: `ConditionMappingRegistry.toCondition` maps it as `new NotCondition(toCondition(inner, run))`, as `NotConditionMapper` does today.
- Catalogue split (as the editor catalogues): Items — Take, Drop, Wear, Remove, Destroy, Create, MoveItem, Light, ListAt, Inventory, Ability, AutoTake, AutoDrop, AutoWear, AutoRemove, Examine, Describe. Variables — SetVariable, IncrementVariable, DecrementVariable, AddVariable, SubtractVariable, Random, Print, DiagnoseVariable, DiagnoseVariables, Turns. Media — Message, Mes, SysMes, NewLine, Picture, PictureMode, Overlay, Play. Flow — MovePlayer, Look, Quit, Break, Exit, Call, SaveGame, LoadGame, Speak, Time. Conditions — all 16 but Not.

- [ ] **Step 1: Write the failing tests**
  - `ActionMappingRegistryTest`: `everyActionTypeHasAMapping` (every concrete `ActionData` subclass → `forType` present); `setsTheIdFromTheData` (a `QuitActionData` with id `q1` → action id `q1`); `anUnknownTypeIsRefused` (anonymous `ActionData` → `IllegalStateException` naming it); `aDuplicateTypeIsRefused` (two catalogues both mapping `QuitActionData` → constructor throws).
  - `ConditionMappingRegistryTest`: the same four, plus `notWrapsTheMappedInnerCondition` (Not(Carried(lamp)) in a run whose world holds `lamp` → `NotCondition` around a `CarriedCondition`).
  - Per existing mapper test `XActionMapperTest` / `XConditionMapperTest`: a `XMappingTest` in `server/mapping/` with the **same test methods and assertions**; only the subject changes: `mapper.mapToBO(data)` becomes `registry.toAction(data, run)` (registry built from the one catalogue under test, `run` from `TestRuns`, world filled where the old test filled the `MapperSupporter` mock). The old tests stay until Task 3.
- [ ] **Step 2: Run** `mvn -q test -Dtest='*MappingRegistryTest,*MappingTest'` → compile failure.
- [ ] **Step 3: Implement** the interfaces, the two registries and the five catalogues. Each lambda is the body of today's `XMapper.mapToBO` under the transcription rule (Global Constraints), without its `setId` line. A mapping too large for a lambda stays a class implementing `ActionMapping` (spec §4), listed by its catalogue.
- [ ] **Step 4: Run** → PASS; `build_project` clean.
- [ ] **Step 5: Checkpoint (Tasks 1–2)** — proposed commit: `feat: run context, world and engine mapping registries (not yet wired)`.

### Task 3: Stateless mappers: mapping takes the run

**Files:**
- Modify: `server/src/main/java/com/pdg/adventure/api/Mapper.java` → `BO mapToBO(DO from, RunContext aRun)`, `mapToBOs(List<DO>, RunContext)`
- Modify: every structural mapper in `server/mapper/` (Adventure, CommandChain, CommandDescription, Command, CommandProvider, Description, Direction, ItemContainer, Item, Location, Thing, Variable, Vocabulary, Workflow): run state from the parameter, no `MapperSupporter` / `AdventureConfig` / `GameContext` injection. `CommandMapper` uses `ActionMappingRegistry` / `ConditionMappingRegistry`. `WorkflowMapper.populate(WorkflowData, Workflow, RunContext)`.
- Modify: `AdventureRunSessionFactory`, `LoadAdventureAction` — build `new RunContext(new World(adventureConfig.allLocations(), allItems(), allContainers()), gameContext, allWords(), allVariables(), allMessages(), overrides)` from today's scoped beans and pass it to the mappers (transitional; Task 4 replaces it).
- Delete: `server/mapper/action/*` (46 files), `server/mapper/condition/*` (18 files), `server/support/MapperSupporter.java`, `server/annotation/AutoRegisterMapper.java`, `AutoMapperRegistrationProcessor.java`, `annotation/README.md`; their tests (`server/mapper/action/*Test`, `server/mapper/condition/*Test`, `AutoMapperRegistrationTest`, `AutoMapperRegistrationProcessorTest`).
- Modify tests: structural mapper tests (`CommandMapperTest`, `ItemMapperTest`, `LocationMapperTest`, `VariableMapperTest`, `VocabularyMapperTest`, `WorkflowMapperTest`, `CommandProviderMapperTest`, `AdventureMapperReferenceResolutionTest`, `HoldingMappingTest`, `SetVariableActionMapperTest`) pass a `RunContext` from `TestRuns`; the `*RealDispatchTest`s register the catalogues and registries instead of the old mapper classes and keep their assertions.

**Interfaces:**
- Consumes: Tasks 1–2.
- Produces: `Mapper<DO, BO>.mapToBO(DO, RunContext)`; `AdventureMapper.mapToBO(AdventureData, RunContext)` fills `run.world()`.

- [ ] **Step 1: Write the failing test** — `CommandMapperTest.mapsActionsAndConditionsThroughTheRegistries`: a `CommandData` with a Take(lamp) action and a Carried(lamp) condition, mapped with a run whose world holds `lamp` → a `TakeAction` and a `CarriedCondition` with the data ids.
- [ ] **Step 2: Run** → compile failure (`mapToBO(data, run)` does not exist).
- [ ] **Step 3: Change** `Mapper`, the structural mappers and `CommandMapper`; switch the factory and `LoadAdventureAction` to the transitional `RunContext`; delete the old classes and tests listed above; adapt the listed tests.
- [ ] **Step 4: Run** `mvn test` → BUILD SUCCESS; `build_project` clean; `search_text` for `MapperSupporter`, `AutoRegisterMapper` in `src` and `docs/specs` → only history docs.
- [ ] **Step 5: Checkpoint** — proposed commit: `refactor: map actions and conditions through the registries; mappers take the run`.

### Task 4: A fresh `RunContext` per run

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/engine/RunLoader.java`, `.../engine/AdventureNotRunnableException.java`
- Modify: `AdventureRunSessionFactory` (`start(String anAdventureId, RunOwner)`, `startReplacingActive(String, RunOwner)`; reads the adventure once with `AdventureService.findAdventureById`; `release` only releases), `AdventureRunSession` (owns its `RunContext`; `run()` accessor; `getGameContext()` delegates to `run().game()`), `GameContext` (no `@Component` / `@PerBrowserSession`), `GameStateSnapshotter` (`capture(RunContext)`, `restore(RunContext, GameSnapshotData)`), `SaveGameAction` / `LoadGameAction` (take the `RunContext` from their mapping; the snapshot needs the whole run), `FlowActionMappings`, `VariableProvider` (Javadoc: no longer a bean), `NamedItems` (gets `GameContext` from its caller), `view/adventure/AdventureRunView` (`sessionFactory.start(adventureData.getId(), runOwner)`; `VariableProvider` from `session.run().variables()`, not injected)
- Delete: `server/AdventureConfig.java`, `server/action/LoadAdventureAction.java`, `ReloadAdventureException` (and its test if any), `clearRegistries`
- Test: `server/src/test/java/com/pdg/adventure/server/engine/RunLoaderTest.java` (create), `AdventureRunSessionFactoryTest`, `SessionIsolationTest`, `SaveLoadRealDispatchTest`, `GameStateSnapshotterTest`; `FakeSessionScopeConfig` stays only where `ActiveRun` is under test

**Interfaces:**
- Consumes: Tasks 1–3.
- Produces: `@Component RunLoader(AdventureMapper, WorkflowMapper)` with `RunContext load(AdventureData, GameContext.RunIdentity, Map<String, String> anOverrides)`: the steps of the spec's §2 table, in today's order — messages filled; adventure mapped into a fresh `World`; start location = `currentLocationId`, else the same error logs and the first location; current location, pocket, every location's `setCarriedItems(pocket)`; workflow data; TURNS, PROMPT, TIMEOUT_SECONDS, TIMEOUT_START_ONLY set to 0; run identity; base words; workflows set up and populated — all with the overrides bound (`SystemMessageKey.bindOverrides`). No locations → `AdventureNotRunnableException`.
- Produces: `AdventureNotRunnableException extends RuntimeException` with message `"Adventure '%s' could not be loaded to run — check it has at least one location."` (today's text); also thrown by the factory for an unknown id. The "Available adventure …" log listing is dropped.

- [ ] **Step 1: Write the failing tests**
  - `RunLoaderTest`: `startsAtTheStoredLocation`; `fallsBackToTheFirstLocation` (unknown `currentLocationId`); `everyLocationSharesThePocket`; `countersStartAtZero` (an authored TURNS of 7 → 0, as today); `messagesKeepTheirFont`; `adventureWithoutLocationsIsNotRunnable` (exact message); `overridesApplyWhileLoading` (a mapping that reads a system message during load sees the override).
  - `AdventureRunSessionFactoryTest`: `unknownAdventureIsNotRunnable` (exact message); `startUsesTheLatestSavedVersion` (save, change the title and start location in the DB, `start(id, owner)` → the run starts in the new location); `twoRunsHaveSeparateWorlds` (two factories with two `ActiveRun`s, two adventures → each session's `run().world()` holds only its own items; taking an item in one leaves the other unchanged); `aLateReleaseAfterATakeoverLeavesTheNewRunIntact` (start A, takeover B, `release(ownerA)` → B's current location, pocket and variables unchanged).
  - `SaveLoadRealDispatchTest.loadRestoresIntoTheCurrentRun`: save in run A, take over with run B of the same adventure, load the slot in B → B's world and variables hold the saved state; A's are untouched.
- [ ] **Step 2: Run** → failures (compile: `RunLoader`, `start(String, …)`; behavioural: `startUsesTheLatestSavedVersion` passes today only through `LoadAdventureAction`'s re-read — keep it).
- [ ] **Step 3: Implement** `RunLoader`, the factory, session, snapshotter, Save/Load mappings and the view change; remove `AdventureConfig`, `LoadAdventureAction`, `ReloadAdventureException`, `clearRegistries`, and the scoped proxies on `GameContext`. Tests that wired `FakeSessionScopeConfig` only to get a `GameContext` or registries build a `RunContext` with `TestRuns` instead.
- [ ] **Step 4: Run** `mvn test` → BUILD SUCCESS, including `SessionIsolationTest` and the takeover tests unchanged in their assertions; `build_project` clean; `search_text` for `@PerBrowserSession` → only `ActiveRun` (and the annotation itself).
- [ ] **Step 5: Checkpoint** — proposed commit: `refactor: one RunContext per run, built by RunLoader; session scope only for ActiveRun`.

### Task 5: Docs and the check in the app

**Files:**
- Modify: `server/docs/specs/04-runtime-engine.md` (run lifecycle, `RunContext`, `RunLoader`, `AdventureNotRunnableException`), `05-persistence-and-mappers.md` (mapping takes the run; registries and catalogues replace the per-type mappers and `@AutoRegisterMapper`), `server/docs/superpowers/specs/2026-10-07-session-isolation-design.md` (a note at the top: the mechanism is superseded by the run context, the behaviour is kept), `server/CHANGELOG.md` (Changed: a run reads its adventure once and is dropped as a whole when it ends; no visible change in play), and outside git `AGENTS-engine.md`, `AGENTS-architecture.md`, `AGENTS-workflows.md` ("adding an action": one mapping line in a catalogue instead of a mapper class), `AGENTS-testing.md` (`<Name>MappingTest` instead of `<Name>ActionMapperTest`; `TestRuns`).

- [ ] **Step 1: Update the docs** listed above; `search_text` for `MapperSupporter`, `AdventureConfig`, `LoadAdventureAction`, `AutoRegisterMapper`, `@PerBrowserSession` in `docs/specs` and the AGENTS files → none left outside history notes.
- [ ] **Step 2: Check in the app (Safari)**, the spec's list, on the user's normal setup: start a demo, move, take / drop, a picture click, a timeout (Time action), save and load, a second tab → takeover dialog → take over; the first tab reports the run ended. Start your own instance only if the user asks; stop only your own process.
- [ ] **Step 3: Run** `mvn test` → BUILD SUCCESS; report the count.
- [ ] **Step 4: Checkpoint** — proposed commit: `docs: run context and mapping registry`.

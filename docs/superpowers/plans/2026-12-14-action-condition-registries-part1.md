# Action and Condition Registries (Part 1: persistence, references, view registries) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give every action and condition type a stable stored name and consistent field names (with a database migration and an export-format upgrade), let data classes declare what they reference, and replace the view-side type switches and hand-written lists by registries keyed by data class.

**Architecture:** `@TypeAlias` on every concrete `ActionData` / `PreConditionData`, made resolvable on cold reads through a `MongoManagedTypes` bean. One pure function rewrites old raw documents (class name → alias, old key → new key); the startup migration and the importer's v1 → v2 upgrade step both use it. `references()` on the data classes feeds one generic usage scan. On the view side, `ActionEditorEntry` / `ConditionEditorEntry` records in a few static catalogues replace the classpath-scanning editor registries, the picker lists and the formatter switches.

**Tech Stack:** Java 25, Spring Boot 4.1.1, Spring Data MongoDB, embedded MongoDB (flapdoodle) for `@DataMongoTest`, Vaadin 25 Browserless tests, IntelliJ MCP (`idea`).

**Spec:** `server/docs/superpowers/specs/2026-12-13-action-condition-registries-design.md` — delivery steps 1–3. (Step 4, the engine registry, ships with the run-context plan.)

## Global Constraints

- Branch from `sub-processes`, after the one-way-mappers plan: `git checkout -b refactor/action-condition-registries refactor/one-way-mappers` (or from `sub-processes` if that one is merged there).
- Maven: `cd server && JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn test`; wait for the editor's `mvn compile` hook first. Browserless tests need `vaadin.copilot.enable=false` (already in surefire config).
- The user commits. Tasks end at **checkpoints** (some tasks share one, as stated): stop, report the pass count, propose the commit message.
- IntelliJ MCP, project path `/Users/mafw/workroom/projects/adventurebuilder/server`: field renames **only** with `rename_refactoring` (preview first); usages with `search_symbol` / `analyze_calls`; `build_project` + `get_file_problems` after each step that edits code.
- Aliases: `action.<SimpleName without "ActionData">`, `condition.<SimpleName without "ConditionData">` (e.g. `action.MovePlayer`, `condition.Not`). Never change an alias once released.
- Field renames, stored keys renamed too (decided): Carried `itemId`→`thingId`; IncrementVariable, DecrementVariable, DiagnoseVariable, Print, Random `name`→`variableName`; AddVariable, SubtractVariable `firstName`→`firstVariableName`, `secondName`→`secondVariableName`; Same `variableNameOne`→`firstVariableName`, `variableNameTwo`→`secondVariableName`; SetVariable `variableValue`→`value`; Create `containerProviderId`→`containerId`. Nothing else.
- Collections that hold actions/conditions: `adventures`, `locations`, `items`, `containers` (as `OverlayActionSizeMigration.COLLECTIONS`).
- Behaviour unchanged except: messages used by a **Msg** (`MesActionData`) action now count as used.
- **Deviations from the spec, by design of this plan** (update the spec in Task 6): the view registries are static catalogues, not Spring beans, because `ActionEditorFactory.createEditor` is static and views and `PreconditionActionFormatter` are created with `new` (also in Browserless tests); and the trackers (spec step 2) are migrated after the view registries (spec step 3), because their usage labels come from the editor entries.

## Review Focus

1. **Fresh JVM reads before any write** — an aliased action stored by a previous run must load → Task 1's cold-read test inserts raw documents and reads them in a context that has written nothing.
2. **A renamed key on an unaffected type** (`name` on `SubWorkflowData`, `PrintActionData`'s neighbours) must survive the migration → Task 3 test `renamesKeysOnlyOnTheAffectedType`.
3. **Overlay actions migrated to the alias** must still get their width/height from `OverlayActionSizeMigration` → Task 3 test `overlayMigrationRecognisesTheAlias`.
4. **An old (v1) export** with a `Not` wrapping a `Carried` with `itemId` must import and load → Task 4 test `importsAVersionOneFile`.
5. **A condition inside a Not** must be counted once in "used where?" panels, not twice → Task 8 test `countsANegatedConditionOnce`.

---

### Task 1: Type aliases, readable on a cold start

**Files:**
- Modify: every concrete class in `server/src/main/java/com/pdg/adventure/model/action/` (45) and `.../model/condition/` (17) — add `@TypeAlias("…")`
- Modify: `server/src/main/java/com/pdg/adventure/model/condition/PreConditionData.java` — make `abstract` (only a test subclasses it anonymously; checked 2026-12-14)
- Create: `server/src/main/java/com/pdg/adventure/server/storage/mongo/MongoTypeAliasConfig.java` (own class, so tests importing it do not also switch on `@EnableMongoAuditing` from `MongoDbConfig`)
- Modify: every `@DataMongoTest` class that stores or reads actions/conditions — add `MongoTypeAliasConfig.class` to its `@Import` (find them with `search_text` q=`@DataMongoTest`)
- Create: `server/src/test/java/com/pdg/adventure/model/TypeAliasTest.java`
- Create: `server/src/test/java/com/pdg/adventure/server/storage/mongo/TypeAliasColdReadTest.java`

**Interfaces:**
- Produces: `MongoTypeAliasConfig#mongoManagedTypes(ApplicationContext) : MongoManagedTypes` (a `@Bean`, `static`), containing every `@Document` class plus every `@TypeAlias` class under `com.pdg.adventure.model`. Test helper `TypeAliasTest.concreteSubclassesOf(Class<?> base, String basePackage) : List<Class<?>>` (Spring `ClassPathScanningCandidateComponentProvider` with an `AssignableTypeFilter`, abstract classes excluded) — reused in Tasks 6, 7.

- [ ] **Step 1: Write the failing alias test**

`TypeAliasTest`:
- `everyActionHasItsAlias`: for each class from `concreteSubclassesOf(ActionData.class, "com.pdg.adventure.model.action")`, `@TypeAlias` is present and equals `"action." + simpleName.replace("ActionData", "")`; the list has 45 classes.
- `everyConditionHasItsAlias`: same for `PreConditionData` / `"condition."` / `"ConditionData"`; 17 classes.
- `aliasesAreUnique`.

- [ ] **Step 2: Write the failing cold-read test**

`TypeAliasColdReadTest` (`@DataMongoTest`, `@Import({MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class, EmbeddedMongoAutoConfiguration.class})`, `@DirtiesContext(classMode = BEFORE_CLASS)` so the context is fresh and has written nothing — a cached context in which another test already wrote these types would hide the bug): insert through `mongoTemplate.getCollection("adventures").insertOne(...)` a raw adventure document whose `workflowData.commands[0]` has `actions: [{_id, _class:"action.Drop", thingId:"i1"}]` and `preConditions: [{_id, _class:"condition.Not", preCondition:{_id, _class:"condition.Carried", itemId:"i1"}}]` (key `itemId` at this point — Task 2 renames it), then `mongoTemplate.findById(id, AdventureData.class)`:
- `readsAnAliasedAction`: the action is a `DropActionData` with `thingId` `"i1"`.
- `readsAnAliasedNegatedCondition`: the condition is a `NotConditionData` wrapping a `CarriedConditionData`.

- [ ] **Step 3: Run both, verify they fail**

Run: `mvn -q test -Dtest='TypeAliasTest,TypeAliasColdReadTest'`
Expected: `TypeAliasTest` fails (no annotations); the cold-read test fails with a mapping/instantiation error for `ActionData`.

- [ ] **Step 4: Add the aliases, make `PreConditionData` abstract, add the managed-types bean**

`mongoManagedTypes`: the `@Document` scan Spring Boot does by default plus a `ClassPathScanningCandidateComponentProvider` with `AnnotationTypeFilter(TypeAlias.class)` over `com.pdg.adventure.model`. Look up Boot 4.1's own `MongoManagedTypes` bean and `EntityScanner` package via the Context7 MCP before writing it; the bean must replace Boot's (`@ConditionalOnMissingBean`). If Boot 4.1 builds the mapping context differently, use the documented hook that sets the initial entity set — the cold-read test is the judge.

- [ ] **Step 5: Add `MongoTypeAliasConfig.class` to the `@Import` of the `@DataMongoTest` classes found above**

- [ ] **Step 6: Run the two tests, then the storage and mapper tests**

Run: `mvn -q test -Dtest='TypeAliasTest,TypeAliasColdReadTest,*Persistence*Test,Adventure*Test,*Migration*Test,*Mapper*Test'`
Expected: PASS.

- [ ] **Step 7: Checkpoint**

Old documents (full class names) still load, new writes use aliases. Proposed commit: `feat: store action and condition types under stable aliases`.

---

### Task 2: Consistent reference field names (Java side)

No checkpoint — commit together with Tasks 3–4 (old stored keys are unreadable until the migration exists).

**Files:**
- Modify (via `rename_refactoring` only): the 13 fields in Global Constraints and all their accessors' usages (e.g. `CarriedConditionData.itemId` → 44 usages in 21 files, previewed 2026-12-14).

**Interfaces:**
- Produces: accessors `getThingId()` on `CarriedConditionData`; `getVariableName()` on Increment/Decrement/DiagnoseVariable/Print/Random; `getFirstVariableName()` / `getSecondVariableName()` on AddVariable, SubtractVariable, Same; `getValue()` on SetVariable; `getContainerId()` on Create.

- [ ] **Step 1: Preview each rename**

`rename_refactoring` with `preview=true` per field. Expected: `ok=true`, no conflicts. A conflict (e.g. an existing `getValue`) stops the task — report it.

- [ ] **Step 2: Apply each rename**, check `applied=true`.

- [ ] **Step 3: Check string references the IDE cannot see**

`search_text` for each old name in quotes (`"itemId"`, `"name"`, `"firstName"`, `"secondName"`, `"variableNameOne"`, `"variableNameTwo"`, `"variableValue"`, `"containerProviderId"`) in `server/src/main/**` and `server/src/test/**`. Fix only hits that address one of the renamed fields (raw-document tests, Binder property names). Report the rest as unrelated.

- [ ] **Step 4: Build and run the view and mapper tests**

`build_project`; then `mvn -q test -Dtest='*Editor*Test,*Mapper*Test,PreconditionActionFormatter*Test,*UsageTracker*Test'`. Expected: PASS. Update Task 1's cold-read document to `thingId` and rerun it.

---

### Task 3: Document upgrade function and startup migration

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/storage/service/ActionConditionDocumentUpgrade.java`
- Create: `server/src/main/java/com/pdg/adventure/server/storage/service/ActionConditionAliasMigration.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/storage/service/OverlayActionSizeMigration.java:75`
- Test: `server/src/test/java/com/pdg/adventure/server/storage/service/ActionConditionDocumentUpgradeTest.java`, `.../ActionConditionAliasMigrationTest.java`, `.../OverlayActionSizeMigrationTest.java`

**Interfaces:**
- Produces: `final class ActionConditionDocumentUpgrade { static int upgrade(Object aNode) }` — rewrites in place, at any depth (Documents, Lists, map values; `DBRef` left alone), every node whose `_class` is a full `com.pdg.adventure.model.action.*` / `.condition.*` name: `_class` → alias, then the old keys of that type → new keys; returns the number of nodes changed. Derives the alias from the class name with the Task 1 rule; an unknown class name (no such class) is logged and left unchanged.
- Produces: `@Component class ActionConditionAliasMigration implements ApplicationRunner { int migrate() }` — same shape as `OverlayActionSizeMigration`, over its four collections, `replaceOne` only for changed documents, logs the count.

- [ ] **Step 1: Write the failing unit tests** (`ActionConditionDocumentUpgradeTest`, raw `Document`s only)

- `replacesTheClassNameByTheAlias`: `{_class:"com.pdg.adventure.model.action.DropActionData"}` → `_class` `"action.Drop"`, returns 1.
- `renamesTheKeysOfTheAffectedType`: Carried `itemId:"i"` → `thingId:"i"`, no `itemId`; Same `variableNameOne/Two` → `firstVariableName/secondVariableName`; SetVariable `variableValue:3` → `value:3`; Create `containerProviderId` → `containerId`.
- `renamesKeysOnlyOnTheAffectedType`: a sub-workflow document `{name:"x", commands:[…Print with name:"v"…]}` → sub-workflow keeps `name`, the Print action gets `variableName:"v"`.
- `rewritesNestedConditionsInsideNot`: Not → `condition.Not`, its `preCondition` Carried → alias + `thingId`.
- `isIdempotent`: second call returns 0.
- `leavesAnUnknownClassAlone`: `com.pdg.adventure.model.action.GoneActionData` unchanged, returns 0.
- `leavesDbRefsAlone`.

- [ ] **Step 2: Run, verify they fail** (`mvn -q test -Dtest=ActionConditionDocumentUpgradeTest` → compile failure / FAIL)

- [ ] **Step 3: Implement `ActionConditionDocumentUpgrade.upgrade`**; run the tests → PASS.

- [ ] **Step 4: Write the failing migration tests** (`ActionConditionAliasMigrationTest`, `@DataMongoTest`, same imports as Task 1, `mongoTemplate.getDb().drop()` in `@BeforeEach`)

- `migratesEveryCollectionThatHoldsCommands`: one old-style action in each of the four collections → `migrate()` returns 4; stored `_class` values are aliases.
- `loadsWithTheRenamedFieldsSet`: an adventure with an old-style IncrementVariable `name:"score"` → after `migrate()`, `findById(…, AdventureData.class)` gives `getVariableName()` `"score"`.
- `secondRunChangesNothing`: returns 0.

And in `OverlayActionSizeMigrationTest`: `overlayMigrationRecognisesTheAlias` — an overlay stored with `_class:"action.Overlay"` and no width/height gets 1 and 1.

- [ ] **Step 5: Run, verify they fail**

- [ ] **Step 6: Implement `ActionConditionAliasMigration`; make the overlay check in `OverlayActionSizeMigration` (line 75, `OverlayActionData.class.getName().equals(...)`) accept both the alias `action.Overlay` and the old full class name**

- [ ] **Step 7: Run the storage tests** (`mvn -q test -Dtest='*Migration*Test,TypeAlias*Test'`) → PASS.

- [ ] **Step 8: Check the migration on a throwaway copy (AGENTS-verification.md, "Throwaway Database")**

Copy the dev database's documents into `adventures_e2e` (`mongodump` + `mongorestore --nsFrom/--nsTo`; credentials from `application.properties`, never written into a file), start your own instance with `--spring.mongodb.database=adventures_e2e` (note its process id), and let the migration run on startup. With mongosh on `adventures_e2e`, count `_class` values starting with `com.pdg.adventure.model.action` / `.condition`: expected 0. Run "The Demo" in Safari: start, a variable-changing command, an overlay, a Not condition. Stop your instance and drop `adventures_e2e`. **Do not run against the dev database:** migrating it is the user's decision at merge time (other branches cannot read aliased data).

---

### Task 4: Export format 2 and the import upgrade chain

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/storage/service/ExportFormatUpgrades.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/storage/service/AdventureExporter.java:30` (`FORMAT_VERSION = 2`)
- Modify: `server/src/main/java/com/pdg/adventure/server/storage/service/AdventureImporter.java` (`checkHeader` returns the version; `importAdventure` upgrades after `readDocuments`)
- Modify: `server/docs/specs/03-domain-model.md`, `server/docs/specs/05-persistence-and-mappers.md`
- Test: `server/src/test/java/com/pdg/adventure/server/storage/AdventureImporterTest.java`, `.../AdventureExporterTest.java`, `.../service/ExportFormatUpgradesTest.java`

**Interfaces:**
- Consumes: `ActionConditionDocumentUpgrade.upgrade(Object)`.
- Produces: `final class ExportFormatUpgrades { static void upgrade(int aFileVersion, Map<String, List<Document>> someDocuments) }` — applies, in order, one step per version from `aFileVersion` up to `AdventureExporter.FORMAT_VERSION`; step 1 → 2 runs `ActionConditionDocumentUpgrade.upgrade` on every document. Steps are held in a list indexed by source version, so the persistence-simplification plan appends step 2 → 3.

- [ ] **Step 1: Write the failing tests**

- `ExportFormatUpgradesTest.upgradesVersionOneToTwo`: documents with full class names → aliases and new keys; `leavesTheCurrentVersionAlone`.
- `AdventureImporterTest.importsAVersionOneFile`: an envelope with `formatVersion: 1` containing a Not wrapping a Carried with `itemId`, and a SetVariable with `variableValue` → import succeeds; loaded adventure has a `CarriedConditionData` with `getThingId()` set and a SetVariable with `getValue()` set.
- `AdventureExporterTest.writesFormatTwoWithAliases`: `formatVersion` is 2 and no `_class` starts with `com.pdg.adventure.model.action`.

- [ ] **Step 2: Run, verify they fail**

- [ ] **Step 3: Implement**; `checkHeader` keeps rejecting `< 1` and `> FORMAT_VERSION` as today.

- [ ] **Step 4: Run the storage tests** → PASS. Then the full suite: `mvn test` → BUILD SUCCESS.

- [ ] **Step 5: Update the docs**

`03-domain-model.md`: aliases as the stored type names, the renamed fields. `05-persistence-and-mappers.md`: aliases, cold-read managed types, the startup migration, export format 2 and the upgrade chain.

- [ ] **Step 6: Checkpoint (Tasks 2–4)**

Proposed commit: `feat: rename reference fields, migrate stored actions and conditions to aliases, export format 2`.

---

### Task 5: References declared by the data

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/model/reference/Reference.java`, `.../model/reference/DefinesVariable.java`
- Modify: `model/action/ActionData.java`, `model/condition/PreConditionData.java` and every type in the spec's references table (§2)
- Test: `server/src/test/java/com/pdg/adventure/model/reference/ReferencesTest.java`

**Interfaces:**
- Produces: `record Reference(Kind kind, String key)` with `enum Kind { ITEM, CONTAINER, LOCATION, VARIABLE, MESSAGE, PICTURE, SOUND, SUB_WORKFLOW, NOUN, ADJECTIVE, PREPOSITION, ADVERB }` and `static List<Reference> of(Reference... some)` that drops references whose key is null or blank.
- Produces: `public List<Reference> references()` on `ActionData` and `PreConditionData` (default `List.of()`), overridden per the spec table; `NotConditionData` returns its wrapped condition's references (empty if none).
- Produces: `interface DefinesVariable { String getVariableName(); int startValue(); }` on `SetVariableActionData` (value or 0) and `RandomActionData` (0).

- [ ] **Step 1: Write the failing parameterised test** — one row per line of the spec table (§2), each building the data object with sample ids and asserting `references()` `containsExactly(...)`; plus `blankKeysAreLeftOut`, `notReturnsItsWrappedConditionsReferences`, `setVariableDefinesItsValue` (null value → 0), `randomDefinesZero`.

- [ ] **Step 2: Run, verify it fails** (`mvn -q test -Dtest=ReferencesTest`).

- [ ] **Step 3: Implement** — overrides in the data classes; `Reference` and `DefinesVariable` in `model.reference`.

- [ ] **Step 4: Run** → PASS; `build_project` clean.

- [ ] **Step 5: Checkpoint** — proposed commit: `feat: let actions and conditions declare what they reference`.

---

### Task 6: Name resolver and action editor registry

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/view/command/NameResolver.java`
- Create: `server/src/main/java/com/pdg/adventure/view/command/action/ActionEditorEntry.java`, `ItemActionEditors.java`, `VariableActionEditors.java`, `MediaActionEditors.java`, `FlowActionEditors.java`
- Rewrite: `server/src/main/java/com/pdg/adventure/view/command/action/ActionEditorRegistry.java`
- Modify: `ActionEditorFactory.java`, `ActionSelector.java`, `view/command/PreconditionActionFormatter.java`
- Delete: `view/command/action/AutoRegisterActionEditor.java` and its usages on all editors
- Modify: `server/docs/superpowers/specs/2026-12-13-action-condition-registries-design.md` (record the two deviations from Global Constraints)
- Test: `server/src/test/java/com/pdg/adventure/view/command/action/ActionEditorRegistryTest.java`, existing `ActionSelectorTest`, `ActionEditorFactoryTest`, `PreconditionActionFormatterActionsTest`

**Interfaces:**
- Produces: `final class NameResolver` (`NameResolver(AdventureData)`; `String name(String id)`, `String itemName(boolean aTypedItem, String id)`, `String container(String id)`, `String message(String id)`, `String picture(String id)`, `String sound(String id)`, `String subWorkflow(String id)`, `static String txt(String)`, `static String num(Number)`) — the formatter's current `resolve*` / `itemName` / `txt` / `num` moved unchanged.
- Produces: `record ActionEditorEntry<D extends ActionData>(Class<D> dataType, int pickerOrder, String label, String description, String usageLabel, Supplier<D> newData, BiFunction<D, AdventureData, ? extends ActionEditorComponent<D>> editor, BiFunction<D, NameResolver, String> format)`.
- Produces: `ActionEditorRegistry`: `static Optional<ActionEditorEntry<?>> find(Class<? extends ActionData> aType)`, `static List<ActionEditorEntry<?>> all()` (sorted by `pickerOrder`), `static String format(ActionData, NameResolver)`, `static String usageLabel(ActionData)`. Built once from `ItemActionEditors.entries()`, `VariableActionEditors.entries()`, `MediaActionEditors.entries()`, `FlowActionEditors.entries()` (each `static List<ActionEditorEntry<?>> entries()`); a duplicate data type throws `IllegalStateException` on class initialisation.
- Catalogue split: Items — Take, Drop, Wear, Remove, Destroy, Create, MoveItem, Light, ListAt, Inventory, Ability, AutoTake, AutoDrop, AutoWear, AutoRemove, Examine, Describe. Variables — SetVariable, IncrementVariable, DecrementVariable, AddVariable, SubtractVariable, Random, Print, DiagnoseVariable, DiagnoseVariables, Turns. Media — Message, Mes, SysMes, NewLine, Picture, PictureMode, Overlay, Play. Flow — MovePlayer, Look, Quit, Break, Exit, Call, SaveGame, LoadGame, Speak, Time.

- [ ] **Step 1: Pin today's behaviour (green before the change)**

- `ActionSelectorTest.offersEveryActionInTodaysOrder`: the combo box's item labels equal today's 45 labels from `ActionSelector.getAvailableActionTypes()`, copied verbatim in order.
- `PreconditionActionFormatterActionsTest`: add `formatsTurnsByItsName` → `"TURNS"` if not present.
- Run: `mvn -q test -Dtest='ActionSelectorTest,PreconditionActionFormatterActionsTest,ActionEditorFactoryTest'` → PASS.

- [ ] **Step 2: Write the failing registry test** (`ActionEditorRegistryTest`)

- `everyActionTypeHasAnEntry`: every class from `TypeAliasTest.concreteSubclassesOf(ActionData.class, …)` has `find(...)` present.
- `entriesCreateAnEditorForTheirType`: for every entry, `editor().apply(newData().get(), TestSupporter adventure)` is non-null.
- `unknownTypeHasNoEntry`: `find` for an anonymous `ActionData` subclass is empty.

- [ ] **Step 3: Run, verify it fails** (compile failure).

- [ ] **Step 4: Implement `NameResolver`, the entry record, the catalogues and the registry**

Labels and descriptions: copied from `ActionSelector`; `pickerOrder`: today's list position; `usageLabel`: today's text from the trackers (`ItemUsageTracker`, `LocationUsageTracker`, `VariableUsageTracker`, `MessageUsageTracker`, `PictureUsageTracker`, `SoundUsageTracker`, `SubWorkflowUsageTracker`) — e.g. Take `"Take Action"`, MovePlayer `"Move Action"`; for a type no tracker labels, `label + " Action"`. Formats: copied from `PreconditionActionFormatter.formatAction`'s cases and its fallback (`"TURNS"`, `"LOOK"` …). Editors: `(d, adventure) -> new XActionEditor(d)` or `(d, adventure)` matching each editor's constructor.

- [ ] **Step 5: Switch the callers**

`ActionEditorFactory.createEditor`: entry's `editor`, then `initialize()`; unknown type keeps throwing `UnsupportedOperationException("No editor available for action type: …")`. `ActionSelector`: items from `ActionEditorRegistry.all()`. `PreconditionActionFormatter.formatAction`: `ActionEditorRegistry.format(a, names)`, with `names = new NameResolver(adventureData)` built in its constructor. Remove `@AutoRegisterActionEditor` (type and usages) and the scanning code.

- [ ] **Step 6: Run** `mvn -q test -Dtest='Action*Test,PreconditionActionFormatter*Test,*ActionEditor*Test'` → PASS; `build_project` clean.

- [ ] **Step 7: Update the spec** (the two deviations, under §3 and "Delivery order").

- [ ] **Step 8: Checkpoint** — proposed commit: `refactor: action editors, picker and formatter from one registry`.

---

### Task 7: Condition editor registry

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/view/command/condition/ConditionEditorEntry.java`, `ConditionEditors.java`
- Rewrite: `.../view/command/condition/ConditionEditorRegistry.java`
- Modify: `ConditionEditorFactory.java`, `ConditionSelector.java`, `view/command/PreconditionActionFormatter.java`
- Delete: `AutoRegisterConditionEditor.java` and its usages
- Test: `ConditionEditorRegistryTest.java` (create), existing `ConditionSelectorTest`, `ConditionEditorFactoryTest`, `PreconditionActionFormatterConditionsTest`

**Interfaces:**
- Consumes: `NameResolver` (Task 6), `TypeAliasTest.concreteSubclassesOf`.
- Produces: `record ConditionEditorEntry<D extends PreConditionData>(Class<D> dataType, int pickerOrder, String label, String usageLabel, boolean workflowTwoOnly, Supplier<D> newData, BiFunction<D, AdventureData, ? extends ConditionEditorComponent<D>> editor, BiFunction<D, NameResolver, String> format)`; `ConditionEditorRegistry` with `find`, `all()`, `available(boolean forWorkflowTwo)`, `format(PreConditionData, NameResolver)`, `usageLabel(PreConditionData)`. 16 entries (all conditions except Not); Clicked and Timeout have `workflowTwoOnly = true`.
- `format` of a `NotConditionData`: `"NOT_" + format(wrapped)`, `"?"` for null — handled in the registry, not an entry.

- [ ] **Step 1: Pin today's behaviour** — `ConditionSelectorTest`: `offersTodaysConditionsOutsideWorkflowTwo` (14 labels in order) and `addsClickedAndTimeoutInWorkflowTwo` (today's order, copied verbatim); `PreconditionActionFormatterConditionsTest.formatsTimeoutByItsName` → `"TIMEOUT"`. Run → PASS.

- [ ] **Step 2: Write the failing `ConditionEditorRegistryTest`** — every concrete condition type except `NotConditionData` has an entry; each entry creates an editor; Not formats as `NOT_` + inner.

- [ ] **Step 3: Run, verify it fails.**

- [ ] **Step 4: Implement and switch the callers** as in Task 6 (labels from `ConditionSelector`, formats from `formatCondition`, usage labels from the trackers; unknown type keeps `"No editor available for condition type"`).

- [ ] **Step 5: Run** `mvn -q test -Dtest='Condition*Test,PreconditionActionFormatter*Test'` → PASS; `build_project` clean.

- [ ] **Step 6: Checkpoint** — proposed commit: `refactor: condition editors, picker and formatter from one registry`.

---

### Task 8: Usage trackers from references

**Files:**
- Modify: `server/src/main/java/com/pdg/adventure/view/support/ActionScanner.java`
- Modify: `view/item/ItemUsageTracker.java`, `view/location/LocationUsageTracker.java`, `view/variable/VariableUsageTracker.java`, `view/vocabulary/WordUsageTracker.java`, `view/message/MessageUsageTracker.java`, `view/picture/PictureUsageTracker.java`, `view/sound/SoundUsageTracker.java`, `view/workflow/SubWorkflowUsageTracker.java`, `view/command/CommandVariables.java`
- Modify: `AGENTS-workflows.md`, `AGENTS-testing.md` (project root) — "adding an action" now means: data class with `@TypeAlias` and `references()`, runtime class, mapper, one catalogue entry; tests: `ReferencesTest` row, registry entry, formatter case
- Test: existing `*UsageTracker*Test`, new `MessageUsageTrackerTest.countsAMsgAction`, `ItemUsageTrackerTest.countsANegatedConditionOnce`, new `CommandVariablesTest`

**Interfaces:**
- Consumes: `Reference`, `DefinesVariable` (Task 5); `ActionEditorRegistry.usageLabel`, `ConditionEditorRegistry.usageLabel` (Tasks 6, 7).
- Produces: `ActionScanner.scanReferences(AdventureData) : List<ScannedReference>`, `record ScannedReference(Reference reference, String usageLabel, int number, String commandSpecification, Origin origin)` — one per reference of every scanned action and condition; `NotConditionData` elements are skipped because `scanConditions` already yields the wrapped condition.

- [ ] **Step 1: Write the failing tests**

- `MessageUsageTrackerTest.countsAMsgAction`: a command with a `MesActionData` pointing at message `m1` → `m1` is reported as used. (The bug fix.)
- `ItemUsageTrackerTest.countsANegatedConditionOnce`: one command with `Not(Carried(lamp))` → exactly one usage of `lamp`.
- `CommandVariablesTest.definesSetAndRandomVariables`: Set `score`=5, Random `dice`, Set `score`=7 → `{score=5, dice=0}` in that order; blank names ignored.

- [ ] **Step 2: Run, verify the first fails** (the other two may pass today — they pin behaviour).

- [ ] **Step 3: Implement `scanReferences`; rewrite each tracker's action/condition switch as a filter on `kind` and `key`** — keep every tracker's other logic (starting location, directions, synonyms, descriptions); `WordUsageTracker` keeps its word-text matching (`namesWord`) on NOUN/ADJECTIVE/PREPOSITION/ADVERB keys; the CONTAINER kind is matched by both the item and the location tracker; `CommandVariables.definedBy` loops over `DefinesVariable`.

- [ ] **Step 4: Run** `mvn -q test -Dtest='*UsageTracker*Test,CommandVariablesTest,*MenuView*Test'` → PASS. Then `mvn test` → BUILD SUCCESS; report the count.

- [ ] **Step 5: Check in the app (Safari), on a throwaway `adventures_e2e` copy as in Task 3 Step 8** — the "used where?" panel for a message used only by a Msg action now lists it; an item used in a Not condition is listed once.

- [ ] **Step 6: Update `AGENTS-workflows.md` and `AGENTS-testing.md`.**

- [ ] **Step 7: Checkpoint** — proposed commit: `fix: usage panels from declared references; messages used by Msg actions count as used`.

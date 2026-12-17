# Action and condition registries

## Intent

Every action and condition type is spread over many places that must be kept in step by hand. Adding or changing one
type today means touching:

| Place | Kind of coupling |
|---|---|
| `model/action/XActionData` | data class (stored in Mongo under its full class name) |
| `server/action/XAction` | runtime class |
| `server/mapper/action/XActionMapper` | `@AutoRegisterMapper` class, data → runtime |
| `view/command/action/XActionEditor` | `@AutoRegisterActionEditor` class, found by classpath scan and reflective constructor lookup |
| `ActionSelector` / `ConditionSelector` | hand-written list of label, description, factory |
| `PreconditionActionFormatter` | ~58-case type switch, `default` falls back to the class name |
| `ItemUsageTracker`, `LocationUsageTracker`, `VariableUsageTracker`, `WordUsageTracker`, `MessageUsageTracker`, `PictureUsageTracker`, `SoundUsageTracker`, `SubWorkflowUsageTracker`, `CommandVariables` | type switches / `instanceof` / hard-coded `scan(..., XActionData.class)`, most with `default -> null` |

Nothing tells you when a place is missed; the "where is this used?" panels then silently under-report. This is not
hypothetical: `MessageUsageTracker` scans only `MessageActionData`, so a message used by a **Msg** (`MesActionData`)
action is reported as unused, although `MesActionData`'s own Javadoc says it holds the same reference.

The goal is clean code: adding a feature should be cheap and should not add complexity elsewhere. Concretely, an
action or condition type should be **declared once per layer**, and the compiler or a test should refuse a type that
a layer forgot.

## Goals

- Replace every per-type switch and hand-written type list over action / condition data with a lookup in a **map keyed
  by data class**, one map per concern.
- Let the data classes themselves say what they reference (items, locations, variables, messages, ...), so the usage
  trackers become one generic loop.
- Give every action and condition type a **stable stored name** (`@TypeAlias`) instead of its Java class name, and
  give reference fields **consistent names**, migrating existing databases and export files.
- A failing test (not a silent `null`) when a type lacks an entry in a registry it needs.

## Non-goals

- Any change to what an action or condition *does* at runtime.
- Aliasing the top-level documents (`AdventureData`, `LocationData`, ...); they can follow later with the same
  migration mechanism.
- The session-scoped game state (`GameContext`, `MapperSupporter`) — that is the separate run-context spec.
- The non-action mappers (`AdventureMapper`, `LocationMapper`, ...) keep `@AutoRegisterMapper`.
- Merging data and runtime classes, or generating code.

## Anti-goals

- One object per type that bundles editor, mapper and engine code (approach A below). It would tie the author UI to
  the play engine and work against the planned `editor` / `player` / `backend` / `api` module split (AGENTS-overview).
- Untyped dispatch: a single `generate()` returning "an editor or a mapper or ..." as `Object`.
- Losing any existing adventure, saved game or export file.

## Approaches considered

- **A. One delegator per type bundling all concerns** (`DropActionKind` with editor factory, mapper, formatter,
  references). Most compact, but couples author UI and engine in one class; rejected for the module split.
- **B. One map per concern, keyed by data class, each in its own layer** — *chosen by the user*. The editor/selector/
  formatter registry lives with the views, the mapper registry with the engine; each is a
  `Map<Class<? extends XData>, Entry>`. A completeness test replaces the compiler's exhaustiveness check.
- **C. Behaviour on the data classes** (abstract `references()`, `describe()`): compiler-enforced, but puts display text
  into the shared model. Used **only for references** (see 2), which are facts about the data, not presentation.
  *(This split — B for mapper/editor/formatter, C for references — was my recommendation; correct me if you meant
  references to be a registry too.)*

The map key is the data **class**, not a name string: every caller already holds a data instance, and
`map.get(data.getClass())` cannot be misspelt. The type alias (see 1) is the stable string name of a type and is
available on every registry entry, so a lookup by name is possible where one is needed (e.g. import, selectors).

## Design

### 1. Stable stored names and consistent field names (persistence)

**Aliases.** Every concrete action and condition data class gets `@TypeAlias`. Format *(my call)*: `action.Drop`,
`action.MovePlayer`, `condition.Here`, `condition.Not` — the class's simple name without the `ActionData` /
`ConditionData` suffix, prefixed by its family. The alias is a persistence contract: it never changes, even if the
class is renamed or moved.

**Cold reads must resolve aliases.** Action and condition data are nested, never `@Document`, and `MongoDbConfig` is
empty. Spring Data can only map `_class: "action.Drop"` back to a class it already knows; a fresh JVM that *reads*
before it *writes* a type would otherwise fail on the abstract declared type. The builder must make every aliased class
known at startup — e.g. adding them to the mapping context's initial entity set (scan `model.action` /
`model.condition` for `@TypeAlias`) or a `ConfigurableTypeInformationMapper` fed from the same scan. Which mechanism is
the builder's call; a **required test** starts a fresh context, inserts a raw document carrying aliased actions and
conditions (including a `Not` wrapping another condition) through the driver, and reads it back as `AdventureData`.

**Field renames.** Reference fields get one name per kind of reference *(names are my call; the table is the
complete list)*:

| Class | Today | After |
|---|---|---|
| `CarriedConditionData` | `itemId` | `thingId` (as all other item references) |
| `IncrementVariableActionData`, `DecrementVariableActionData`, `DiagnoseVariableActionData`, `PrintActionData`, `RandomActionData` | `name` | `variableName` |
| `AddVariableActionData`, `SubtractVariableActionData` | `firstName`, `secondName` | `firstVariableName`, `secondVariableName` |
| `SameConditionData` | `variableNameOne`, `variableNameTwo` | `firstVariableName`, `secondVariableName` |
| `SetVariableActionData` | `variableValue` | `value` (as Increment, Decrement, Equals, ...) |
| `CreateActionData` | `containerProviderId` | `containerId` (as `ListAtActionData`) |

Left alone on purpose: `DescribeActionData.targetId` (may name an item or a location), `MoveItemActionData.destinationId`
(a role, not a kind), `InventoryActionData`'s two fields (not referenced anywhere outside the editor), the word-text
fields of the word conditions.

The stored keys are renamed as well (decided, see the end); no `@Field` annotations.

**Migration.** A new `ApplicationRunner`, following `OverlayActionSizeMigration`'s raw-document walk, rewrites in one
pass per document: `_class` from the full class name to the alias, and the old field keys to the new ones (only on
nodes whose `_class` is the affected type). It is idempotent (an aliased node is left alone) and logs counts.

Where actions and conditions live (checked against the local database on 2026-12-13): only `adventures` (workflow
lists, sub-workflows, Responses), `locations` (own commands and directions), `items` and `containers`. `savedgames`
(`GameSnapshotData`) holds ids, positions and variable values only — no actions. The migration walks exactly these four
collections, the same list as `OverlayActionSizeMigration`. All stored names currently use the `model.action` /
`model.condition` packages; no leftovers from older package moves were found. The migration still treats an unknown
`com.pdg...Data` class name as an error to log, not to guess.

**Export files.** Exports contain raw documents and therefore the old class names. `AdventureExporter.FORMAT_VERSION`
goes up by one. **Import upgrade chain (shared rule with the adventure-persistence-simplification spec):** the
importer holds one upgrade step per format version and applies them in order to an older file before its checks; this
spec adds the step "rewrite class names to aliases and old field keys to new ones" (the *same* function as the
migration). The two specs can therefore ship in either order. New exports contain aliases only.

**Registry of aliases.** The alias of each type is read from its `@TypeAlias` (single source). Registries (2–4) expose it
so a name lookup does not need a second list.

### 2. References declared by the data (approach C)

`ActionData` and `PreConditionData` get

```java
public List<Reference> references()   // default: empty
```

overridden by each type that points at something. A `Reference` is `(Kind kind, String key)`:

- `Kind`: `ITEM`, `CONTAINER` (an item or location in a holding role), `LOCATION`, `VARIABLE`, `MESSAGE`, `PICTURE`,
  `SOUND`, `SUB_WORKFLOW`, `NOUN`, `ADJECTIVE`, `PREPOSITION`, `ADVERB`.
- `key`: an id, a variable name, or a word's text (word conditions store text, not ids).

The usage type the "used where?" panels show (e.g. `Take Action`, `Move Item Action`) is display text and stays out of
the model: it comes from the view-side editor entry of the type (see 3), which gets a `usageLabel()` next to its
`label()`. The labels in the table are the ones shown today and must stay the same.

The table below is the **acceptance test**: every row is today's tracker behaviour, kept unless marked.

| Type | Kind → key (label) |
|---|---|
| Take, Drop, Wear, Remove, Destroy, Light | ITEM → `thingId` (`<Name> Action`) |
| MoveItem | ITEM → `thingId`; CONTAINER → `destinationId` (`Move Item Action`) |
| Create | ITEM → `thingId`; CONTAINER → `containerId` (`Create Action`) |
| ListAt | CONTAINER → `containerId` (`List At Action`) |
| Describe | ITEM → `targetId` (`Describe Action`) |
| MovePlayer | LOCATION → `locationId` (`Move Action`) |
| Here, Worn, Carried | ITEM → `thingId` (`<Name> Condition`) |
| ItemAt | ITEM → `thingId`; LOCATION → `locationId` (`Item At Condition`) |
| PlayerAt | LOCATION → `locationId` (`Player At Condition`) |
| SetVariable, Increment, Decrement, Random, Print, DiagnoseVariable | VARIABLE → `variableName` |
| AddVariable, SubtractVariable, Same | VARIABLE → first and second variable name |
| Equals, GreaterThan, LessThan | VARIABLE → `variableName` |
| Message | MESSAGE → `messageId` |
| **Mes (Msg)** | MESSAGE → `messageId` — **new: today missed (bug fix)** |
| Picture, Overlay | PICTURE → `pictureId` |
| Play | SOUND → `soundId` |
| Call | SUB_WORKFLOW → `subWorkflowId` |
| Noun2, Adjective2, Preposition, Adverb | NOUN / ADJECTIVE / PREPOSITION / ADVERB → text |
| Not | the references of the wrapped condition |

How the trackers use it: each tracker keeps its own non-action logic (starting location, directions, word synonyms,
location descriptions, ...) and replaces its action/condition switch by

```java
ActionScanner.scan(adventure).filter(r -> r.kind() == ITEM && r.key().equals(itemId))
```

The CONTAINER kind is matched by both the item tracker and the location tracker, as today (a container id can be an
item or a location). `typedItem` does not filter references today, and still does not.

**Variables a command defines.** `CommandVariables.definedBy` needs "defines, with a start value", not just "names". Set
Variable and Random implement a small second interface, `DefinesVariable { String variableName(); int startValue(); }`
(Set Variable: its value or 0, Random: 0). `CommandVariables` loops over that interface instead of two `instanceof`s.

The builder may read each tracker fully and adjust a label in the table where it differs from today; the rule is "same
output as today, except the Mes row".

### 3. View registries: editor, selector entry and formatter (approach B)

One registry per family in the view layer:

```java
interface ActionEditorEntry<D extends ActionData> {
    Class<D> dataType();
    String label();              // as in the action picker today
    String usageLabel();         // as in the "used where?" panels today, e.g. "Take Action"
    String description();        // as in the action picker today
    D newData();
    ActionEditorComponent<D> createEditor(D data, AdventureData adventure);
    String format(D data, NameResolver names);   // the "DROP brass key" text of PreconditionActionFormatter
}
```

and the same for conditions (`ConditionEditorEntry`). `NameResolver` wraps the lookups the formatter has today
(`resolveName`, `itemName(typed, id)`, `resolveMessage`, ...).

- Entries are **factories**, not Vaadin components; editors are still created per use with `(data, adventure)`.
- Entries are declared in a few **catalogue** classes grouped by area (*my call*; e.g. items, variables, media, flow),
  one line-ish per type, e.g.
  `entry(DropActionData.class, "Drop", "Player drops an item", DropActionData::new, DropActionEditor::new, (d, n) -> "DROP " + n.name(d.getThingId()))`.
  A catalogue is a Spring bean contributing its entries; the registry collects all of them into the map and fails at
  startup on a duplicate key.
  **As built (deviation, 2026-12-14):** the catalogues are static classes (`ItemActionEditors.entries()`, ...), not
  Spring beans, and `ActionEditorRegistry` collects them in a static initialiser (a duplicate data type throws
  `IllegalStateException` there). `ActionEditorFactory.createEditor` is static, and views and
  `PreconditionActionFormatter` are created with `new`, also in Browserless tests, so there is no bean to inject into.
  `ActionEditorEntry` is a record of functions (`newData`, `editor`, `format`) plus a `pickerOrder` sort key rather
  than an interface, and the class name `ActionEditorRegistry` was kept for the new static registry.
- This **removes** `ActionEditorRegistry` / `ConditionEditorRegistry` (classpath scan + reflective constructor lookup),
  `@AutoRegisterActionEditor` / `@AutoRegisterConditionEditor`, the descriptor lists in `ActionSelector` /
  `ConditionSelector` (the picker lists the registry's entries; order *(my call)*: the order of today's list, kept by
  an explicit sort key in each entry) and the two switches of `PreconditionActionFormatter`.
- The editor classes themselves stay; only how they are found changes. Editors that are identical apart from their
  texts (e.g. the field-less actions) may share one editor class — builder's call, not required.

### 4. Engine registry: mappers (approach B)

```java
interface ActionMapping<D extends ActionData> {
    Class<D> dataType();
    Action toAction(D data, RunContext run);
}
```

and `ConditionMapping` likewise. The `RunContext` parameter comes from the run-context spec
(`2026-12-14-run-context-design.md`); this step is delivered together with that spec's step 2, so mappings are written
once against the run's parts instead of the session-scoped `GameContext` / `AdventureConfig`. As in 3, mappings are
declared in a few catalogue beans by area; run state comes from the parameter, singleton services (`GameStateSnapshotter`,
`SavedGameService`, ...) are injected into the catalogue. For example
`map(LookActionData.class, (d, run) -> new LookAction(run.position(), run.presentation()))`. A mapping too large for a
lambda stays a class implementing `ActionMapping`.

- `CommandMapper` (and wherever actions and conditions are mapped today) looks up `registry.forType(data.getClass())`.
- Setting the runtime action's id from the data id is done once by the registry, not in each mapping (today some
  mappers do it and some do not — the builder checks whether any caller relies on the id being unset; if none, always
  set it).
- The ~64 `XActionMapper` / `XConditionMapper` classes are removed. `mapToDO` of actions and conditions is not carried
  over: the editor works on data directly and the export writes raw documents. Checked 2026-12-13: no production
  code outside `server/mapper` calls any `mapToDO`. Removing `mapToDO` from the remaining mappers and the `Mapper`
  interface is step 1 of the adventure-persistence-simplification spec; if that has not happened yet, this step only
  stops `CommandMapper` from calling the action/condition `mapToDO`.
- Field-less data classes are **not** a generic case: their mappers need `GameContext`, item maps or the save
  services, so each keeps its own one-line mapping.

### 5. Completeness

The source of "all types" is a **classpath scan** for concrete subclasses of `ActionData` / `PreConditionData` in
`model.action` / `model.condition` *(my call; sealing would add a 46-entry `permits` list, a central list again, and
`PreConditionData` is concrete today)*. Tests assert for every concrete type:

- it has a `@TypeAlias` and the alias is unique;
- it has an editor entry and a mapping;
- its `references()` result matches the table in 2 (one parameterised test per row; the Mes row fails before the fix).

`PreConditionData` itself is excluded if it is only a base class. The builder checks whether a bare `PreConditionData`
is ever stored or created (the local database holds none) and, if not, makes it abstract.

## Delivery order

Each step is behaviour-preserving (except the Mes fix) and can be committed and released on its own:

1. Persistence: aliases, cold-read support, field renames, migration, export format bump + importer upgrade.
2. `references()` / `DefinesVariable` on the data; trackers and `CommandVariables` rewritten; Mes fix.
3. View registries; selectors, formatter switches and editor scanning removed.
4. Engine mapping registry; per-type mapper classes removed — together with step 2 of the run-context spec.

Step 1 first because the field renames touch every later step; doing them before avoids renaming twice.

**As built (deviation, 2026-12-14):** steps 2 and 3 are interleaved. `references()` / `DefinesVariable` came first, then
the view registries (step 3), and only then the trackers and `CommandVariables` of step 2, because the trackers take
their usage labels from the editor entries' `usageLabel()`.

## Constraints

- JDK 25 for Maven; Spring Boot / Spring Data MongoDB as in the pom.
- No production environment, but local and demo databases must migrate without loss; export files of the current
  format must still import.
- Specs and docs in step: `docs/specs/03-domain-model.md` (aliases, field names), `05-persistence-and-mappers.md`
  (registries replace per-type mappers, migration, export format version), `07-ui-and-navigation.md` if it names the
  editor registry; `AGENTS-architecture.md` / `AGENTS-workflows.md` ("adding an action" becomes: data class with alias and
  `references()`, runtime class, one mapping line, one editor entry); CHANGELOG per `AGENTS-update-changelog.md`.
- The author handbook is unaffected except that message usage now also lists Msg actions.

## Left to the builder

- The mechanism that makes aliases known on a cold read (with the required test).
- Catalogue grouping and naming; whether field-less editors share a class.
- `NameResolver`'s exact shape.
- Whether `PreConditionData` becomes abstract.
- Exact labels where a tracker's current text differs from the table.

## Decided: renamed fields are renamed in the stored data too

`@Field` gives a field one stored key and cannot read an old key as a fallback. The user chose (2026-12-13) to rename
the keys in the database: the migration renames them, Java and Mongo names agree, and no `@Field` is needed afterwards.
(Rejected: renaming in Java only with `@Field("oldKey")`, which would leave a mapping annotation on every renamed field
and keep the old names in Mongo queries.)

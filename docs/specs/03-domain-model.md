# 03 — Domain Model

## Purpose

This chapter is the canonical inventory of the **domain entities**: every business
object (BO) and every persistence document (DO), how they relate, and how their
identity, lifecycle, and naming are organised. Implementation choices about *where*
the data lives and *how* the layers translate are split off into
[`05-persistence-and-mappers.md`](05-persistence-and-mappers.md). Runtime semantics
(what makes the domain *do* something) live in
[`04-runtime-engine.md`](04-runtime-engine.md).

## Layering: BO vs DO

The domain has two parallel object hierarchies:

- **Business Objects (BO)** — runtime, stateful, behaviour-rich. They live in
  `server.<domain>` packages. Examples: `Adventure`, `Location`, `Item`,
  `GenericContainer`, `Vocabulary`, `Word` (BO-side wrapper of the data class
  by the same name; identity is preserved across layers because `Word` is the
  same class on both sides — see "Vocabulary" below).
- **Data Objects (DO)** — persistence-shaped: MongoDB `@Document` documents,
  MySQL `@Entity` rows. They live in `model/` (Mongo) and `security/model/`
  (JPA). All names end in `Data` *except* the JPA security entities and `Word`,
  which is the only data class without the suffix because it doubles as both
  representation and runtime structure.

Translation between the two is the responsibility of the **mapper layer**
(see [`05-persistence-and-mappers.md`](05-persistence-and-mappers.md)).
A few entities (notably `Word`) are shared verbatim across the two layers.

## Naming conventions

Class-name suffixes are normative — they are how the codebase identifies the
role of a type.

| Role | Suffix | Example |
|------|--------|---------|
| Business Object | *(none)* | `Location`, `Item`, `Adventure` |
| Persistence Document / JPA Entity | `*Data` | `LocationData`, `ItemData`, `UserData` |
| Spring Data Repository | `*Repository` | `AdventureRepository`, `UserRepository` |
| Service | `*Service` | `AdventureService`, `UserService` |
| Mapper | `*Mapper` | `LocationMapper`, `CommandMapper` |
| Action / condition mappings | `*Mappings` catalogue | `ItemActionMappings`, `ConditionMappings` |
| Action (engine command pattern) | `*Action` | `TakeAction`, `MoveItemAction` |
| Condition | `*Condition` | `CarriedCondition`, `WornCondition` |
| Exception | `*Exception` | `QuitException`, `ItemNotFoundException` |
| Vaadin layout / view / editor | `*Layout`, `*View`, `*EditorView`, `*MenuView`, `*Editor` | see [`07-ui-and-navigation.md`](07-ui-and-navigation.md) |
| View model | `*ViewModel` | `LocationViewModel`, `ItemViewModel` |
| Adapter (description / picker bridges) | `*Adapter` | `LocationDescriptionAdapter` |

**Word is the documented exception.** It is a single class used in both layers.

## Identity strategy

| Layer | Generator | Field |
|-------|-----------|-------|
| MongoDB documents | ULID via `com.github.f4b6a3:ulid-creator` 5.2.4, lower-cased | `BasicData.id` (assigned in field initialiser) |
| MySQL entities (`UserData`, `AdventureAuthor.adventureId`, `AdventurePlayerId.{adventureId,userId}`) | ULID via `UlidCreator` (`@PrePersist` for `UserData`; explicitly set for the others) | `id`, all `length = 26`, `nullable = false`, `updatable = false` |

ULIDs are 26 lower-cased characters. The MySQL columns are sized accordingly so
that an `AdventureData.id` value can be used verbatim as
`AdventureAuthor.adventureId` to bind ownership across stores.

## Inheritance roots

```
BasicData            (Ided; has @Id String id assigned to ULID)
└── DatedData         (+@CreatedDate, @LastModifiedDate; touch())
    └── ThingData     (+DescriptionData, CommandProviderData)
        ├── LocationData
        └── ItemData      (+adventureId, locationId, isContainable, parentContainerId, isWearable, isWorn)
            └── ItemContainerData  (+items: List<ItemData>, maxSize, maxWeight)
└── DatedData
    └── AdventureData
└── DatedData
    └── VocabularyData
└── DatedData
    └── MessageData       (summary, text)
└── BasicData
    └── PictureData       (+adventureId, name, contentType, pictureContent → PictureContentData)
└── DatedData
    └── SystemMessageData (key, text — one editable override of a
                            SystemMessageKey catalog entry; see "System messages" below)
└── DatedData
    └── Word              (text, type, synonym)
└── BasicData
    └── DirectionData     (+descriptionData, destinationId, destinationMustBeMentioned, commandData)
└── BasicData
    └── CommandData       (+commandDescription, preConditions, actions: List<ActionData>)
└── BasicData
    └── CommandChainData  (+commands: List<CommandData>)
└── BasicData
    └── SubWorkflowData   (+name, commands: List<CommandData>)
   (WorkflowData           +commands: List<CommandData> (Workflow II)
                           +interceptorCommands: List<CommandData> (Responses)
                           +workflowOne: List<CommandData> (Workflow I)
                           +subWorkflows: List<SubWorkflowData> (Sub-workflows)
                            — a plain embedded field on AdventureData, not part of
                            the BasicData hierarchy; see "Workflow" below)
└── BasicData
    └── CommandProviderData (+availableCommands: Map<String, CommandChainData>)
└── BasicDescriptionData
    └── DescriptionData       (+shortDescription, longDescription)
    └── CommandDescriptionData (+verb, [adjective], [noun])
```

`BasicDescriptionData` is the parent of both display descriptions and command
descriptions because both share noun/adjective slots.

## Aggregate: Adventure

### Adventure (BO)

`server/Adventure.java` is the runtime aggregate root.

Holds:

- `id`, `title`, `currentLocationId`, `notes`.
- `pocket: GenericContainer` — the player's personal container.
- `locationMap: Map<String, Location>` — keyed by location id.
- `allItems: Map<String, Item>`, `allContainers: Map<String, Container>` — cross-
  cutting indices populated during mapping for fast lookup by id.
- `vocabulary: Vocabulary`, `messagesHolder: MessagesHolder`, `variableProvider: VariableProvider`.

### AdventureData (DO)

`model/AdventureData.java`, collection `adventures`, extends `DatedData`.

Fields:

| Field | Type | Notes |
|-------|------|-------|
| `title` | `String` | Display name. |
| `playerPocket` | `ItemContainerData` | The player's pocket. Embedded. |
| `unplacedItems` | `ItemContainerData` | The items that are nowhere at the start. Only a list: no action and no URL names it, and its `maxSize` is not checked. Never null; adventures stored without it have an empty one. Embedded. |
| `locationData` | `Map<String, LocationData>` | All locations, keyed by their id. Embedded, with their containers and items. |
| `currentLocationId` | `String` | Resolves into `locationData`. |
| `vocabularyData` | `@DBRef(lazy=false) VocabularyData` | The adventure's vocabulary. Saved and deleted with the adventure. Every word a text or command refers to must be in it. |
| `messages` | `Map<String, MessageData>` | Author-authored reusable text, keyed by each message's `id`. Embedded (owned 1:1 by the adventure). See [§ MessageData](#messagedata). |
| `systemMessages` | `Map<String, SystemMessageData>` | Sparse per-adventure overrides of engine text; keyed by `SystemMessageKey.id()`. Embedded. A key with no entry reads as its catalog default. See [§ System messages](#system-messages) below. |
| `pictureData` | `@DBRef(lazy=false) Map<String, PictureData>` | The adventure's uploaded pictures, keyed by id. `PictureEditorView` saves each picture on its own (`PictureService.save`) before saving the adventure; deleting the adventure deletes them. See [§ PictureData](#picturedata). |
| `soundData` | `@DBRef(lazy=false) Map<String, SoundData>` | The adventure's uploaded sounds, keyed by id; saved and deleted like the pictures (`SoundService`). |
| `font` | `AdventureFont`, default `DEFAULT` | The font of the run view's game text, stored as the constant's **name** (`DEFAULT`, `INTER`, `LORA`, `IBM_PLEX_MONO`, `MEDIEVAL_SHARP`, `CINZEL`, `OXANIUM`, `SHARE_TECH_MONO`, `SPECIAL_ELITE`, `IM_FELL_ENGLISH`, `COURIER_PRIME`, `ASIMOVIAN`, `AUDIOWIDE`, `UNIFRAKTUR_MAGUNTIA`, `CAVEAT`, `CARATTERE`, `ISLAND_MOMENTS`) — never rename or remove a constant. `AdventureFont.cssFontFamily()` is empty for `DEFAULT` (no override). Documents saved before the field existed have no `font` and load as `DEFAULT`; `getFont()` never returns null. Applied by `AdventureRunView` as Lumo's `--lumo-font-family` on the message list and input only; the web fonts (latin subset, SIL OFL except Special Elite which is Apache 2.0, with licence texts) are bundled under `META-INF/resources/styles/fonts/` and declared in `styles/adventure-fonts.css`, loaded globally by `@StyleSheet` on `AdventureBuilderServer`. Edited with the "Run Font" `Select` in `AdventureEditorView`. |
| `worldMapPictureId` | `String`, default `null` | The id (a key of `pictureData`) of the picture the author shows as the adventure's world map, or `null` while none is chosen. A plain id like `LocationData.pictureId`, not a DBRef; a missing picture is treated as none. Edited with the "World Map" `ComboBox` in `AdventureEditorView`, shown by `LocationMapView`; `PictureUsageTracker` reports it as a usage so the picture cannot be deleted while it is the map. |
| `notes` | `String` | Free-text outline; not used at runtime. Surfaced as a quick preview in `AdventuresMenuView`'s right-click context menu. |
| `variables` | `List<VariableData>`, default empty | The variables the author has defined — embedded (owned 1:1 by the adventure, like `messages`), as a list rather than a map because variable names are free text and may be illegal as Mongo field names. `defineVariable(name)` adds one (trimmed, case-sensitive, idempotent); `variableNames()` lists them. Created when a Set Variable action names a variable, see [`07-ui-and-navigation.md`](07-ui-and-navigation.md). |
| `workflowData` | `WorkflowData`, default `new WorkflowData()` | The adventure's global commands — **Workflow II** (`commands`), **Responses** (`interceptorCommands`) and **Workflow I** (`workflowOne`, stored as `arrivalProcesses`), plus the named **Sub-workflows** (`subWorkflows`). Embedded. See [§ Workflow](#workflow) below. |
| `builderVersion` | `String`, default `null` | The version of the adventure builder that last wrote this adventure, stamped by `AdventureService.saveAdventureData` from Spring Boot build info (the pom version). `null` means unknown. Saved games record it so `load` can warn when the adventure changed version since the save. |

Constructors initialise empty maps (including `systemMessages`) and an empty
`ItemContainerData("your pocket")`, and no `unplacedItems`.

`model/AdventureSummary.java` is a read-only record (`id`, `title`, `notes`,
`startable`) for the lists of adventures; it is never saved. See
[`05-persistence-and-mappers.md`](05-persistence-and-mappers.md#listing-adventures).

## Locations and the world

### Location (BO) / LocationData (DO)

`server/location/Location.java` extends the runtime `Thing`. `LocationData`
extends `ThingData` and is embedded in the adventure.

DO fields beyond `ThingData`:

| Field | Type | Notes |
|-------|------|-------|
| `itemContainerData` | `ItemContainerData` | Items in the location. Embedded. |
| `directionsData` | `Set<DirectionData>` | Exits. Embedded. |
| `timesVisited` | `int` | Increments on entry. |
| `maxItems` | `int`, default 99 | How many things can lie here; at least 1. `LocationMapper` gives it to the container of the run. The `maxSize` of `itemContainerData` does not count for a location (it was stored as 10 before authors could set a limit). Documents without the field read as 99. |
| `lumen` | `int`, default 50 | Light level; see `HasLight` API and `DescribeAction` semantics. |
| `pictureId` | `String`, optional | Id of the location's *default picture* (a key of `AdventureData.pictureData`); `null` = none. See [§ PictureData](#picturedata). |
| `mapColumn`, `mapRow` | `Integer`, optional | The location's cell on the world map's 20 × 20 grid (`PictureGrid.SIZE`; from 0, column from the left, row from the top); both `null` = not placed on the map. Set by placing, replacing and removing in `LocationMapView`; removing sets both to `null` and keeps the location. |

BO holds `directions: Container<Direction>`, `itemContainer: Container`,
`timesVisited`, `lumen`, `pictureId` and inherits the description and command map from `Thing`.

### Direction (BO) / DirectionData (DO)

`server/location/GenericDirection.java` (BO).
`model/DirectionData.java` (DO).

DO fields:

| Field | Type | Notes |
|-------|------|-------|
| `descriptionData` | `DescriptionData` | Short and long form of the exit text. |
| `destinationId` | `String` | Target `LocationData.id`. |
| `destinationMustBeMentioned` | `boolean` | Forces the player to name the destination in the command. |
| `commandData` | `CommandData` | The single trigger command (e.g. *go north*). |

A direction owns exactly one `CommandData`; the trigger is data, not hard-coded.

## Things, containers, items

### Thing (BO) / ThingData (DO)

`server/tangible/Thing.java` is the abstract runtime base class for everything
the player can perceive. `ThingData` is the persistence shape.

DO fields:

| Field | Type | Notes |
|-------|------|-------|
| `descriptionData` | `DescriptionData` | Long & short text. |
| `commandProviderData` | `CommandProviderData` | The map of commands keyed by description. |

### CommandProviderData / CommandChainData

A `CommandProviderData` is a `Map<String, CommandChainData>` where the key is a
**stable ULID chain ID** (not a derived command-spec string). This ensures that
command identity persists across edits to the verb, adjective, or noun descriptions.
A `CommandChainData` holds the ordered list of `CommandData` that all match that
chain — the engine evaluates them in order until one's PreConditions pass.

When matching commands at runtime, `GenericCommandProvider` filters chains by the
parsed `CommandDescription` (verb, adjective, noun) after retrieving them from the
map, and supports **empty noun wildcard matching** where a noun-less command can be
authored to apply to any item (e.g., a single `examine` command for all pickables).

### Item (BO) / ItemData (DO)

`server/tangible/Item.java` (BO). `model/ItemData.java`,
extends `ThingData`, embedded in the list of the container it lies in.

DO fields beyond `ThingData`:

| Field | Type | Notes |
|-------|------|-------|
| `adventureId` | `String` | The adventure it belongs to. |
| `locationId` | `String` | The location it is in; null in the pocket and for an item that is not placed. |
| `isContainable` | `boolean` | Can be placed in a container. |
| `parentContainerId` | `String` | The id of the container whose list the item is in: a location's, the pocket's, that of `unplacedItems`, or an item that holds things. A run takes the item's parent from it. |
| `isWearable` | `boolean` | Can be worn. |
| `isWorn` | `boolean` | Is currently worn. Implies carried. While worn, the item's short, long **and** enriched-short descriptions get the `SystemMessageKey.SM10` marker (default `" (worn)"`) appended by `Item`. Likewise an item with a `lumen` above 0 gets `SM67` (default `" (lit)"`) in all three, but its light level (`SM66`) only in the **long** description. |

Items have no collection of their own: moving one is taking it out of one
container's list, putting it into another's and saving the adventure.

Every item also has an **Orders** table (`ItemData.ordersData`, a
`CommandProviderData`; `Item.getOrders()` at runtime): what it does when told to.
Typed commands never run it. It is searched like the Responses, with the
wildcard noun (`CommandLookup`).

### ItemContainer (BO) / ItemContainerData (DO)

`server/tangible/GenericContainer.java` (BO). `model/ItemContainerData.java`,
embedded in the adventure, extends `ItemData` (a container *is* a wearable/
containable item).

An item that **holds things** (a bag, a character) is an `ItemContainerData` in
the list of the container it lies in, next to plain items; at runtime it is a
`GenericContainer` registered both as item and as container. Its weight includes
its contents, light from them reaches the location, it refuses itself and
anything it is already inside, and it offers only its own commands: those of the
things it holds are out of the player's reach.

DO fields beyond `ItemData`:

| Field | Type | Notes |
|-------|------|-------|
| `items` | `List<ItemData>` | Contents: plain items and containers. Embedded. |
| `maxSize` | `int`, default 10 | Capacity (a location has its own, `LocationData.maxItems`); a full container refuses the item with a failure result (`SM54`). |
| `maxWeight` | `Integer`, may be null | Weight limit of an item that holds things; null is unlimited. Checked when taking (`CarryLimits`), not by Move Item. |

## Vocabulary, words, command descriptions

### Word

`model/Word.java`, collection `words`, extends `DatedData`. Used **directly** as
both DO and BO.

| Field | Type | Notes |
|-------|------|-------|
| `text` | `String` | Lower-cased on construction. |
| `type` | `Word.Type` | `VERB` / `NOUN` / `ADJECTIVE` / `CONJUNCTION` / `PRONOUN`. The last two are special-purpose, author-created: `CONJUNCTION` (`and`, and its synonym `then`) marks a sub-command boundary in the parser; `PRONOUN` (`it`) resolves to the last-mentioned noun+adjective. The engine seeds neither; they come from the adventure's vocabulary. |
| `synonym` | `@DBRef Word` | Optional reference to a canonical word. |

When constructed from another word with the *synonym* constructor, the new word
adopts the existing synonym chain (no transitive references); when no synonym is
supplied, `synonym = null`. Synonyms MUST resolve in finitely many hops (no cycles).

### Vocabulary (BO) / VocabularyData (DO)

`server/vocabulary/Vocabulary.java` (BO). `model/VocabularyData.java`,
collection `vocabularies`, extends `DatedData`.

DO fields:

| Field | Type | Notes |
|-------|------|-------|
| `words` | `@DBRef(lazy=false) Map<String, Word>` | All words keyed by text. Saved and deleted with the adventure. |

The class also exposes a comprehensive list of **string constants** for UI
labels (e.g. `BACK_TEXT`, `SAVE_TEXT`, `UNKNOWN_WORD_TEXT`). Centralising these
makes the domain text translatable in one place.

Key methods:

| Method | Returns |
|--------|---------|
| `ensureWildcardNoun()` | The `Word` `"~"` (`WILDCARD_NOUN`, type `NOUN`), creating it if absent; an existing same-text word is returned untouched (never retyped or repointed). Called by the Response editor so a Response can be keyed on "any noun". |
| `findWordsBySynonym(Word aTarget)` | `List<Word>` of all words whose `synonym` field points to `aTarget` (excludes `aTarget` itself). Used by `WordEditorDialogue` to detect cascade-affected words when a synonym is reassigned. |

### CommandDescriptionData

`model/basic/CommandDescriptionData.java` extends `BasicDescriptionData`
(noun/adjective slots) and adds a `verb: @DBRef Word`. Has helpers:

- `getCommandSpecification(): String` — joins verb / adjective / noun with
  `CommandDescription.COMMAND_SEPARATOR`.
- `setCommandSpecification(String)` — splits the spec back into the three slots
  (currently bypasses the vocabulary; flagged with a TODO in source).

Two `CommandDescriptionData` are equal iff their command specifications are
equal — that is the key for command-chain lookup.

## Commands and chains

### CommandData

`model/CommandData.java` extends `BasicData`. A leaf command:

| Field | Type |
|-------|------|
| `commandDescription` | `CommandDescriptionData` |
| `preConditions` | `List<PreConditionData>` |
| `actions` | `List<ActionData>` — a single ordered list; all actions in it run in sequence when the command fires. There is no primary-action/follow-up-actions split at the data level (`CommandData.addAction(ActionData)` appends). |

### CommandChainData

`model/CommandChainData.java` extends `BasicData`. Ordered list of `CommandData`
sharing the same `commandSpecification` key. The engine walks the list in
order and runs every command whose PreConditions all pass, until a
command containing a `BreakAction` has run.

### Workflow

`model/WorkflowData.java` — a minimal `@Data` POJO, **not** a `BasicData`
subclass and not its own MongoDB collection:

```java
public class WorkflowData {
    private List<CommandData> commands = new ArrayList<>();             // Workflow II
    private List<CommandData> interceptorCommands = new ArrayList<>();  // Responses
    @Field("arrivalProcesses")                                          // the stored name
    private List<CommandData> workflowOne = new ArrayList<>();          // Workflow I
    private List<SubWorkflowData> subWorkflows = new ArrayList<>();     // Sub-workflows
}
```

It lives as a plain embedded field on `AdventureData.workflowData` (see the
field table above) and holds the adventure's *global* commands — built from
the identical `CommandData` shape as location/item commands, but not scoped
to one `Thing`. Three independent lists and any number of named ones:

- **`commands` — Workflow II.** Run automatically after **each parsed
  sub-command** of a turn, once that sub-command has been dispatched. The verb
  is not required.
- **`interceptorCommands` — Responses.** Tried only as a **fallback**, after
  pocket/location dispatch has failed to match the verb at all. An exact
  `(verb, adjective, noun)` match that a location or item command also
  carries loses to that local command. The verb is required. The noun may be
  the wildcard `~` (`VocabularyData.WILDCARD_NOUN`, a persisted NOUN `Word`
  created on demand by `ensureWildcardNoun()`), which matches any typed noun
  or none — see [`04-runtime-engine.md` § Wildcard noun](04-runtime-engine.md#wildcard-noun-). (This
  *persisted* field name predates the engine rename — the runtime table is
  now `Workflow.responses`.)
- **`workflowOne` (stored as `arrivalProcesses`) — Workflow I.** Run automatically whenever the
  current location's description is (re)shown: after a `MovePlayerAction`
  walk-in (their output follows the destination's arrival description) and on
  an explicit look / describe (`LookAction`, in the author's
  `describe` Response). They re-fire on **every** redescribe by
  design — an author who wants "only once" adds a guard condition. The list is
  adventure-wide, not per location: gate an entry with a *player is at*
  precondition. The verb is not required — verb / adjective / noun are not
  matched against the player's input and only label the entry. See
  [`04-runtime-engine.md` § Workflow](04-runtime-engine.md#workflow-i-workflow-ii-and-responses).
- **`subWorkflows` — Sub-workflows.** Each `SubWorkflowData` (a `BasicData`) has a `name`, unique within the
  adventure ignoring case, and its own `commands`, whose **list order is the order they run in**. A table runs
  only when a `CallActionData` names it by id, so renaming is safe. Verb, adjective and noun are all optional.
  `findSubWorkflow(id)` looks one up. Adventures saved before the field existed load with an empty list. See
  [`04-runtime-engine.md` § Sub-workflows](04-runtime-engine.md#sub-workflows).

At runtime, `WorkflowMapper.populate(WorkflowData, Workflow)` layers `commands`
onto the engine `Workflow` (`server/engine/Workflow.java`) via `addWorkflowTwoEntry`,
`interceptorCommands` via `addResponse`, `workflowOne` via
`addWorkflowOneEntry` and `subWorkflows` via `addSubWorkflow` / `addSubWorkflowEntry`, after
`GameContext.setUpWorkflows()`; the engine plants no built-in entries — see
[`04-runtime-engine.md` § Workflow](04-runtime-engine.md#workflow-i-workflow-ii-and-responses).
Authored via `WorkflowTwoEditorView` (`author/adventures/:adventureId/workflow2`,
Workflow II) and `ResponsesEditorView`
(`author/adventures/:adventureId/responses`, Responses) and
`WorkflowOneEditorView` (`author/adventures/:adventureId/workflow1`, Workflow I), all built on the shared `CommandListEditorView`.
Sub-workflows are listed by `SubWorkflowsMenuView` (`author/adventures/:adventureId/subworkflows`); one table's
entries by `SubWorkflowEditorView`, which extends `CommandListEditorView`.

## Pictures

### PictureData

`model/PictureData.java`, `@Document(collection = "pictures")`, extends
`BasicData` (a ULID `id`; no timestamps). One document per uploaded image,
owned by one adventure and referenced from `AdventureData.pictureData`.

| Field | Type | Notes |
|-------|------|-------|
| `adventureId` | `String` | The owning adventure (set by `PictureEditorView`). |
| `name` | `String` | Author-chosen label; required; shown in lists and pickers. Need not be unique. |
| `pictureContent` | `@DBRef(lazy=true) PictureContentData` | The image bytes, in a document of their own (`picturecontent`, `{id, content: byte[]}`), so loading an adventure never loads images. Deleted with the picture; resolved only when a picture is shown (`imageBytes()`). |
| `legacyContent` | `byte[]`, stored as `content` | Only for pictures stored before the split, whose bytes sat inline in the picture document. Read, never written: `PictureContentMigration` moves them at startup and `PictureService.save` does so on a save. `imageBytes()` falls back to it. |
| `contentType` | `String` | `image/png`, `image/jpeg` or `image/webp` — sniffed from the bytes' magic numbers at upload, never taken from the file name. |

Uploads are capped at 2 MB. A picture is referenced by its `id` from
`LocationData.pictureId` (the location's *default picture*), from
`AdventureData.worldMapPictureId`, and from `PictureActionData.pictureId` and
`OverlayActionData.pictureId`; nothing else holds one. At runtime the current
picture is `GameContext.currentPictureId` — see
[`04-runtime-engine.md` § Pictures](04-runtime-engine.md#pictures).

## Messages, variables, IO

### MessageData

`model/MessageData.java`, extends `DatedData`. Embedded in `AdventureData.messages`, a map keyed by the
message's `id` — not a collection or document of its own.

| Field | Type | Notes |
|-------|------|-------|
| `id` | `String` | Inherited from `BasicData` (a ULID, assigned on creation). The map key and the **only** reference to a message: `MessageActionData.messageId` holds it. Never edited. |
| `summary` | `String` | A short, free-text label of what the message says, shown to authors in lists and pickers. Not a reference and not required to be unique. |
| `text` | `String` | The message body. |
| `font` | `AdventureFont`, default `DEFAULT` | The font this message is shown in when the adventure runs, stored as the constant's **name** (same stability rule as `AdventureData.font`). `DEFAULT` means "no override": the adventure's own `font` applies, so a message cannot ask for the application's own font in an adventure that has a Run Font. Absent or null loads as `DEFAULT`; `getFont()` never returns null. Edited with the "Message Font" select in `MessageEditorView`. |

### MessagesHolder

`server/storage/message/MessagesHolder.java` is the runtime cache of messages
keyed by message id. `MessageAction` looks up text here. Text and font are one entry per id
(`getMessageId`, `getFont`; an unknown id has `DEFAULT`), filled by `RunLoader` for each run (every run has its own holder).

### Message fonts at run time (`FontMarkup`)

Actions don't print: each returns a result message, a command's (or chain's) messages are joined into one
string, and `GameLoop` prints that string once per turn. So a message's font has to travel inside the text.
`MessageAction` (built by its mapping in `MediaActionMappings` from the holder's text **and** font) wraps its text with
`FontMarkup.wrap(text, font)` — `START <font name> SEP <text> END`, three Unicode private-use characters
(`U+E000`–`U+E002`; control characters would be removed by the `String.trim()` in `Workflow`). `DEFAULT`
and blank text are never wrapped, so adventures without message fonts produce byte-identical output.

`AdventureRunView.renderNarratorLines` runs `FontMarkup.split` on the turn's text (both the per-turn lines and
the opening room) into runs of one font and ink. The turn is always **one** `MessageListItem`; `RunText` puts each run
into a `<span>` with the font's class (`AdventureFont.cssClassName()`, e.g. `run-font-special-elite`), which
`styles/adventure-fonts.css` maps to the font, and the ink's class (`RunColours`). For that the message list is in
Markdown mode, but no text acts as Markdown: a message is a single HTML block without line breaks in its source, which
Markdown passes through, and the text in it, the player's too, is escaped. The console's default sink uses
`FontMarkup.strip`; a browser session's sink keeps the markers. Unknown font names (a retired font) fall back to
`DEFAULT`. Only `MessageAction` text gets a font — location/item descriptions and system messages do not.

**Ink markers.** `InkAction` leaves `INK <#RRGGBB or DEFAULT> SEP` (`FontMarkup.inkMarker`, `INK` is `U+E003`) in the
text. It has no end: it colours everything after it, whatever its kind, until the next marker. `split(text, startInk)`
gives every segment its ink; each marker vanishes with one of the separators around it, all other white space stays.
`inkAfter` tells the ink at the end of a text. A marker is not blank, so code that asks whether
something was said must look at `FontMarkup.strip(text)`.

`GameColour` (`model`) is a valid colour, `#RRGGBB` in upper case. It knows the eight names, parses what an author types
and picks black or white as the readable ink on a paper. Only its hex value is stored; at run time `null` is the default.

### System messages

Two collaborating types back the "Manage System Messages" screen:

- **`server/storage/message/SystemMessageKey.java`** — a Java `enum`, the
  fixed catalog of built-in engine text. Each constant carries an id (kept
  verbatim for entries that already used `MessagesHolder`'s
  negative-id convention, so a future engine rewiring needs no id remap), a
  default English `text`, and a translator-facing
  description. Helpers: `defaultText()`, `id()`,
  `description()`, `fromId(String)`. Engine code that used to hold raw
  literals now calls `SystemMessageKey.SMnn.defaultText().formatted(...)` —
  see [`04-runtime-engine.md`](04-runtime-engine.md#action-catalog).
- **`model/SystemMessageData.java`** — extends `DatedData`, no collection of
  its own. Stores only the mutable text for one catalog `key`. Storage is
  **sparse**: an entry is written the first time an adventure edits a key away
  from its default; an unedited key has no entry. Embedded in
  `AdventureData.systemMessages` (a plain map), so
  the overrides are per adventure by construction.

`server/support/PlaceholderSpec.java` validates that an edited override keeps
exactly the `%s` / `%n$s` argument positions of the catalog default, so a
reworded message can't trigger a `MissingFormatArgumentException` at runtime.
The catalog is fixed — the screen can edit an entry but never create, delete,
or rename one.

### VariableData

`model/VariableData.java`, extends `BasicData`, embedded in `AdventureData.variables` (no collection
of its own). Fields: `name` (the identity — `equals`/`hashCode` use it only) and `initialValue`
(`int`, default 0; the value a game starts with — not yet editable in the UI). `VariableMapper`
(`server/mapper/`) puts each one, at its start value, into the run's own `VariableProvider` when a game starts.

### VariableProvider / Variable

`server/support/VariableProvider.java`, `Variable.java`. Holds named
variables consumed by the `*VariableAction` and `*VariableCondition` families.
Variables must be defined or added first through the SetVariableAction before they 
can be used in any other action or condition. Propper mapping between the `VariableProvider` and
the `VariableData` is available trhough the `VariableMapper`.

## Action and PreCondition data

Concrete `ActionData` and `PreConditionData` subclasses live in
`model/action/` and `model/condition/`, one DO per runtime kind. The engine's
behavioural catalog is the subject of [`04-runtime-engine.md`](04-runtime-engine.md);
this chapter only documents the storage shape.

**Stored type names.** Every concrete class carries `@TypeAlias`, so `_class` holds
`action.<Name>` / `condition.<Name>` (the simple name without `ActionData` /
`ConditionData`, e.g. `action.MovePlayer`, `condition.Not`) instead of the full class
name. An alias is never changed once released; `TypeAliasTest` pins them.
`PreConditionData`, like `ActionData`, is abstract.

**Reference field names** are consistent: an item is `thingId`, a container
`containerId`, one variable `variableName`, two variables `firstVariableName` /
`secondVariableName`, a set value `value`. Renamed in December 2026 (stored keys too,
by the startup migration): Carried `itemId`; Increment/Decrement/DiagnoseVariable,
Print, Random `name`; Add/SubtractVariable `firstName` / `secondName`; Same
`variableNameOne` / `variableNameTwo`; SetVariable `variableValue`; Create
`containerProviderId`.

| ActionData | Maps to |
|------------|---------|
| `CreateActionData`, `DestroyActionData` | `CreateAction` (add to a container), `DestroyAction` (remove from its parent container) — both authorable via the Action editor ("Create Item" / "Destroy") |
| `DescribeActionData` | `DescribeAction` |
| `PictureActionData` | `PictureAction` (`pictureId` — a key of `AdventureData.pictureData`) |
| `OverlayActionData` | `OverlayAction`; fields `x` (column) and `y` (row), each 0 to 19 on the picture's 20 × 20 grid, `width` and `height` in cells (0 or more, never past the grid; default 1), and `pictureId` — a key of `AdventureData.pictureData`; shown to authors as "Overlay" |
| `DropActionData`, `TakeActionData`, `WearActionData`, `RemoveActionData` | inventory-handling actions |
| `AutoTakeActionData`, `AutoDropActionData`, `AutoWearActionData`, `AutoRemoveActionData` | AutoTake / AutoDrop / AutoWear / AutoRemove — parameterless; the item is resolved at runtime from the typed noun (see [`04-runtime-engine.md` § Auto item actions](04-runtime-engine.md#auto-item-actions-autotake-autodrop-autowear-autoremove)) |
| `AutoTake2ActionData` | `AutoTake2Action` (PAW's AUTOT); `containerId` — the id of a location, of the player pocket or of an item that holds things; shown to authors as "AutoTake2" |
| `MovePlayerActionData`, `MoveItemActionData` | spatial actions |
| `MessageActionData` | text emission; ends the line after its text (PAW's MESSAGE) |
| `MesActionData` | text emission without a line break (`MesAction`, PAW's MES); same `messageId` field as `MessageActionData`; shown to authors as "Msg" |
| `PrintActionData` | print a variable's value without a line break (`PrintAction`, PAW's PRINT); one field, `variableName` |
| `InventoryActionData` | print pocket |
| `DiagnoseVariableActionData` | print a variable's name and value (`DiagnoseVariableAction`); one field, `variableName` |
| `DiagnoseVariablesActionData` | print every variable and its value, one per line (`DiagnoseVariablesAction`); parameterless |
| `TurnsActionData` | print the number of turns taken (`TurnsAction`); parameterless, it reads the standard `TURNS` variable |
| `QuitActionData` | end the session (`QuitAction`) |
| `BreakActionData` | stop the rest of the current command chain / action list (`BreakAction`) |
| `ExitActionData` | `ExitAction` (PAW's DONE); no fields; shown to authors as "Exit" |
| `CallActionData` | `CallAction` (PAW's PROCESS); one field, `subWorkflowId` — the id of a `SubWorkflowData`; shown to authors as "Call" |
| `SetVariableActionData`, `IncrementVariableActionData`, `DecrementVariableActionData` | variable mutations |
| `ListAtActionData` | `ListAtAction` (PAW's LISTAT); one field, `containerId` — the id of a location's `ItemContainerData` or of the player pocket; shown to authors as "ListAt" |
| `DoAllActionData` | `DoAllAction` (PAW's DOALL); `scope` — a `DoAllScope` (`HERE`, `DROPPABLE`, `WEARABLE`, `WORN`, `INSIDE`) — and, only for `INSIDE`, `containerId` — the id of a location, of the player pocket or of an item that holds things; shown to authors as "Do All" |
| `PictureModeActionData` | `PictureModeAction`; one field, `mode` — a `PictureMode` (`ON`, `OFF`, `DEFAULT`); shown to authors as "PictureMode" |
| `ClickModeActionData` | `ClickModeAction`; one field, `mode` — a `ClickMode` (`ON`, `OFF`); shown to authors as "ClickMode" |
| `InkActionData`, `PaperActionData` | `InkAction`, `PaperAction` (PAW's INK and PAPER); one field, `colour` — `#RRGGBB` in upper case or `DEFAULT`; a missing colour counts as `DEFAULT`, anything else is refused on import and when the adventure is mapped; shown to authors as "Ink" and "Paper" |
| `NewLineActionData` | `NewLineAction` (PAW's NEWLINE); no fields; shown to authors as "NewLine" |
| `SysMesActionData` | `SysMesAction` (PAW's SYSMESS); one field, `messageKeyId` — the id of a `SystemMessageKey`, e.g. `"15"`; shown to authors as "SystemMsg" |
| `RandomActionData` | `RandomAction` (PAW's RANDOM); one field, `variableName` — the variable set to a random integer 0..99 |
| `AddVariableActionData`, `SubtractVariableActionData` | `AddVariableAction` / `SubtractVariableAction` (PAW's ADD / MINUS); fields `firstVariableName`, `secondVariableName` — the first variable's value is added to / subtracted from the second |

| PreConditionData | Maps to |
|------------------|---------|
| `CarriedConditionData`, `WornConditionData`, `HereConditionData`, `ItemAtConditionData`, `PlayerAtConditionData` | item / location predicates |
| `ChanceConditionData` | random-roll gate (`ChanceCondition`) |
| `ClickedConditionData` | a click on the picture (`ClickedCondition`); fields `x0`, `y0` (first column and row; stored as `x` and `y`) and `x1`, `y1` (last column and row), each 0 to 19 on the picture's 20 × 20 grid and all included; `x1` or `y1` missing (stored before areas existed) means the same as `x0` or `y0`; true only while a click in that area is handled, offered in Workflow II and sub-workflow entries only |
| `EqualsConditionData`, `GreaterThanConditionData`, `LessThanConditionData`, `SameConditionData` | variable comparisons |
| `NotConditionData` | composite — wraps another `PreConditionData` and inverts its result. Applied in the UI via a per-condition **Negate** checkbox (`ConditionRow.toConditionData()`) rather than being one of the directly-selectable condition kinds. |

## Security / access control entities

`security/model/` contains the JPA entities that bridge user identity to
adventure ownership and access. The fields are detailed in
[`05-persistence-and-mappers.md`](05-persistence-and-mappers.md#mysql-schema)
and the access rules in
[`06-security-and-access-control.md`](06-security-and-access-control.md).

| Entity | Table | Identity |
|--------|-------|----------|
| `UserData` (`UserDetails`) | `users` | ULID `id`; unique `username`. `roles` is an `@ElementCollection` of `Role` enum strings. |
| `Role` (enum) | — | `ADMIN`, `AUTHOR`, `PLAYER`. |
| `AdventureAuthor` | `adventure_authors` | `adventureId` is the primary key; one author per adventure. |
| `AdventurePlayer` | `adventure_players` | Composite PK `AdventurePlayerId(adventureId, userId)`. |

## Domain diagram

```
Adventure (BO)
├── Vocabulary           (wraps VocabularyData → words, special-verb slots)
├── MessagesHolder       (runtime cache of MessageData)
├── VariableProvider     (named runtime variables)
├── pocket: Container    (the player's GenericContainer)
├── Workflow             (Workflow II + Responses, from AdventureData.workflowData)
├── (system messages)    (SystemMessageData overrides of the SystemMessageKey catalog)
└── locationMap: Map<String, Location>
     └── Location  (Thing + directions + items + lumen)
          ├── ItemContainer
          │    └── Item[] (Containable, Wearable)
          ├── Direction[]   (Description + destinationId + Command)
          └── CommandChain[] (CommandDescription + Command[], each Command =
                               PreCondition[] + Action[], tried in order)

Cross-store
├── (MySQL) UserData (Spring Security UserDetails)
├── (MySQL) AdventureAuthor (adventureId PK → UserData)
└── (MySQL) AdventurePlayer (PK (adventureId,userId) → UserData)
```

## Lifecycle and ownership invariants

1. **One aggregate.** Locations, containers and items live inside the
   `AdventureData` document and are saved and deleted with it. Words, pictures
   and sounds are documents of their own that belong to one adventure; saving and
   deleting them is explicit (see [`05-persistence-and-mappers.md`](05-persistence-and-mappers.md#saving-an-adventure)).
2. **Ids are unique in an adventure.** Every location, container and item keeps its
   `id` for life, and no two in one adventure share one: commands refer to them by it.
3. **Vocabulary uniqueness.** Two `Word` documents with the same `(text, type)`
   cannot coexist in one adventure's `VocabularyData.words`.
4. **Special-word completeness.** Before play begins, every special-word slot on
   `VocabularyData` MUST resolve to a non-null `Word`.
5. **Container capacity.** A container at `maxSize` refuses an item with a
   failure result (`SM54`); `add` refuses a non-containable one (`SM65`). `place`,
   which Create uses, takes non-containable ones, too.
6. **Worn ⇒ Carried.** An item with `isWorn = true` MUST be in the player's
   pocket (or one of its sub-containers). Drop-while-worn auto-runs `RemoveAction`.
7. **Pictures and sounds are saved on their own.** Creating or changing one goes
   through its editor → `PictureService.save` / `SoundService.save` (then the adventure
   is saved). Deleting an adventure removes them with their content documents.
8. **Words belong to the vocabulary.** A word that a description or command refers to
   MUST be in the adventure's `VocabularyData`, because only the words in it are saved.

## Source pointers

- `src/main/java/com/pdg/adventure/api/` — `Action`, `PreCondition`, `Command`,
  `CommandDescription`, `Container`, `Containable`, `Wearable`, `Direction`,
  `Visitable`, `HasLight`, `HasCommands`, `Describable`, `Ided`,
  `ExecutionResult` (`Mapper` lives in `server/mapper/`).
- `src/main/java/com/pdg/adventure/model/basic/` — `BasicData`, `DatedData`,
  `BasicDescriptionData`, `DescriptionData`, `CommandDescriptionData`.
- `src/main/java/com/pdg/adventure/model/` — `AdventureData`, `LocationData`,
  `ItemData`, `ItemContainerData`, `DirectionData`, `CommandData`,
  `CommandChainData`, `CommandProviderData`, `MessageData`,
  `SystemMessageData`, `WorkflowData`, `VocabularyData`, `Word`, `ThingData`,
  `SavedGameData` (a saved game, collection `savedgames`) and `GameSnapshotData`
  (its embedded runtime state).
- `src/main/java/com/pdg/adventure/model/action/` — every `*ActionData`
  (incl. `BreakActionData`).
- `src/main/java/com/pdg/adventure/model/condition/` — every `*ConditionData`.
- `src/main/java/com/pdg/adventure/server/Adventure.java`,
  `server/location/{Location,GenericDirection}.java`,
  `server/tangible/{Thing,Item,GenericContainer,ItemIdentifier}.java`,
  `server/vocabulary/Vocabulary.java`,
  `server/storage/message/{MessagesHolder,SystemMessageKey}.java`,
  `server/support/{Variable,VariableProvider,DescriptionProvider,ArticleProvider,PlaceholderSpec}.java`.
- `src/main/java/com/pdg/adventure/security/model/` — `UserData`, `Role`,
  `AdventureAuthor`, `AdventurePlayer`, `AdventurePlayerId`.

## Known gaps

- **`CommandDescriptionData.setCommandSpecification` bypasses the vocabulary**
  (`CommandDescriptionData.java:57`). The TODO in source flags this; a rebuild
  SHOULD route every word creation through `Vocabulary` so synonym and
  duplicate rules apply uniformly.
- **`Variable` state is saved with a saved game** (`GameSnapshotData.variables`); it
  is otherwise in memory only. The `saveWord` / `loadWord` slots on `VocabularyData`
  are not used by the engine: the author binds `save ~` / `load ~` Responses instead.

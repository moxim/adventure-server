# Simpler adventure persistence and one-way mappers

## Intent

The application treats an adventure as one unit — it is loaded whole and saved whole — but stores it as a graph of
documents in eight collections, held together by reflective machinery. That machinery is the most fragile code in the
storage layer and makes every persistence change risky. The goal is clean code: storage that matches how the
adventure is used, with explicit saving and deleting instead of event-listener magic. Separately, the mappers promise a
runtime → data direction that nothing uses.

What exists today (checked 2026-12-14):

- **Graph:** `AdventureData` → `@DBRef` pocket (`ItemContainerData`), `locationData` (→ `LocationData` → `@DBRef`
  `itemContainerData` → `@DBRef` `items`, recursively for containers in containers), `pictureData` / `soundData`
  (→ lazy `@DBRef` binary content), `vocabularyData` (→ `@DBRef` words; descriptions and command descriptions also
  `@DBRef` their `Word`s, words `@DBRef` their synonym). 12 `@DBRef` fields, 18 `@CascadeSave` / `@CascadeDelete`.
- **Machinery:** `CascadeSaveMongoEventListener` (219 lines: reflective recursion, two ThreadLocal visited-sets, a depth
  counter, a UUID-assignment pass that must run before the cascade pass), `CascadeDeleteHelper` (147, reflective,
  resolves lazy proxies), `AdventureDocumentGraph` (162, follows DBRefs for duplicate / export / import),
  `UuidIdGenerationMongoEventListener`.
- **Usage:** `AdventureService.saveAdventureData` has 26 callers and each save cascades through every location,
  container, item and word. Only 6 calls save a single location (`saveLocationData`), 4 save a single item
  (`ItemService.saveItem` / `removeSupersededDocument`). `getAdventures()` loads every adventure's full graph eagerly,
  just to list them.
- **Data (local DB):** 5 adventures; locations 30 docs / ~100 KB, items 21 / ~25 KB, containers 36 / ~23 KB, words 255
  / ~43 KB. The largest adventure document is ~25 KB; Mongo's limit is 16 MB. Every location / container / item
  document is referenced from exactly one place; no orphans, no dangling references (87 references).
- **Mappers:** `Mapper<DO, BO>` declares `mapToBO` and `mapToDO`. No production code outside `server/mapper` calls any
  `mapToDO`; the mappers only call each other's. Several throw `UnsupportedOperationException("Not implemented yet")`.

## Goals

- **Embed what the adventure owns** (approach B, chosen by the user): locations, their item containers and items
  (recursively), and the player pocket become sub-documents of the adventure document.
- Save and delete an adventure **explicitly** in `AdventureService`; remove the cascade event listener and the cascade
  annotations.
- Simplify duplicate / export / import to the references that remain.
- Make mappers **one-way** (data → runtime) and delete every `mapToDO`.

## Non-goals

- Embedding vocabulary and words (approach A). Words are a genuinely shared reference graph (descriptions in items,
  locations and commands point at them; 59 words are synonyms of another); they keep their collections and `@DBRef`s.
  Can follow later as its own step.
- Moving picture / sound content: binary, up to ~1 MB each, loaded lazily — stays in its own documents.
- Concurrent-edit protection (optimistic locking). Today two tabs saving the same adventure already overwrite each
  other through the cascade; after this change it is plainly "the last save of the adventure wins". Unchanged
  behaviour, now explicit.
- Removing now-redundant fields such as `ItemData.adventureId` / `locationId` (still read at runtime; separate cleanup).
- The action / condition mappers (covered by the action-condition-registries spec, which already drops their
  `mapToDO`).

## Anti-goals

- Losing or duplicating any location, container or item in the migration.
- A new generic persistence framework replacing the old one: the replacement is a few explicit, readable methods.
- Breaking import of export files written before the change.

## Approaches considered

- **A. Embed everything except binary content**, words included. Removes the most machinery, but descriptions would
  have to reference words by id instead of holding `Word` objects — a large model change of its own.
- **B. Embed what the adventure owns, keep `@DBRef` only for genuinely shared data (words) and binary content** —
  *chosen*. Matches the load-whole / save-whole usage; removes the cascade-save listener, most of cascade delete and
  the location / item / container repositories, without touching how words are referenced.
- **C. Keep the collections, make saving explicit.** No data migration, but the DBRef graph code for duplicate /
  export stays and the eight-collection layout remains.

## Design

### 1. Embedded aggregate

- `AdventureData.playerPocket`, `AdventureData.locationData`, `LocationData.itemContainerData` and
  `ItemContainerData.items` lose `@DBRef`, `@CascadeSave` and `@CascadeDelete`; they are stored inline.
- `LocationData`, `ItemData`, `ItemContainerData` lose `@Document` (the `locations`, `items`, `containers` collections
  go away after the migration). Their `id` stays and is stored as `_id` inside the sub-document; every existing id is
  kept. *Verified 2026-12-14:* `@Id` is on `BasicData.id`, and the objects already embedded today (commands, command
  descriptions, conditions, actions) are stored with `_id`, so inlined documents keep the key Spring Data reads.
  Because the `*Data` classes compare with `onlyExplicitlyIncluded` equality, the migration test compares ids
  **field by field** (every location, container and item id, the `locationData` map keys, `currentLocationId`,
  `destinationId`s), not by object equality.
- Item polymorphism (`ItemData` vs `ItemContainerData` in the same list) is resolved by `_class` as today. If the
  action-condition-registries spec's aliases are in place, these classes get aliases too *(builder's call whether to
  include them in that alias list)*.
- Ids are still assigned before the first save. The UUID-assignment part of the cascade listener (assigning ULIDs to
  nested `Ided` objects) is kept as a plain recursive pass — or ids are assigned at construction, if every embedded
  class already does so; the builder checks `BasicData` and decides. `UuidIdGenerationMongoEventListener` stays for
  top-level documents.

### 2. Explicit save and delete

`AdventureService` becomes the one place that writes an adventure:

- `saveAdventureData(adventure)`: save the vocabulary and its words (today reached only through the cascade —
  `saveWordData` has no callers), then the adventure document (which now contains locations, containers, items).
  Pictures and sounds keep being saved by `PictureService` / `SoundService` as today (they were never cascade-saved).
- Words referenced by a description must be saved before the adventure. Rule: every word a description or command
  description references belongs to the adventure's vocabulary, so saving the vocabulary's words first covers them.
  The builder verifies this with tests for the flows that create words while editing (new item / location / command
  descriptions) and, if a flow can reference a word outside the vocabulary, saves that word explicitly in the flow.
- `saveLocationData(location)` and `ItemService.saveItem` / `removeSupersededDocument` become operations on the loaded
  adventure followed by `saveAdventureData` (or a targeted `$set` on the sub-document path — builder's call; the
  plain full save is acceptable at the sizes above).
- `deleteAdventure(id)`: deletes, explicitly and in this order, the adventure's picture content + pictures, sound
  content + sounds, words + vocabulary, its saved games *(builder checks whether saved games are deleted today; keep
  current behaviour)*, then the adventure document. `deleteLocation` becomes removing the entry from the map and
  saving.
- Removed: `CascadeSaveMongoEventListener`, `CascadeSave`, `CascadeDelete`, `CascadeDeleteHelper` (if, after the above,
  nothing uses it — picture / sound content deletion becomes explicit in their services), `LocationRepository`,
  `ItemRepository`, and the per-collection query methods of `ItemService` that become unused.
- `LocationProvider` (the one caller of `findLocationById`) looks the location up in the loaded adventure.
- Listings stop loading whole adventures *(my call)*: a read-only `AdventureSummary` record (id, title and whatever
  the lists show) is loaded with a projection. It is a separate type, not a partly filled `AdventureData`, so it can
  never be saved over an adventure by mistake. Callers today: `AdventureAccessService.getAdventuresForUser` →
  `AdventuresMenuView` and `AdventureAssignmentView`. Where a list action needs the full adventure (edit, run,
  duplicate, the startable check), it loads it by id. `LoadAdventureAction.listAdventures` (logging only) goes away
  with the run-context spec.

### 3. Migration

A new `ApplicationRunner` in the style of `OverlayActionSizeMigration`, on raw documents:

1. For each adventure document, replace each DBRef to `locations` / `containers` / `items` by the referenced document,
   inlined as is (all fields, including `_id` and `_class`), recursively
   (location → container → items → nested containers → items). The pocket the same way.
2. Write the adventure document back.
3. Delete exactly the documents that were inlined. Documents in those collections that no adventure reached are
   logged and left in place (none exist locally today); a dangling reference stops the migration for that adventure
   with an error, leaving it unchanged.
4. Idempotent: an adventure with no such DBRef left is skipped.

Exports: `AdventureDocumentGraph` now only follows references to vocabularies, words, pictures, picture content,
sounds and sound content. `AdventureExporter.FORMAT_VERSION` goes up by one; `ALLOWED_COLLECTIONS` drops the three
collections for new files.

**Import upgrade chain (shared rule with the action-condition-registries spec):** the importer holds one upgrade step
per format version and applies them in order to an older file (`v1 → v2 → v3 …`) before its checks. This spec adds
the step "inline location / container / item documents" (the same function as the migration). Each spec adds its own
step for its own version number, so the two can ship in either order without coordination.

Duplicate: today a copy gives every location, container and item a new id. That stays the visible behaviour: the
duplicator **re-ids embedded locations, containers and items** with the same old-to-new id map it already applies
(every id string and map key is rewritten), so a copy shares no ids with its original. Other embedded documents
(commands, conditions, actions) keep their rule "embedded documents keep their ids".

### 4. One-way mappers

- `Mapper` keeps only the data → runtime direction (`mapToBO`, `mapToBOs`); `mapToDO` / `mapToDOs` are removed from the
  interface and every implementation, together with the code only they reach.
- Why this is safe (checked 2026-12-14): nothing writes runtime objects back as data. Authors edit `*Data` objects
  and save them with `AdventureService.saveAdventureData`; saved games are built by `GameStateSnapshotter` straight
  from the runtime objects (ids, positions, variables — no mapper); export, import and duplicate copy raw documents.
  The only callers of `mapToDO` are other mappers' `mapToDO` and tests.
- 55 test classes call `mapToDO`. Tests that only check `mapToDO` are removed; tests that use a round trip to check
  that `mapToBO` keeps a field (e.g. `CallActionRealDispatchTest.mapToDO_givesTheTableIdBack`) are rewritten to assert
  on the runtime object, so no `mapToBO` coverage is lost.

## Delivery order

1. One-way mappers (independent, smallest).
2. Explicit save / delete with the current collections still in place (behaviour-preserving; proves word saving and
   the delete order before the data moves).
3. Embedding + migration + export / import upgrade; repositories and cascade classes removed.
4. Listing summary (`AdventureSummary`).

## Constraints

- No production environment, but local and demo databases must migrate without loss; a test migrates a copy of the
  real document shapes (location → container → container → item, pocket, empty containers) and compares the loaded
  `AdventureData` before and after.
- Existing exports must still import.
- JDK 25 for Maven. Integration tests that need Mongo follow AGENTS-testing / AGENTS-verification (throwaway
  database).
- Docs in step: `docs/specs/03-domain-model.md` (aggregate shape), `05-persistence-and-mappers.md` (collections,
  explicit save/delete, one-way mappers, migration, export format), `AGENTS-architecture.md` (mapper system, DDD
  patterns); CHANGELOG.

## Oddity to resolve on the way

`AdventureData.vocabularyData` is declared `transient` *and* `@DBRef @CascadeSave @CascadeDelete`, and it is stored
(the adventure document has a `vocabularyData` DBRef). The builder makes the declaration say what happens (drop
`transient`, or document why it is there) while making vocabulary saving explicit.

## Left to the builder

- Full save vs targeted sub-document update for single-location / single-item changes.
- Whether nested ids are assigned at construction or by a recursive pass.
- Whether to keep `CascadeDeleteHelper` for anything.
- Exactly which fields `AdventureSummary` carries.

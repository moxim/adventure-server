# Adventure Persistence Simplification Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An adventure document holds its own locations, containers and items, and is saved and deleted by a few explicit methods instead of the reflective cascade machinery.

**Architecture:** First make saving and deleting explicit and route every view through one save, with the collections unchanged (Tasks 1–2). Then build the function that puts owned documents into their adventure, tested on a recorded export of the old form (Task 3). Then switch the model, the startup migration and export format 3 together (Task 4). Listings read a small `AdventureSummary` (Task 5).

**Tech Stack:** Java 25, Spring Boot 4.1, Spring Data MongoDB 5.1, Vaadin 25, JUnit 5 + AssertJ + Mockito, embedded MongoDB 7.1 (flapdoodle), Maven.

**Spec:** `docs/superpowers/specs/2026-12-14-adventure-persistence-simplification-design.md`, delivery steps 2–4. Step 1 (one-way mappers) is done.

All paths are relative to `server/` unless they start with `../`. `…/` in a main path means `src/main/java/com/pdg/adventure/`, in a test path `src/test/java/com/pdg/adventure/`.

## Before you start: two things for the owner

1. **Task 4 converts the dev database for good.** The first start of the app with Task 4's code moves every location, container and item into its adventure. Older branches, `main` included, can no longer read that database. Back it up before that start; run this in `server/`:

   ```bash
   P=src/main/resources/application.properties
   docker exec mongodb mongodump --quiet --authenticationDatabase admin --db adventures --archive \
     -u "$(grep '^spring.mongodb.username=' $P | cut -d= -f2-)" \
     -p "$(grep '^spring.mongodb.password=' $P | cut -d= -f2-)" > ~/adventures-before-embedding.archive
   ls -l ~/adventures-before-embedding.archive   # must not be empty
   ```

   To go back to it (this replaces the collections in the dev database by the saved ones):

   ```bash
   docker exec -i mongodb mongorestore --drop --authenticationDatabase admin --archive \
     -u "$(grep '^spring.mongodb.username=' $P | cut -d= -f2-)" \
     -p "$(grep '^spring.mongodb.password=' $P | cut -d= -f2-)" < ~/adventures-before-embedding.archive
   ```

2. **Decided by the owner (2026-12-16):** deleting an adventure also deletes its saved games. This goes beyond the spec ("keep current behaviour") and settles the point in `open-minors.md`. It is part of Task 1. The two leftovers in the dev database are the owner's to remove.

## Global Constraints

- Branch `refactor/adventure-persistence` from the head of `refactor/run-context`. The user commits; tasks end at **checkpoints**: stop, report the pass count, propose the commit message.
- Maven: `JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn test` in `server/`; wait for the editor's `mvn compile` hook first. After deleting classes use `mvn clean test`. Logs go to `.superpowers/logs/`.
- Keep `@DBRef` for vocabulary, words and synonyms, pictures, sounds and their binary content. No word, picture or sound moves.
- Every existing id is kept. `*Data` equality is by id only, so migration tests compare **field by field**, never with `isEqualTo` on whole adventures.
- "Losing or duplicating any location, container or item in the migration" is the failure to avoid. Existing export files (formats 1 and 2) must still import.
- Never write to the dev database and never stop the owner's processes. Verify on the throwaway database `adventures_e2e` and drop it afterwards. Do not copy credentials into files.
- No `@SpringBootTest` runs in the default suite: a removed bean needs an app-start check (Tasks 2 and 4).
- Add `// TODO: Review needed — [reason]` where ambiguity is met.

## Builder's calls (left open by the spec)

- **Full save everywhere**, no targeted `$set`: the largest adventure is about 25 KB.
- **Ids at construction.** `BasicData` already assigns one, so the recursive id pass goes away with the listener.
- **No type aliases** for `LocationData`, `ItemData` and `ItemContainerData`. Spring Data writes the full class name only where a list entry is an `ItemContainerData`; that is enough to tell the two item classes apart.
- **`LocationProvider`, `DataManager`, `AdventureService.findLocationById` and most of `ItemService` are deleted, not ported.** They have no production caller (checked 2026-12-16), although the spec still assumed one for `LocationProvider`.
- **A document that is referenced twice, or containers nested more than 30 deep, cannot be embedded** and is treated like a dangling reference. Otherwise a crafted import file could expand without limit, and MongoDB refuses documents nested deeper than 100 levels. No real adventure comes near either (no document is referenced twice in the dev data).
- **`createdAt` / `updatedAt` of locations and items are no longer stamped.** Auditing reaches the adventure document only. Nothing reads these fields.

## Review Focus

1. **A migration cut off between writing the adventure and deleting the old documents** must finish on the next start, without loss and without doubling → Task 4 test `aMigrationThatWasCutOff_finishesOnTheNextRun`.
2. **One damaged adventure** must not stop the app, the other adventures or the list → Task 4 tests `aDanglingReference_leavesThatAdventureUntouchedAndConvertsTheOthers`, `anAdventureThatCouldNotBeConverted_isNotExported`; Task 5 test `summariesIncludeAnAdventureThatWasNotConverted`.
3. **Ticking and unticking "Can hold things" on an item inside a holder** keeps the item, its place and its class → Task 4 test `changingAnItemsForm_keepsItInItsPlaceBothWays`.
4. **A crafted import file** (a container that holds itself, the same item referenced twice, a reference into another database) is refused and leaves nothing behind → Task 3 test `refusesADocumentReferencedTwice`; Task 4 tests `aVersionTwoFileWithAContainerInsideItself_isRejected`, `aVersionTwoReferenceThatNamesAnotherDatabase_isRejected`.
5. **A word the author just created** (`~` for an order, a noun in the vocabulary editor) is still there after a reload → Task 1 test `aReloadedAdventure_hasEveryWordItsTextsReferTo`; Task 2 test `savingAnOrderWithTheNewWildcard_savesAVocabularyThatHoldsIt`.

---

### Task 1: Explicit saving of words, explicit deleting

**Files:**
- Create: `…/server/storage/mongo/LazyReferences.java`
- Modify: `…/server/storage/service/AdventureService.java`, `PictureService.java`, `SoundService.java`; `…/model/AdventureData.java`, `VocabularyData.java`, `PictureData.java`, `SoundData.java`, `…/model/basic/BasicDescriptionData.java`
- Test: `…/server/storage/AdventureServiceTest.java`, `AdventureDeleteCascadeTest.java` (rename to `AdventureDeleteTest`), create `…/server/storage/AdventureSaveTest.java` (`@DataMongoTest`), `…/server/storage/service/PictureServiceMongoTest.java`, `SoundServiceMongoTest.java`, `PictureServiceTest.java`, `SoundServiceTest.java`, `…/server/testhelper/TestSupporter.java`
- Test, affected by the missing cascades: the classes found by `grep -rlE "mongoTemplate\.save\(|CascadeDeleteHelper" src/test/java`. Expect 15 to 19.

**Interfaces:**
- Produces: `AdventureService(LocationRepository, AdventureRepository, WordRepository, VocabularyRepository, PictureService, SoundService, SavedGameRepository, CascadeDeleteHelper, BuilderVersion)`; `SavedGameRepository.deleteByAdventureId(String)`.
- Produces: `public final class LazyReferences { public static String idOf(Object aReferencedDocument) }` — the id behind a lazy `@DBRef` through `LazyLoadingProxy.toDBRef()`, without loading the document; `getId()` of any other `Ided` or content object; null for null.
- Produces (test): `TestSupporter.save(MongoTemplate, AdventureData)` stores words, vocabulary, picture and sound documents with their content, then the adventure. Every Mongo test that calls `mongoTemplate.save(adventure)` uses it from now on.
- Produces (test): `TestSupporter.adventureService(...)` builds an `AdventureService` by hand from the autowired repositories, with `new PictureService(...)`, `new SoundService(...)` and `BuilderVersion.of("1.2.3")`, as the exporter tests build their exporter. Its parameters follow the constructor through Tasks 2 and 4.
- Produces (test): `TestSupporter.wordsOutsideVocabulary(AdventureData)` → `List<Word>`: each `Word` in a description or command description of the adventure (locations, items at any depth, exits, commands, orders, workflow tables) whose id is not among the vocabulary's words.

- [ ] **Step 1: Write the failing tests.**
  - `AdventureSaveTest`: `aReloadedAdventure_hasEveryWordItsTextsReferTo` — new adventure, words created through the vocabulary and used as an item's noun and adjective, a location's noun and a command's verb, plus a synonym; after `adventureService.saveAdventureData` and `findAdventureById`, each of them has its text and the synonym points at its root.
  - `AdventureServiceTest`: `saveAdventureData_savesWordsThenVocabularyThenAdventure` with Mockito `InOrder`.
  - `AdventureDeleteTest`: keep today's assertions through `adventureService.deleteAdventure`, and add `deletingAnAdventure_leavesAnotherAdventureComplete`, `deletingAnAdventure_removesPicturesSoundsAndTheirBytes`, `deletingAnAdventure_deletesItsSavedGamesOnly`.
  - `PictureServiceMongoTest` / `SoundServiceMongoTest`: `delete_removesTheBytesOfAReloadedPicture` (and sound): count 0 in `picturecontent` / `soundcontent`.
- [ ] **Step 2: Run** `mvn -q test -Dtest='AdventureSaveTest,AdventureServiceTest,AdventureDeleteTest,PictureServiceMongoTest,SoundServiceMongoTest'` → the new order test fails (nothing calls `wordRepository`); the constructor change fails to compile until Step 3.
- [ ] **Step 3: Make saving explicit.** `saveAdventureData`: stamp the builder version, `wordRepository.saveAll(words)`, `vocabularyRepository.save(vocabulary)`, `adventureRepository.save(adventure)`; skip the first two when the vocabulary is null. Delete the empty `preProcess`, `saveVocabularyData` and `saveWordData`. Remove `@CascadeSave` from `vocabularyData`, `VocabularyData.words`, and `BasicDescriptionData.noun` / `adjective`. Drop `transient` from `vocabularyData`: Spring Data ignores the keyword and stores the field anyway.
- [ ] **Step 4: Make deleting explicit.** `deleteAdventure` in this order: `pictureService.delete(id)` for every key of `pictureData`, `soundService.delete(id)` for every key of `soundData`, the vocabulary's words, the vocabulary, the location tree and the pocket (still `cascadeDeleteHelper.cascadeDelete(adventure)`), its saved games, the adventure. Add the CHANGELOG line under Fixed. `PictureService.delete` / `SoundService.delete` delete the content by `LazyReferences.idOf(...)` and lose their `CascadeDeleteHelper`. Remove `@CascadeDelete` from the picture, sound, vocabulary and word fields. Afterwards the two annotations remain only on `playerPocket`, `locationData`, `itemContainerData` and `items`.
- [ ] **Step 5: Adapt the Mongo tests.** Those that stored words through the cascade save with `TestSupporter.save` (or save the words first). `AdventureDuplicatorTest` deletes the copy through `AdventureService.deleteAdventure` instead of `cascadeDeleteHelper`: the helper no longer removes the copy's words. Its expectations stay as they are.
- [ ] **Step 6: Run the full suite** → PASS.
- [ ] **Step 7: App start** on `adventures_e2e`, as in Task 2 Step 7: three beans have new constructors.
- [ ] **Checkpoint.** Proposed: `refactor: save words and delete an adventure's parts explicitly`.

### Task 2: Every view saves through the adventure

**Files:**
- Modify: `…/view/command/AbstractCommandEditorView.java:251-268`, `AbstractCommandsMenuView.java:217-221`, `…/view/direction/DirectionsMenuView.java:190`, `DirectionEditorView.java:243`, `…/view/item/AbstractItemEditorView.java:340-354`, `…/view/location/LocationMapSaver.java`, `PlaceLocationDialog.java`, `ConnectLocationsDialog.java`, `RemoveLocationDialog.java`, `ReplaceLocationDialog.java`; the constructors of all views that take `ItemService` (`grep -rl ItemService src/main/java`)
- Modify: `…/server/storage/service/AdventureService.java`
- Delete: `…/server/storage/service/ItemService.java`, `…/server/storage/repository/ItemRepository.java`, `…/server/storage/DataManager.java`, `…/view/location/LocationProvider.java`, tests `ItemServiceTest`, `LocationProviderTest`
- Test: the view tests that verify `saveLocationData` or use `ItemService` (`grep -rlE "saveLocationData|ItemService" src/test/java`), `…/view/command/OrderViewsTest.java`, `…/server/storage/HoldingItemStorageTest.java`

**Interfaces:**
- Produces: `LocationMapSaver.saveAdventure(AdventureService, AdventureData)` is the only save method there; `saveAll` is gone.
- Produces: `AdventureService.removeSupersededItem(ItemData)` — today's `ItemService.removeSupersededDocument`, moved. Temporary: Task 4 removes it.
- Produces: `AdventureService(LocationRepository, AdventureRepository, WordRepository, VocabularyRepository, PictureService, SoundService, SavedGameRepository, CascadeDeleteHelper, MongoOperations, BuilderVersion)`; the `MongoOperations` is for that method only.
- Removes from `AdventureService`: `saveLocationData`, `findLocationById`, `getLocations`, `getCountOfLocations`. `deleteLocation` stays until Task 4, so that no orphans collect in the dev database in between.

- [ ] **Step 1: Confirm with `analyze_calls`** that `DataManager`, `LocationProvider`, `findLocationById`, `getLocations`, `getCountOfLocations` and every `ItemService` method except `saveItem` / `removeSupersededDocument` have no production caller. A caller that turns up is ported, not deleted.
- [ ] **Step 2: Change the tests first.** Where a view test verifies `saveLocationData(location)` or `saveItem(item)`, it now expects `verify(adventureService).saveAdventureData(adventure)` and checks that the changed location or item is the one inside that adventure. Add to `OrderViewsTest`: `savingAnOrderWithTheNewWildcard_savesAVocabularyThatHoldsIt` (capture the saved adventure; `findWord("~")` present, `TestSupporter.wordsOutsideVocabulary` empty). Add the same emptiness check to one saving test each of `ItemEditorViewTest` and `PlaceLocationDialogTest`.
- [ ] **Step 3: Run those tests** → they fail on the old calls.
- [ ] **Step 4: Change the views.** In `AbstractCommandEditorView.validateSave` the up to three saves become one: call `storeNewVariablesOf(commandData)`, then `saveAdventureData(adventureData)`; the field `wildcardIsNew` goes. In `AbstractItemEditorView.validateSave` the item goes into its parent first, then the adventure is saved once, then `removeSupersededItem`. The "Could not save all changes" notice of `saveAll` goes with it; a failed map save now shows "Could not save the world map (<message>). Reload the map to see what was stored."
- [ ] **Step 5: Delete** the classes and methods listed above, and fix the view constructors.
- [ ] **Step 6: Run** `mvn clean test` → PASS.
- [ ] **Step 7: App start.** Port 8080 free? Then `mvn spring-boot:run -Dspring-boot.run.arguments=--spring.mongodb.database=adventures_e2e` → "Started AdventureBuilderServer". Stop this process, drop `adventures_e2e`.
- [ ] **Checkpoint.** Ask for a short Safari check: save a command, an exit, an item and a world map change. Proposed: `refactor: views save locations and items through the adventure`.

### Task 3: Putting owned documents into their adventure

**Files:**
- Create: `…/server/storage/service/OwnedDocuments.java`, `…/server/storage/service/EmbeddingException.java`
- Create (test): `…/server/testhelper/StoredAdventures.java`, `src/test/resources/storage/adventure-format-2.json`
- Modify: `…/server/storage/service/AdventureDocumentGraph.java` (`copyWithNewIds`)
- Test: `…/server/storage/service/OwnedDocumentsTest.java`

**Interfaces:**
- Produces (package-private, raw BSON only, no Spring):

  ```java
  final class OwnedDocuments {
      static final Set<String> COLLECTIONS = Set.of("locations", "containers", "items");
      static final int MAX_CONTAINER_DEPTH = 30;
      /** One embedded location, container or item, and the collection it was stored in before. */
      record Owned(String collection, Document document) { }
      /** True if any reference to one of COLLECTIONS is left anywhere in the adventure. */
      static boolean hasReferences(Document anAdventure);
      /** A copy of the adventure with each such reference replaced by its document, recursively. The argument stays as it is. */
      static Document embed(Document anAdventure, Function<DBRef, Document> aLookup);
      /** Every embedded location, container and item at any depth. */
      static List<Owned> embeddedIn(Document anAdventure);
  }
  class EmbeddingException extends RuntimeException   // message names the "collection/id" that caused it
  ```
- `embed` accepts both forms of a reference: `com.mongodb.DBRef` (from the database) and a `Document` with `$ref` / `$id` (from a file). It throws `EmbeddingException` when the lookup returns null, when a document is referenced a second time (this also catches cycles), and beyond `MAX_CONTAINER_DEPTH`.
- `embeddedIn` finds them **by position**: `locationData` values, each one's `itemContainerData`, `playerPocket`, and `items` recursively. Do not look for `_class`: Spring Data leaves it out where the class equals the declared one. An entry of `items` belongs to `containers` if its `_class` is `com.pdg.adventure.model.ItemContainerData`, else to `items`. Null entries and values of another type are skipped.
- Produces (test): `StoredAdventures.nested()` → `AdventureData` with fixed ids; `StoredAdventures.formatTwoFile()` → the recorded bytes; `StoredAdventures.formatTwoDocuments()` → its `documents` map (collection → list of documents); `StoredAdventures.insertFormatTwo(MongoTemplate)`.

- [ ] **Step 1: Record the old form before anything changes it.** Write `StoredAdventures.nested()` with fixed ids: locations `loc-cellar` (start; picture, exit to `loc-attic`, a command with an action on `item-coin`) and `loc-attic` (container `box-attic`, empty); in `loc-cellar`'s container `box-cellar`: `item-lamp` and the holder `item-chest`, which holds the holder `item-bag`, which holds `item-coin`; pocket `box-pocket` with `item-key`; one picture, one sound, words with a synonym, all used in descriptions. Save it with `TestSupporter.save`, export it with today's `AdventureExporter` from a temporary test, write the bytes to `src/test/resources/storage/adventure-format-2.json`, and remove the temporary test. Check the file: `formatVersion` 2, two `locations`, five `containers`, three `items`.
- [ ] **Step 2: Write the failing tests** in `OwnedDocumentsTest` on `formatTwoDocuments()`:
  - `embedsEveryOwnedDocumentAtItsPlace`: `embeddedIn` of the result gives exactly `locations/loc-cellar, locations/loc-attic, containers/box-cellar, containers/box-attic, containers/box-pocket, containers/item-chest, containers/item-bag, items/item-lamp, items/item-coin, items/item-key`, and `item-coin` sits in `item-bag` in `item-chest` in `box-cellar`.
  - `keepsEveryFieldOfEveryOwnedDocument`: for each of the ten, the embedded document equals the stored one once the fields `itemContainerData` and `items` are taken out of both.
  - `keepsTheOtherReferences`: the references to words, vocabulary, pictures and sounds are the same set before and after.
  - `leavesItsArgumentUnchanged`; `embeddingAgainChangesNothing` (`hasReferences` false, result equal).
  - `refusesADanglingReference` (message contains `items/item-coin`), `refusesADocumentReferencedTwice`, `refusesContainersNestedTooDeep` (31 levels).
  - `copyWithNewIds_renewsEmbeddedIds`: the copy's `embeddedIn` ids share nothing with the original's; every `locationData` key equals its location's `_id`; `currentLocationId`, the exit's `destinationId`, `item-coin`'s `parentContainerId` and the action's item id point at the copy's ids; the ids of embedded commands stay.
- [ ] **Step 3: Run** `mvn -q test -Dtest=OwnedDocumentsTest` → compile failure.
- [ ] **Step 4: Implement** `OwnedDocuments` and `EmbeddingException`. In `copyWithNewIds`, also put the `_id` of every `embeddedIn` document of the `adventures` documents into the id map; the existing rewrite does the rest. Update its Javadoc and that of `AdventureDuplicator`.
- [ ] **Step 5: Run the full suite** → PASS. Nothing calls `embed` in production yet.
- [ ] **Checkpoint.** Proposed: `refactor: embed an adventure's locations, containers and items (not used yet)`.

### Task 4: The switch — model, migration, export format 3

One commit: the app is only consistent when all of it changes together.

**Files:**
- Create: `…/server/storage/service/OwnedDocumentsMigration.java`; test `…/server/storage/service/OwnedDocumentsMigrationTest.java`
- Modify: `…/model/AdventureData.java`, `LocationData.java`, `ItemData.java`, `ItemContainerData.java`; `…/server/storage/service/AdventureExporter.java`, `AdventureImporter.java`, `ExportFormatUpgrades.java`, `AdventureDuplicator.java`, `AdventureService.java`; `…/view/location/LocationsMenuView.java:315-322`, `…/view/item/AbstractItemEditorView.java`
- Modify comments that describe the cascade: `…/view/message/MessageEditorView.java:204`, `…/view/item/ItemViewSupporter.java:87,98`
- Delete: `…/server/storage/mongo/CascadeSaveMongoEventListener.java`, `CascadeSave.java`, `CascadeDelete.java`, `CascadeDeleteHelper.java`, `…/server/storage/repository/LocationRepository.java`, test `CascadeSaveMongoEventListenerTest`
- Test: the classes that import the cascade beans (`grep -rlE "CascadeSaveMongoEventListener|CascadeDeleteHelper" src/test/java`, 19 today), above all `AdventureDuplicatorTest`, `AdventureExporterTest`, `AdventureImporterTest`, `HoldingItemStorageTest`, `AdventureDeleteTest`

**Interfaces:**
- Consumes: `OwnedDocuments`, `EmbeddingException`, `StoredAdventures` (Task 3); `TestSupporter.save` (Task 1).
- Produces: `AdventureService(AdventureRepository, WordRepository, VocabularyRepository, PictureService, SoundService, SavedGameRepository, BuilderVersion)`; `deleteLocation` and `removeSupersededItem` are gone.
- Produces: `@Component @Order(Ordered.HIGHEST_PRECEDENCE + 10) public class OwnedDocumentsMigration implements ApplicationRunner` with `public int migrate()` (number of adventures converted). It runs after `ActionConditionAliasMigration` and before `OverlayActionSizeMigration`, whose walk over `adventures` reaches any depth.
- Produces: `AdventureExporter.FORMAT_VERSION = 3`; `AdventureImporter.ALLOWED_COLLECTIONS` without the three collections, plus `static Set<String> allowedCollections(int aFormatVersion)`, which adds `OwnedDocuments.COLLECTIONS` below version 3.

- [ ] **Step 1: Write the failing migration tests** (`@DataMongoTest`, data from `insertFormatTwo`):
  - `movesEverythingIntoTheAdventure`: after `migrate()`, read `AdventureData` through `AdventureService` and compare every id from Task 3 Step 1 field by field: location map keys and ids, container and item ids with their nesting and classes (`ItemContainerData` for the chest and the bag, `ItemData` for the coin), `currentLocationId`, `destinationId`, the action's item id, and nouns with their texts. The empty container of `loc-attic` is there and empty. `locations`, `containers` and `items` no longer exist as collections.
  - `runningAgainChangesNothing`: the second `migrate()` returns 0 and the adventure document is equal.
  - `aMigrationThatWasCutOff_finishesOnTheNextRun`: the adventure is written back, the old documents are still there; `migrate()` deletes exactly those.
  - `aDanglingReference_leavesThatAdventureUntouchedAndConvertsTheOthers`: the damaged adventure's document is unchanged, everything it still refers to stays in its collection, a second adventure is converted, and nothing is thrown.
  - `anUnreachableDocument_isLeftInItsCollection`.
- [ ] **Step 2: Write the failing export, import and duplicate tests.**
  - Exporter: `writesFormatThree` (replaces `writesFormatTwoWithAliases`, keeps its check for aliases); the collections are `adventures`, `pictures`, `picturecontent`, `vocabularies`, `words` (plus the sound collections if there are sounds); `exportRefusesAnAdventureWhoseReferencesAreBroken` deletes a word instead of the locations; `anAdventureThatCouldNotBeConverted_isNotExported` (`IllegalStateException`).
  - Importer: `importsAVersionTwoFile` on `formatTwoFile()` (nesting as in Step 1, no id shared with the file, nothing in the three old collections); `importingAVersionTwoFileTwice_givesTwoIndependentAdventures`; `importsAVersionOneFile` based on `formatTwoFile()` with version 1 and full class names; `aVersionTwoFileMissingAnItem_isRejected` ("does not contain"); `aVersionTwoFileWithAContainerInsideItself_isRejected`; `aVersionTwoReferenceThatNamesAnotherDatabase_isRejected`; `aVersionThreeFileWithALocationsCollection_isRejected` (message contains `locations`); `anEmbeddedItemWithoutAnId_isRejected` and `twoEmbeddedItemsWithTheSameId_areRejected` ("damaged"). After each rejection the counts are unchanged. Retarget the existing reference tests from `firstLocationReference` to the `vocabularyData` reference.
  - Duplicator: replace the collection counts for the three collections by `embeddedIn` on the stored documents: exactly 7 for the original (2 `locations`, 3 `containers` with the pocket, 2 `items`) and 7 for the copy, no id shared. The fixed numbers matter: these documents are written by Spring Data, not taken from the recorded file, so this also proves that `embeddedIn` finds them in the form the app writes.
  - `HoldingItemStorageTest`: keep the round trip and `changingAnItemsForm_keepsItInItsPlaceBothWays`, now on a saved adventure, with the class checked after each reload. Import `MongoTypeAliasConfig` as the app does. Drop the superseded-document test.
- [ ] **Step 3: Run the new tests** → they fail.
- [ ] **Step 4: Change the model.** Remove `@DBRef`, `@CascadeSave`, `@CascadeDelete` from `playerPocket`, `locationData`, `itemContainerData`, `items`; remove `@Document` from the three classes and `@CompoundIndex` from `ItemData`; correct the Javadoc of `ItemContainerData`.
- [ ] **Step 5: Write the migration.** Per adventure with `hasReferences`: `embed` with a lookup in the database, then `replaceOne`. On a `RuntimeException`, log an error with the adventure's id and title and go on. Then delete from the three collections every document that is embedded in some adventure under the same collection and id, except those that an unconverted adventure still reaches (`AdventureDocumentGraph.collectReachableDocuments`). Log the collection and id of any other document left, and leave it. Drop a collection that is empty now. Add `// TODO: Review needed — an adventure that could not be converted still opens through its old references, and is converted by its next save; that save drops a dangling entry and stores an item referenced twice as two`. Pin that claim with a test: `anAdventureWithAnItemReferencedTwice_staysAsItIsAndStillOpens`.
- [ ] **Step 6: Export and import.**
  - `ExportFormatUpgrades` gets the step 2 → 3: `embed` on the one adventure with a lookup **in the file only**, then remove the three collections from the map. Documents no adventure reaches are dropped with a log line.
  - Order in `importAdventure`: header, `readDocuments` with `allowedCollections(version)`, `checkShape` with the same set, dangling check, upgrade, dangling check again, embedded id check (string, not blank, unique, `locationData` key equals `_id`), copy, insert. `checkShape` has to come before the upgrade now, because the upgrade uses references up. `EmbeddingException` becomes an `AdventureImportException` ("The file contains locations or items that cannot be put together: …").
  - `verifyReadable` loses the lazy-pocket line. The exporter refuses when the reached documents include one of the three collections.
- [ ] **Step 7: Remove the machinery** listed under Delete, the location-tree part of `deleteAdventure`, `deleteLocation` and `removeSupersededItem` with their callers (`LocationsMenuView` already removes the map entry and saves).
- [ ] **Step 8: Run** `mvn clean test` → PASS. `grep -rnE "Cascade(Save|Delete)|LocationRepository|ItemRepository|removeSuperseded" src` → no hits.
- [ ] **Step 9: Migrate a copy of the real data.** With port 8080 free: copy each dev collection into `adventures_e2e` in `mongosh` (`db.getCollectionNames().forEach(c => db[c].aggregate([{$out: {db: "adventures_e2e", coll: c}}]))`; it only reads the dev database). Start the app on `adventures_e2e` and wait for the migration's log line and "Started AdventureBuilderServer". Compare with a read-only script: for every location, container and item in `adventures` (dev), the embedded document in `adventures_e2e` is equal once `itemContainerData` and `items` are taken out of both. Expected: 5 adventures converted, every owned document found exactly once (87 on 2026-12-16: 30 locations, 36 containers, 21 items), 0 differences, the three collections gone. Restart once: 0 converted. Stop the process, drop `adventures_e2e`.
- [ ] **Checkpoint.** Remind the owner of the backup above **before** they start the app. Ask for a Safari check: open each adventure, run one, edit an item inside a holder, delete a location, duplicate, export, import an old export file, delete the copy, load a saved game made before the switch. Proposed: `refactor: store locations, containers and items inside their adventure`.

### Task 5: `AdventureSummary` for the lists

**Files:**
- Create: `…/model/AdventureSummary.java`
- Modify: `…/server/storage/repository/AdventureRepository.java`, `…/server/storage/service/AdventureService.java`, `…/server/security/service/AdventureAccessService.java`, `…/view/adventure/AdventuresMenuView.java`, `…/view/admin/AdventureAssignmentView.java`, `…/view/player/PlayerLibraryView.java`, `…/view/support/ViewSupporter.java:131`
- Test: `…/server/storage/AdventureSummaryTest.java` (`@DataMongoTest`), `AdventureServiceTest`, `AdventureAccessServiceDuplicateTest`, `AdventureAccessServiceTransferTest`, `AdventuresMenuViewTest`, `AdventureAssignmentViewTest`, `PlayerLibraryViewTest`

**Interfaces:**
- Produces: `public record AdventureSummary(String id, String title, String notes, boolean startable)`; `startable` means what `AdventureData.hasStartLocation()` means.
- Produces: `AdventureService.getAdventureSummaries()`, `getAdventureSummaries(Collection<String> someIds)` → `List<AdventureSummary>`; they replace `getAdventures` and `getAdventuresByIds`.
- Changes: `AdventureAccessService.getAdventuresForUser(UserData)` → `List<AdventureSummary>`; `duplicateAdventure(...)` → `AdventureSummary`; `ImportedAdventure(AdventureSummary adventure, boolean builderVersionDiffers)`.
- Changes: `ViewSupporter.enableIfStartable(Button, boolean isStartable, String)` next to the `AdventureData` version, which delegates to it.

- [ ] **Step 1: Write the failing tests.** `AdventureSummaryTest`: `carriesIdTitleNotesAndStartable`; `startableMatchesHasStartLocation` for a set start location, an empty one, a missing field and an id that is not among the locations; `summariesOfSomeIds_giveOnlyThose`; `anEmptyIdList_givesNone`; `summariesIncludeAnAdventureThatWasNotConverted` (`insertFormatTwo`, no migration). The view tests feed summaries; keep their checks that Run is disabled without a start location and that a duplicated or imported adventure appears in the grid.
- [ ] **Step 2: Run them** → compile failure.
- [ ] **Step 3: Implement** with two `@Aggregation` queries on `AdventureRepository` (all; `$match` on `_id: {$in: ?0}`) that share one `$project` stage as a constant. The database computes `startable`, so no location is sent over: `{$in: ["$currentLocationId", {$map: {input: {$objectToArray: {$ifNull: ["$locationData", {}]}}, in: "$$this.k"}}]}`. Change the three views to `Grid<AdventureSummary>`; the actions already work by id.
- [ ] **Step 4: Run the full suite** → PASS. `grep -rnE "getAdventures\(\)|getAdventuresByIds" src` → no hits.
- [ ] **Checkpoint.** Proposed: `refactor: list adventures as summaries instead of loading them whole`.

### Task 6: Documentation

**Files:**
- Modify: `docs/specs/03-domain-model.md`, `05-persistence-and-mappers.md`, `02-functional-requirements.md` (duplicate, export, delete), `06-security-and-access-control.md` (`deleteAdventure`, listing), `09-rebuild-blueprint.md`, `00-index.md`, `CHANGELOG.md`, `docs/superpowers/open-minors.md`
- Modify outside git, after a backup to `.superpowers/logs/agents-backup/`: `../AGENTS-architecture.md`, `../AGENTS-conventions.md`, `../AGENTS-overview.md`, `../AGENTS-testing.md`, `../AGENTS-verification.md` (collections, how to look up a location or item in `mongosh`)

- [ ] **Step 1: Update the specs and AGENTS files.** Collections (seven for an adventure, plus `savedgames`); the embedded aggregate; explicit save and delete in order; the migrations in start order; format 3 and the upgrade chain; what the importer checks and in which order; `AdventureSummary`; the new rule "a word a text refers to must be in the adventure's vocabulary, because only the vocabulary's words are saved".
- [ ] **Step 2: CHANGELOG, under Changed.** Locations, containers and items are stored inside their adventure, existing data is converted once at startup, and an older builder can no longer read that database. Adventure files are written in format 3; formats 1 and 2 still import; an older builder cannot import format 3. The adventure lists no longer load every adventure in full.
- [ ] **Step 3: Check** `grep -rniE "cascade(save|delete| save| delete)|LocationRepository|ItemRepository|ItemService" docs/specs ../AGENTS*.md` → only deliberate mentions of the history.
- [ ] **Step 4: Run the full suite** once more → PASS.
- [ ] **Checkpoint.** Proposed: `docs: adventure stored as one document`. Then the final whole-branch review.

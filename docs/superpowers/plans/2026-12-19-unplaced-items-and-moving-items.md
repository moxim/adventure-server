# Unplaced Items and Moving Items Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An author can create items that are nowhere at the start, for a Create action to bring into play, and can move any item to another place in the editor.

**Architecture:** The adventure gets an embedded list `unplacedItems`, which every walk over items includes and no destination picker offers. Item routes lose their `:locationId`, so an item is found wherever it is. A plain class `ItemPlacement` holds the rules about places and moves; the views only call it.

**Tech Stack:** Java 25, Spring Boot 4.1, Spring Data MongoDB, Vaadin 25.3 (Flow), JUnit 5 + AssertJ + Mockito, Vaadin browserless tests, Maven.

**Spec:** `docs/superpowers/specs/2026-12-19-unplaced-items-and-moving-items-design.md`

Paths are relative to `server/`. `main/…` means `src/main/java/com/pdg/adventure/…`, `test/…` means `src/test/java/com/pdg/adventure/…`.

## Global Constraints

- Branch `fix/items`. **The user commits.** Every task ends at a checkpoint: stop, report the pass count, propose the commit message.
- `export JAVA_HOME=/opt/homebrew/opt/openjdk@25`. One test class: `mvn test -Dtest=Name`. Wait for the `mvn compile` hook to finish first.
- **Full suite** = compile once, then two halves at the same time (they only read `target/classes`):
  ```bash
  mvn -q test-compile && {
    mvn surefire:test -Dsurefire.tempDir=surefire-view -Dtest='com/pdg/adventure/view/**' > .superpowers/logs/view.log 2>&1 & A=$!
    mvn surefire:test -Dsurefire.tempDir=surefire-rest -Dtest='!com/pdg/adventure/view/**' > .superpowers/logs/rest.log 2>&1 & B=$!
    wait $A; echo "view $?"; wait $B; echo "rest $?"; }
  grep -h "Tests run:.*Fail" .superpowers/logs/view.log .superpowers/logs/rest.log | grep -v "Time elapsed"
  ```
  Keep the two `tempDir`s: with a shared one, both runs silently execute the same half. Baseline (2026-12-19): 1600 + 1329 = 2929 tests, 0 failures, about 35 s. Report both numbers. After deleting classes run `mvn clean` first.
- No startup migration. An adventure stored without `unplacedItems` reads as an empty list.
- The id of the `unplacedItems` list never appears in a URL or an action, and its `maxSize` is never checked.
- Exact texts: `Not placed`, `your pocket`, `Starts in`, `Create in`, `Move to…`.
- Test data comes from `TestSupporter`. Assert with AssertJ. `*Data` equality compares ids only.
- Add `// TODO: Review needed — [reason]` where ambiguity is met.
- Never touch the owner's dev databases or processes.

## Review Focus

1. **A move whose save fails** must leave the item where it was, in the same position, still worn → Task 6 `undo_putsEverythingBack`, Task 9 `aFailedSave_putsTheItemBack`.
2. **A bookmarked or stale `in=` naming something that no longer holds things** must not create the item elsewhere unnoticed → Task 7 `newItem_inAnUnknownContainer_forwardsToAllItems`.
3. **A word, message or location used only by an unplaced item** must not be deletable → Task 3.
4. **The player types `take ghost` or a condition asks for the ghost before it exists** → no crash, the usual refusal → Task 4 `anItemThatIsNotPlaced_isNeitherHereNorCarried`.
5. **A copied adventure's Create action** must bring up the copy's ghost, not the original's → Task 2 `duplicate_renewsTheIdsOfUnplacedItems`.

## File Structure

| File | Responsibility |
|------|----------------|
| `main/model/AdventureData.java` | + `unplacedItems` |
| `main/model/ItemContainerData.java` | + `MAX_DEPTH = 30` (moved from `OwnedDocuments`, which is package-private) |
| `main/view/item/ItemPlacement.java` (new) | Places, their labels, why a move is refused, the move and its undo |
| `main/view/item/MoveItemDialog.java` (new) | The *Move to…* dialog |
| `main/view/item/ItemRow.java` (new) | A row of All Items; replaces `ItemLocationPair` and `ItemLocationPairAdapter` |
| `main/view/item/ItemEditorView.java` | The only item editor; `AbstractItemEditorView` is merged into it, `HeldItemEditorView` deleted |

---

### Task 1: How many things a location holds

Added by the user on 2026-12-19. Independent of the other tasks.

**Files:**
- Modify: `main/model/LocationData.java`, `main/server/mapper/LocationMapper.java`, `main/view/location/{LocationViewModel,LocationEditorView}.java`
- Docs: handbook chapter 5 (field table), specs 03 and 07, `CHANGELOG.md`
- Test: create `test/server/storage/LocationMaxItemsStorageTest.java` (embedded MongoDB, set up like `HoldingItemStorageTest`); modify `LocationMapperTest`, `LocationEditorViewBrowserlessTest`

**Interfaces:**
- Produces: `int LocationData.getMaxItems()`, default `LocationData.DEFAULT_MAX_ITEMS` = 99. It is the location's limit; the `maxSize` of its container data (10 in every stored location, never editable) no longer counts.

- [ ] **Step 1: Write the failing tests**
  - `LocationMaxItemsStorageTest.aLocationStoredWithoutALimit_holds99`: `$unset` the field on the raw document, load. `aChosenLimit_isKept`: 10 stays 10.
  - `LocationMapperTest.theLocationsLimit_isThatOfItsContainerInTheRun`: container data with `maxSize` 10 and a location with `maxItems` 12 give a container with `getMaxSize()` 12.
  - `LocationEditorViewBrowserlessTest`, field `Maximum number of things`: a new location shows 99; a changed value is saved; empty or 0 disables Save, with the texts of the item editor.
- [ ] **Step 2: Run the three classes.** Expected: compile error on `getMaxItems`, then FAIL.
- [ ] **Step 3: Implement.** The field stands in the row of Lighting, after it.
- [ ] **Step 4: Run again**, expected PASS. Docs and changelog.
- [ ] **Step 5: Full suite, then checkpoint.** Message: `feat: an author can set how many things a location holds`

### Task 2: Store items that are not placed

**Files:**
- Modify: `main/model/AdventureData.java`, `main/model/ItemContainerData.java`, `main/server/storage/service/{OwnedDocuments,AdventureExporter,ExportFormatUpgrades}.java`, `test/server/testhelper/TestSupporter.java`
- Test: create `test/server/storage/UnplacedItemsStorageTest.java` (embedded MongoDB, set up like `HoldingItemStorageTest`); modify `AdventureDuplicatorTest`, `AdventureImporterTest`, `AdventureExporterTest`, `ExportFormatUpgradesTest`

**Interfaces:**
- Produces: `ItemContainerData AdventureData.getUnplacedItems()`, never null; `ItemContainerData.MAX_DEPTH` (`public static final int`, 30); `TestSupporter.addUnplaced(AdventureData, ItemData)`, which adds the item to the list, sets its `parentContainerId` to the list's id and its `locationId` to null.

- [ ] **Step 1: Write the failing tests**
  - `UnplacedItemsStorageTest.savedAndLoaded_keepsTheItemsAndWhatTheyHold`: a ghost and a chest holding a coin; after save and load the list has ids `ghost, chest`, and the chest is an `ItemContainerData` holding `coin`.
  - `UnplacedItemsStorageTest.anAdventureStoredWithoutTheField_hasNone`: `$unset` `unplacedItems` on the raw document, load, `assertThat(loaded.getUnplacedItems().getItems()).isEmpty()`.
  - `AdventureDuplicatorTest.duplicate_renewsTheIdsOfUnplacedItems`: the original has an unplaced ghost and a location command with a `CreateActionData` on it. In the copy the ghost's id differs from the original's, and the action's `thingId` equals the copy's ghost id.
  - `AdventureImporterTest.exportThenImport_keepsUnplacedItems`, and `twoItemsWithTheSameId_oneNotPlaced_areRejected` (as `twoEmbeddedItemsWithTheSameId_areRejected`).
  - `AdventureImporterTest.importsAVersionThreeFile`: an exported file with `formatVersion` set to 3 and `unplacedItems` removed imports and has no unplaced items.
  - `AdventureExporterTest`: both `formatVersion` assertions expect `4`.
- [ ] **Step 2: Run them.** `mvn test -Dtest='UnplacedItemsStorageTest,AdventureDuplicatorTest,AdventureImporterTest,AdventureExporterTest,ExportFormatUpgradesTest'`. Expected: compile error on `getUnplacedItems`; once the bare field exists, the duplicate, duplicate-id and version tests still fail.
- [ ] **Step 3: Implement.** Move `OwnedDocuments.MAX_CONTAINER_DEPTH` to `ItemContainerData.MAX_DEPTH` (also in `OwnedDocumentsTest`). Field created in the constructor as `new ItemContainerData("nowhere")`; `OwnedDocuments.embeddedIn` adds the list as it does the pocket; `FORMAT_VERSION = 4` with a third step that does nothing, commented "3 → 4: items that are not placed; older files have none".
- [ ] **Step 4: Run them again.** Expected: PASS.
- [ ] **Step 5: Full suite, then checkpoint.** Message: `feat: an adventure can store items that are not placed`

### Task 3: Every walk over the items includes them

**Files:**
- Modify: `main/view/support/{ItemTree,ActionScanner}.java`, `main/view/vocabulary/WordUsageTracker.java`
- Test: `ItemTreeTest`, `WordUsageTrackerPlacesTest`, `ItemUsageTrackerPlacesTest`, `LocationUsageTrackerPlacesTest`, `MessageUsageTrackerTest`, `AdventureContentsTest`

**Interfaces:**
- Consumes: `getUnplacedItems()`, `TestSupporter.addUnplaced` (Task 2)
- Produces: `ItemTree.all(adventure)` lists locations, pocket, then unplaced items; `ActionScanner` labels them `Item '<name>' (not placed)`.

- [ ] **Step 1: Write the failing tests**
  - `ItemTreeTest.all_endsWithTheItemsThatAreNotPlaced`
  - `AdventureContentsTest.collectAllContainers_offersHoldersThatAreNotPlaced_butNotTheListItself`
  - `WordUsageTrackerPlacesTest.anUnplacedItemsCommandAndDescription_areUsages`
  - `ItemUsageTrackerPlacesTest.anUnplacedItemsCommand_isAUsage`: the source reads `Item 'ghost' (not placed)`
  - `LocationUsageTrackerPlacesTest.anUnplacedItemsCommand_isAUsage`: a Move Player action to the location
  - `MessageUsageTrackerTest.anUnplacedItemsCommand_isAUsage`
- [ ] **Step 2: Run these classes.** Expected: the new tests FAIL with empty results.
- [ ] **Step 3: Implement.** In `ActionScanner.walk`: `scanItems(adventureData.getUnplacedItems(), "not placed", …)` after the pocket. Update the "seven places" Javadoc.
- [ ] **Step 4: Run again.** Expected: PASS.
- [ ] **Step 5: Full suite, then checkpoint.** Message: `feat: usage checks and item pickers include items that are not placed`

### Task 4: They exist in a run, but nowhere

**Files:**
- Modify: `main/server/mapper/{ItemContainerMapper,AdventureMapper}.java`
- Test: create `test/server/mapper/UnplacedItemsMappingTest.java` (context set up like `HoldingMappingTest`); modify `GameStateSnapshotterTest`

**Interfaces:**
- Produces: `void ItemContainerMapper.registerUnplacedItems(ItemContainerData, RunContext)`: registers the items and what they hold in the world, but not the list as a container.

- [ ] **Step 1: Write the failing tests** in `UnplacedItemsMappingTest`
  - `anUnplacedItem_isInTheWorldWithoutAContainer`: `world.item("ghost").getParentContainer()` is null and `world.container(<list id>)` is null.
  - `whatAnUnplacedHolderHolds_isInIt`: the coin's parent container is the chest.
  - `aLocationsCommand_canNameAnUnplacedItem`: a hall command with `CreateActionData` ghost → hall maps without an exception.
  - `anUnplacedItemsOwnCommands_areMapped`
  - `anItemThatIsNotPlaced_isNeitherHereNorCarried`: the Here, Carried and Worn conditions mapped through `TestMappings.condition` fail without an exception, and an `AutoTakeAction` for its noun refuses.
- [ ] **Step 2: Run the class.** Expected: FAIL, `world.item("ghost")` is null or "Unknown item id 'ghost'".
- [ ] **Step 3: Implement.** Take the loop body of `fill` out as `private Item registerItem(ItemData, RunContext)` and use it in both. `AdventureMapper` calls `registerUnplacedItems` before `locationMapper.mapCommands` and `mapItemCommands(unplacedItems)` after the pocket's. Fix the conditions or `AutoTakeAction` only if a test shows they need it.
- [ ] **Step 4: Run again.** Expected: PASS.
- [ ] **Step 5: Pin saved games** in `GameStateSnapshotterTest`: `restore_ofASaveFromBeforeItWasCreated_takesItOutAgain` and `restore_ofASaveFromAfterItWasCreated_putsItWhereItWas`. Expected: PASS without a change; if not, stop and report.
- [ ] **Step 6: Full suite, then checkpoint.** Message: `feat: items that are not placed exist in a run without being anywhere`

### Task 5: Create ignores "Can be picked up"

**Files:**
- Modify: `main/api/Container.java`, `main/server/tangible/GenericContainer.java`, `main/server/action/CreateAction.java`
- Test: `ContainerTest`, `CreateActionTest`, create `test/server/engine/CreateGameLoopTest.java` (set up like `SpeakGameLoopTest`)

**Interfaces:**
- Produces: `ExecutionResult Container.place(Containable aThing)`: like `add`, but without asking `isContainable()`. Full (SM54), already in it (SM64) and into itself (SM65) are still refused. `add` is unchanged.

- [ ] **Step 1: Write the failing tests**
  - `ContainerTest`: `place_takesAThingThatCannotBePickedUp`, `add_stillRefusesIt`, `place_refusesWhenFull`, `place_refusesAContainerInsideItself`.
  - `CreateActionTest`: change the three existing stubs and verifications from `add` to `place`. Add, with real objects: `aStatueCreatedWhereItAlreadyIs_staysThere`, with `assertThat(garden.getContents()).containsExactly(statue)`.
  - `CreateGameLoopTest`, a ghost that cannot be picked up and is nowhere, and a command `ring bell` creating it in the room: `create_bringsItIntoTheRoom` (the room contains it, the output names it), `itsOwnCommandsRunAfterwards`, `itStillCannotBeTaken` (`take ghost` through `AutoTakeAction`; the pocket stays empty), `create_intoThePocketAndIntoAChest_works`.
- [ ] **Step 2: Run the three classes.** Expected: compile error on `place`, then FAIL.
- [ ] **Step 3: Implement.** `add` and `place` share one private method, so the other rules cannot drift apart. `CreateAction` calls `place`.
- [ ] **Step 4: Run again.** Expected: PASS.
- [ ] **Step 5: Full suite, then checkpoint.** Message: `fix: Create works for items that cannot be picked up, and no longer loses them`

### Task 6: `ItemPlacement`, the rules about places

**Files:**
- Create: `main/view/item/ItemPlacement.java`
- Test: create `test/view/item/ItemPlacementTest.java` (plain JUnit)

**Interfaces:**
- Consumes: `LocationData.getMaxItems()` (Task 1), `ItemTree.Placed(item, parent)`, `AdventureContents.containerLabel`, `ItemContainerData.MAX_DEPTH`
- Produces (package-private final class, static methods):

```java
static final String NOT_PLACED = "Not placed";
record Place(ItemContainerData container, String label) { }
static List<Place> places(AdventureData anAdventure);
static List<Place> destinations(AdventureData anAdventure, ItemTree.Placed anItem);
static String startsIn(AdventureData anAdventure, ItemContainerData aParent);
static Optional<ItemContainerData> findContainer(AdventureData anAdventure, String anId);   // never the unplaced list
static Optional<LocationData> locationOf(AdventureData anAdventure, ItemContainerData aContainer);  // at any depth
static Optional<String> reasonAgainst(AdventureData anAdventure, ItemData anItem, ItemContainerData aDestination);
static void assignTo(AdventureData anAdventure, ItemData anItem, ItemContainerData aParent);  // ids only
static Runnable move(AdventureData anAdventure, ItemTree.Placed anItem, ItemContainerData aDestination);  // answers the undo
```

- [ ] **Step 1: Write the failing tests.** Fixture: hall with a lamp and a bag (holding a coin), an empty cellar, a coat in the pocket, an unplaced ghost and an unplaced chest.
  - `places_startWithNotPlaced_thenPocket_locations_holders`: labels `Not placed`, `your pocket`, hall, cellar, `Contents of bag (<hall>)`, `Contents of chest (Not placed)`; locations and holders each sorted by label.
  - `places_withoutAPocket_leaveItOut`
  - `destinations_leaveOutWhereItIs_itself_andWhatItHolds`
  - `startsIn_ofAHeldItem_namesTheOutermostPlace`: a purse in the bag gives `Contents of bag (<hall>)` for the purse and `Contents of purse (<hall>)` for what the purse holds.
  - `move_betweenEveryKindOfPlace` (parameterised over unplaced, pocket, location, holder): the item is in exactly one list, the destination's; `parentContainerId` is that list's id; `locationId` is the location's id, or null for pocket and unplaced.
  - `move_takesTheContentsAlong`: bag to cellar; the coin keeps parent `bag` and gets `locationId` cellar.
  - `move_outOfThePocket_takesItOff`: `isWorn()` is false afterwards. `move_elsewhere_leavesWornAlone`: hall to cellar keeps it.
  - `move_ignoresCanBePickedUp`
  - `undo_putsEverythingBack`: after `move(...).run()` the item is at its old index, with its old ids, its contents' old `locationId` and its old `isWorn`.
  - `reasonAgainst_aFullContainer`: `'bag' already holds its maximum of 1 thing(s).`
  - `reasonAgainst_aFullLocation`: counts against `LocationData.getMaxItems()`, not the container data's `maxSize`; text as above with the location's name.
  - `reasonAgainst_itselfOrItsContents`: `An item cannot be moved into itself or into something it holds.`
  - `reasonAgainst_nestingTooDeep`: `Containers can be nested at most 30 deep.`; exactly 30 is allowed. A location's, the pocket's or the unplaced list counts as 1, each holder as one more.
  - `reasonAgainst_theUnplacedList_isNeverFull`: 10 items in it, still empty `Optional`.
- [ ] **Step 2: Run the class.** Expected: compile error.
- [ ] **Step 3: Implement** the signatures above. Skip null entries in item lists, as `ItemTree` does, and find a list entry by id, not by `equals` on a changed object.
- [ ] **Step 4: Run again.** Expected: PASS.
- [ ] **Step 5: Checkpoint.** Message: `feat: rules for placing and moving items`

### Task 7: Item routes without a location

One task, because the editor, contents, commands and orders link to each other.

**Files:**
- Modify: `main/view/support/{AdventureRouteResolver,RouteIds}.java`, `main/view/item/{ItemEditorView,ItemContentsMenuView,ItemsMenuView,ItemViewSupporter,ItemViewModel,AllItemsMenuView}.java`, `main/view/command/{AbstractCommandsMenuView,AbstractCommandEditorView,CommandsMenuView,CommandEditorView,OrdersMenuView,OrderEditorView}.java`
- Delete: `main/view/item/{AbstractItemEditorView,HeldItemEditorView}.java`
- Test: the classes in `test/view/item/` and `test/view/command/` that pass a `LOCATION_ID` for an item, and `AdventureRouteResolverTest`

**Interfaces:**
- Consumes: `ItemPlacement.findContainer`, `locationOf`, `startsIn`, `assignTo` (Task 6)
- Produces:
  - Routes below `author/adventures/:adventureId/`: `items/:itemId/edit`, `items/new`, `items/:itemId/contents`, `items/:itemId/commands`, `…/commands/new`, `…/commands/:commandId/edit`, `items/:itemId/orders`, `…/orders/new`, `…/orders/:commandId/edit`. Unchanged: `locations/:locationId/items` and the location's own commands.
  - `AdventureRouteResolver.resolveItem(AdventureData, BeforeEnterEvent)` and `resolveItemOrForward(AdventureData, BeforeEnterEvent)`; the latter forwards to `AllItemsMenuView`.
  - `static QueryParameters ItemEditorView.newItemIn(ItemContainerData aContainerOrNull, boolean aFromAllItems)`: `in=<id>` (left out for null) and `from=all-items`.
  - `static RouteParameters RouteIds.item(String anAdventureId, String anItemId)`, used by all item links.

- [ ] **Step 1: Change the existing tests to the new routes and add the failing ones**
  - `AdventureRouteResolverTest`: an item is found in a location, in a holder, in the pocket and unplaced; an unknown id forwards to `AllItemsMenuView` with only the adventure id.
  - `ItemEditorViewRoutingTest`: `newItem_withoutIn_isNotPlaced`, `newItem_inAHolder_isPutThere`, `newItem_inThePocket_isPutThere`, `newItem_inAnUnknownContainer_forwardsToAllItems` (also for the id of a plain item; nothing is saved), `anUnknownItem_forwardsToAllItems` (today such a link opens an empty "new item" form).
  - `ItemEditorViewBrowserlessTest`: `savingAnUnplacedItem_keepsItUnplaced`; the read-only field `Starts in` shows `Not placed`, `your pocket` and a location's name; there is no field `Location ID`.
  - `ItemEditorReturnsToOriginTest`: Back without an origin goes to the location's items, to the holder's Contents, or to All Items for a pocket and an unplaced item.
  - `CommandViewsKeepTheItemEditorsOriginTest` and `OrderViewsTest`: opening, saving and Back work for an unplaced item; a location's own commands still work.
  - `ItemContentsMenuViewTest`: Create goes to `items/new` with `in=<holder id>`; a plain item forwards to All Items.
- [ ] **Step 2: Run** `mvn test -Dtest='com/pdg/adventure/view/item/**,com/pdg/adventure/view/command/**,AdventureRouteResolverTest'`. Expected: compile errors, then FAIL.
- [ ] **Step 3: Resolver and route helper.** Look up through `ItemTree.all`.
- [ ] **Step 4: Item editor.** Merge `AbstractItemEditorView` into `ItemEditorView` (`@Route` edit, `@RouteAlias` new; no subclass is left, so the inherited-alias problem is gone). `store` uses `ItemPlacement.assignTo` and no longer puts the location back into the adventure. `ItemViewModel.locationId` becomes `startsIn`.
- [ ] **Step 5: Contents and lists.** `ItemContentsMenuView` overrides how the listed container is found, without resolving a location; `ItemsMenuView` creates with `in=<location's container id>`; `ItemViewSupporter` loses its `LocationData` parameter; `AllItemsMenuView` uses the new links.
- [ ] **Step 6: Command and order views.** With an item in the route, resolve only adventure and item, and leave `locationData` null. `backTarget` must not answer null then.
- [ ] **Step 7: Run again.** Expected: PASS. `grep -rn "locations/:locationId/items/:itemId" src/main` finds nothing.
- [ ] **Step 8: `mvn clean`, full suite, then checkpoint.** Message: `refactor: item, command and order links no longer contain the location`

### Task 8: All Items shows and creates items everywhere

**Files:**
- Create: `main/view/item/ItemRow.java`
- Modify: `main/view/item/AllItemsMenuView.java`, `main/view/support/AdventureContents.java` (remove `getItemLocationPairs`)
- Delete: `main/view/item/{ItemLocationPair,ItemLocationPairAdapter}.java`
- Test: `AllItemsMenuViewTest`, `AllItemsMenuViewRoutingTest`, `ItemEditorReturnsToOriginTest`

**Interfaces:**
- Consumes: `ItemPlacement.places`, `startsIn`; `ItemEditorView.newItemIn` (Task 7); `ItemTree.all`
- Produces: `ItemRow(ItemTree.Placed aPlaced, String aStartsIn) implements Describable`, with `getPlaced()`, `getStartsIn()` and the adapter's other columns.

- [ ] **Step 1: Write the failing tests** in `AllItemsMenuViewTest`
  - `listsItemsWhereverTheyStart`: the column *Starts in* reads `Not placed`, `your pocket`, a location and `Contents of bag (<hall>)`; "Total Items" counts all of them.
  - `createIn_startsWithNotPlaced_andCreateIsEnabled`; `createIn_offersEveryPlace`
  - `create_passesTheChosenPlace`: no `in` for Not placed, otherwise the container's id
  - `search_findsTheStartingPlace`: `not placed` leaves only the ghost
  - `deletingAnUnplacedItem_removesItFromTheList`; `deletingAPocketItem_works`
  - `anItemNamedByACreateAction_cannotBeDeleted`
- [ ] **Step 2: Run the three classes.** Expected: FAIL.
- [ ] **Step 3: Implement.** The combo box is labelled `Create in` and cannot be cleared to nothing: a cleared value goes back to Not placed. After a refresh it keeps the chosen place if that still exists.
- [ ] **Step 4: Run again.** Expected: PASS.
- [ ] **Step 5: `mvn clean`, full suite, then checkpoint.** Message: `feat: All Items lists and creates items in the pocket and not placed`

### Task 9: *Move to…*

**Files:**
- Create: `main/view/item/MoveItemDialog.java`
- Modify: `main/view/item/{AllItemsMenuView,ItemViewSupporter}.java`
- Test: create `test/view/item/MoveItemDialogTest.java` (browserless); modify `AllItemsMenuViewTest`, `ItemViewSupporterTest`, `ItemContentsMenuViewTest`

**Interfaces:**
- Consumes: `ItemPlacement.destinations`, `reasonAgainst`, `move` (Task 6); `UserDialogs.showError`
- Produces: `MoveItemDialog(AdventureData anAdventure, ItemTree.Placed anItem, Runnable aSave, Runnable anAfterMove)`; package-private `openMoveDialog(...)` in both callers, as a context-menu click cannot be driven in tests.

- [ ] **Step 1: Write the failing tests** in `MoveItemDialogTest`
  - `theHeaderNamesTheItem_andTheTextCountsWhatItHolds`: `Move 'bag' to…` and `It holds 1 thing(s), which move with it.`; no such text for an item that holds nothing
  - `move_isDisabledUntilADestinationIsChosen`
  - `move_movesSavesClosesAndRefreshes`: save and refresh each run once, in that order
  - `aRefusedDestination_saysWhyInTheDialog_andSavesNothing`: the combo box is invalid with the text of `reasonAgainst`, and the dialog stays open
  - `aFailedSave_putsTheItemBack`: save throws `IllegalStateException("no database")`; the item is back, the dialog stays open, the notification reads `Could not move the item: no database`
  - `cancel_changesNothing`
- [ ] **Step 2: Write the failing list tests.** Moving out of a location's items and out of Contents removes the row. In All Items the row stays and *Starts in* changes.
- [ ] **Step 3: Run the four classes.** Expected: compile error, then FAIL.
- [ ] **Step 4: Implement** the dialog (combo box `Destination`, buttons `Cancel` and `Move`) and the menu entry `Move to…` between Find Usage and Delete.
- [ ] **Step 5: Run again.** Expected: PASS.
- [ ] **Step 6: Full suite, then checkpoint.** Message: `feat: move an item to another place from the item lists`

### Task 10: Create can put things into the pocket

**Files:**
- Modify: `main/view/command/action/CreateActionEditor.java`
- Test: `CreateActionEditorTest`, `ItemActionMappingsTest`

- [ ] **Step 1: Write the failing tests**
  - `CreateActionEditorTest.offersThePocketFirst`: labelled `your pocket`; choosing it sets `containerId` to the pocket's container id. `aStoredPocket_isShownAgain`. `offersAnUnplacedItemToCreate`. `withoutAPocket_offersTheOtherPlaces`.
  - `ItemActionMappingsTest.create_intoThePocket_resolves`: executing the mapped action puts the item into the pocket.
- [ ] **Step 2: Run both.** Expected: the pocket tests of the editor FAIL; the mapping test may pass already.
- [ ] **Step 3: Implement.** Locations keep being stored by the location's id. The description reads `Create an item in a location or container`.
- [ ] **Step 4: Run again, full suite, then checkpoint.** Message: `feat: Create offers the player's pocket`

### Task 11: Documentation and a check in the running app

**Files:**
- Modify: `docs/specs/{02-functional-requirements,03-domain-model,04-runtime-engine,05-persistence-and-mappers,07-ui-and-navigation}.md`, `docs/handbooks/author/{06-items,13-tips-and-current-limits,appendix-a-action-and-condition-reference}.md`, `CHANGELOG.md`, `../AGENTS-architecture.md`, `../AGENTS-views.md`, `../AGENTS-verification.md`

- [ ] **Step 1: Handbook.** Chapter 6: *Create in*, *Starts in*, *Move to…* and a worked example (a ghost that is not placed, `ring bell`, Create). Remove the "no parent container picker" note there and "Items always live where you created them" in chapter 13. Appendix A: Create's destinations, and that it ignores "Can be picked up".
- [ ] **Step 2: Specs and AGENTS files.** The field and what `locationId`/`parentContainerId` mean (03), `place` against `add` (04), format 4 and the walk (05), routes, Back, All Items, the dialog and the scanner's places (07). `AGENTS-architecture.md`: a new place for items must be added to `ItemTree.all`, `ActionScanner.walk`, `WordUsageTracker`, `AdventureMapper` and `OwnedDocuments.embeddedIn`.
- [ ] **Step 3: Changelog** under `[Unreleased]`. Added: items that are not placed, pocket items in All Items, *Move to…*, Create into the pocket. Changed: item addresses, so old bookmarks no longer work; adventure files in format version 4, which an older builder cannot import. Fixed: Create refused, or even lost, an item that cannot be picked up.
- [ ] **Step 4: Check in the running app** as `../AGENTS-verification.md` describes: ask the owner to stop their instance, use the database `adventures_e2e`, click through instead of loading addresses. Create an unplaced ghost without "Can be picked up", give it a command, add `ring bell` with Create, run the game, ring the bell, use the ghost's command, try to take it. Move a filled bag from a location to the pocket and back. Export and import. Drop the database, and remove the rows written to MySQL.
- [ ] **Step 5: Full suite, then checkpoint.** Message: `docs: items that are not placed, and moving items`. Report what was seen in Brave, and ask the owner to look at All Items and the dialog in Safari.

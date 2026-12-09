# Characters and Speak Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Items can hold things, the player can quote sentences, and `say to cat "get coin"` makes the cat run its own Orders.

**Architecture:** An item that holds things is a container (`GenericContainer`); every item has an Orders table, separate from its commands. The parser attaches the quoted logical sentences to the outer sentence; `SpeakAction` finds the addressee, makes it the **actor** in `GameContext` and runs its Orders. Actions that mean "my pocket" and "here" ask the context for the actor's.

**Tech Stack:** Java 25, Spring Boot, Spring Data MongoDB, Vaadin Flow, JUnit 5, AssertJ, Mockito, embedded Mongo, Vaadin browserless tests.

**Spec:** `docs/superpowers/specs/2026-12-08-characters-speak-design.md`

## Global Constraints

- All paths are relative to `server/` (the git root). Java paths below start at `src/main/java/com/pdg/adventure/` or `src/test/java/com/pdg/adventure/`.
- The plan is written against `986ba24c`. The owner works in the same tree: never `git add -A`, stage named paths only. Commit messages end with the session's attribution lines.
- Test command: `JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn -q test -Dvaadin.skip.frontend.build=true -Dtest='ClassA,ClassB'`. Wait until `ps aux | grep "[m]vn-compile.sh"` prints nothing first (the post-edit hook races with Maven). Each task ends with the full suite (same command without `-Dtest`) green.
- Naming: parameters `aThing` / `anItem`, as in the surrounding code. Where something is ambiguous add `// TODO: Review needed — [reason]` (AGENTS.md).
- Existing adventures and saved games load and play unchanged: every new field may be missing, and an item stays a plain item until the author makes it a holder.
- Reuse existing code as much as possible, even if that means refactoring a few classes to extract common behaviour. Do not add parallel methods for what `parentContainer`, `add()`, `getWeight()`, `maxSize` and `maxWeight` already do. `CarryLimits` stays as it is.
- New system messages are appended from SM78; never renumber.
- Do not add a PROCESS action or named process tables.
- Each task that changes behaviour adds its line to `CHANGELOG.md` and updates the spec in `docs/specs/` that describes it.

## Review Focus

1. An adventure and a saved game from before this feature (no holders, no `ordersData`) load and play. → Task 1
2. A move the destination refuses (not containable, or into itself) leaves the thing where it was; today it vanishes. → Task 1
3. Saving a held item in the editor keeps it with its holder instead of dropping it into the location. → Task 3
4. `say to cat "get coin" and examine it`: "it" is still the cat. → Task 4
5. Curly quotes, as Safari and phones type them, work like straight ones. → Task 4

---

## Part 1: Items that hold things

An item that holds things **is** a container: `ItemContainerData extends ItemData` in storage, `GenericContainer extends Item` at runtime. It keeps its place through `parentContainer` like any item, and what it holds has it as `parentContainer`.

```
hall's container
 └─ cat   (GenericContainer; parentContainer = hall's container)
     └─ coin  (Item; parentContainer = cat)
```

### Task 1: Holding at runtime, in storage, in mapping and in saved games

**Files:**
- Modify: `server/tangible/GenericContainer.java`, `server/mapper/{ItemMapper,ItemContainerMapper}.java`, `server/action/MoveItemAction.java`, `server/location/Location.java` (`sumLumen`), `server/storage/service/ItemService.java`, `model/{ItemData,ItemContainerData}.java`
- Test: create `server/storage/HoldingItemStorageTest.java`, `server/tangible/ItemHoldingTest.java`, `server/action/CarryLimitsHoldingTest.java`, `server/mapper/HoldingMappingTest.java`; extend `server/engine/GameStateSnapshotterTest.java`, `server/storage/AdventureDuplicatorTest.java`
- Unchanged: `CarryLimits`, the `Container` interface

**Interfaces (Produces):**
- No new class or field for holding: `ItemContainerData` / `GenericContainer`, with their `maxSize`, `maxWeight`, `add()` and `getCarriedWeight()`
- `ItemContainerData.maxWeight : Integer` — null (also in all stored data) means unlimited; the mapper passes a value to `GenericContainer.setMaxWeight`
- `GenericContainer(DescriptionProvider aDescriptionProvider, int aMaxSize, boolean isContainable)`; the two-argument constructor stays and passes `false`
- `GenericContainer.getWeight()` — own weight plus `getCarriedWeight()`, hence recursive
- `GenericContainer.add()` also refuses (SM65) itself and anything it is already inside; SM65 is formatted with the stripped descriptions (today it says "the the")
- `ItemService.saveItem(ItemData)` saves into the collection of the object's class (`MongoOperations.save`), not always `items`; `ItemService.removeSupersededDocument(ItemData anOldForm)` deletes one document without cascading
- `ItemData.copyAttributesTo(ItemData aTarget)` — id, description, commands, adventure, location, parent container, containable, wearable, worn, lumen, weight, creation date

- [ ] **Step 1: Prove the storage assumption first.** `HoldingItemStorageTest`, set up like `AdventureDuplicatorTest`: a location container whose `items` are a plain `ItemData` and an `ItemContainerData` that itself holds a coin. Save through `saveItem` and the location; reload. Assert: both come back in order, the second `instanceOf(ItemContainerData.class)` with its coin; its document is in `containers` and not in `items`. **If the mixed list does not load, stop and report: the design depends on it.**
- [ ] **Step 2: Run; expect FAIL** (`saveItem` writes to `items`). Change `saveItem`, run again, expect PASS.
- [ ] **Step 3: Write the failing runtime tests** in `ItemHoldingTest`

```java
private static Item item(String noun) { return new Item(new DescriptionProvider(noun), true); }
private static GenericContainer holder(String noun) { return new GenericContainer(new DescriptionProvider(noun), 10, true); }

@Test
void aHolder_refusesItselfAndWhatItIsInside() {
    GenericContainer sack = holder("sack");
    GenericContainer bag = holder("bag");
    sack.add(bag);
    assertThat(bag.getParentContainer()).isSameAs(sack);
    assertThat(bag.add(bag).getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
    assertThat(bag.add(sack).getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
}

@Test
void aRefusedMove_leavesTheThingWhereItWas() {
    GenericContainer room = new GenericContainer(new DescriptionProvider("room items"), 10);
    GenericContainer chest = new GenericContainer(new DescriptionProvider("chest"), 10);
    Item statue = new Item(new DescriptionProvider("statue"), false);
    room.setContents(List.of(statue));
    statue.setParentContainer(room);

    ExecutionResult result = new MoveItemAction(statue, chest).execute();

    assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
    assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM65.defaultText().formatted("statue", "chest"));
    assertThat(room.contains(statue)).isTrue();
    assertThat(statue.getParentContainer()).isSameAs(room);
}

@Test
void aHoldersWeight_includesWhatItHolds() {
    GenericContainer cat = holder("cat");      // own weight 1
    GenericContainer bag = holder("bag");      // own weight 1
    Item gold = item("gold");
    gold.setWeight(5);
    bag.add(gold);
    cat.add(bag);
    assertThat(cat.getWeight()).isEqualTo(7);
}
```
`CarryLimitsHoldingTest`: a pocket with `setMaxWeight(5)` refuses a cat that holds that gold. A light test next to the existing `Location` tests: a lamp with `setLight(80)` held by a cat that lies in the player's pocket gives a location with `setLight(0)` the same perceived light as the lamp lying on its floor.

- [ ] **Step 4: Run; expect FAIL.**
- [ ] **Step 5: Implement.** `add()` walks `this` and its `getParentContainer()` chain to find the thing being added. `MoveItemAction` calls `destination.add(target)` **first** and only then removes it from the old container, then sets the parent again (`remove` clears it); if that removal fails, undo the add and answer SM55 as today. Moving to the container it is already in stays a success. `sumLumen` recurses into containees that are containers.
- [ ] **Step 6: Run `ItemHoldingTest,CarryLimitsHoldingTest,MoveItemActionTest`; expect PASS.**
- [ ] **Step 7: Write the failing mapping and persistence tests.** `HoldingMappingTest` follows `AdventureMapperReferenceResolutionTest`: a hall with a cat (`ItemContainerData`, containable) holding a coin; one command names the coin, another names the cat's id as a Move Item destination. Assert: mapping succeeds; the cat is a `GenericContainer`, containable, with its weight, light and commands, in both `allItems()` and `allContainers()`; the coin's parent is the cat. The same for a holder starting in the player's pocket. Location containers and the pocket are not in `allItems()`. A cat with `maxWeight` 3 is mapped with that limit; one without has `Integer.MAX_VALUE`.
  - `GameStateSnapshotterTest`: put the coin into the cat, `capture()`, move it to the room, `restore()` → back in the cat. A snapshot with no entry for the cat restores without error and leaves the authored contents.
  - `AdventureDuplicatorTest`: the copy's cat holds a copy of the coin with a new id; deleting the copy leaves the original coin.
- [ ] **Step 8: Implement.** Extract what `ItemMapper.mapToBO` sets on an `Item` into `ItemMapper.applyItemData(ItemData, Item)`. `ItemContainerMapper.registerContainer` maps each item that is an `ItemContainerData` with itself (recursively), applies the item data and registers it as an item too; `mapItemCommands` recurses likewise. The recursion stays in `ItemContainerMapper` (it already depends on `ItemMapper`; the reverse is a Spring cycle). Confirm `LocationMapper` goes through these two methods.
- [ ] **Step 9: Full suite; expect PASS. Commit** the named files: `Let items hold things in the game`

### Task 2: Pickers and usage checks see held things

**Files:**
- Create: `view/support/ItemTree.java`; test `view/support/ItemTreeTest.java`
- Modify: `view/support/ViewSupporter.java` (`collectAllItems`, `collectAllContainers`), `view/item/ItemUsageTracker.java`, `view/location/LocationUsageTracker.java`, `view/command/PreconditionActionFormatter.java`, `view/command/action/{MoveItemActionEditor,CreateActionEditor,ListAtActionEditor}.java`
- Test: extend `ItemUsageTrackerPlacesTest`, `LocationUsageTrackerPlacesTest`, `WordUsageTrackerPlacesTest`
- `ActionScanner` already recurses into items that are `ItemContainerData`, and `WordUsageTracker` walks nested items: keep them, and cover them with tests

**Interfaces (Produces):**
```java
public final class ItemTree {
    public record Placed(ItemData item, ItemContainerData parent) {}
    public static List<Placed> under(ItemContainerData aContainer);          // parents before contents, nulls skipped
    public static Optional<Placed> find(ItemContainerData aContainer, String anItemId);
    public static List<Placed> all(AdventureData anAdventure);               // every location, then the pocket
}
```
- `ItemUsageTracker.findContentsUsages(AdventureData, String itemId) : List<ItemUsage>` — Move Item, Create and List At naming that item's id as a container; also part of `findItemUsagesExcludingLocationContainers`.

- [ ] **Step 1: Write the failing tests.** `ItemTreeTest`: coin in cat in hall → `under(hall)` is `[cat, coin]`, `find(..,"coin").parent()` is the cat. Tracker tests: a command on a held coin is found; a Move Item into the cat blocks deleting the cat (usage type `Move Item Action`) and blocks deleting the hall; the noun of a held item counts as used; `ViewSupporter.collectAllItems` contains the coin and `collectAllContainers` the cat.
- [ ] **Step 2: Run them; expect FAIL** (some of the scanner cases may already pass).
- [ ] **Step 3: Implement.** Use `ItemTree` wherever only one level is walked. `LocationUsageTracker.idsOf` adds the ids of all holders under the location. Pickers and the formatter label a holder as a container `Contents of <ViewSupporter.getDescriptionText(holder)>`.
- [ ] **Step 4: Full suite; expect PASS. Commit:** `Check and offer things that items hold`

### Task 3: Authoring holders and their contents

**Files:**
- Create: `view/item/{ItemContentsMenuView,HeldItemEditorView}.java`; test `view/item/ItemContentsMenuViewTest.java`
- Modify: `view/item/{ItemEditorView,ItemViewModel,ItemViewSupporter,ItemsMenuView,AllItemsMenuView}.java`, `view/support/AdventureRouteResolver.java`, `view/command/{CommandsMenuView,CommandEditorView}.java`; handbook chapter about items in `docs/handbooks/author/`

**Interfaces:**
- Consumes: `ItemTree` (Task 2); `ItemService.saveItem`, `removeSupersededDocument`, `ItemData.copyAttributesTo` (Task 1).
- Produces: no new route id; `:itemId` names the holder. `ItemContentsMenuView extends ItemsMenuView`, route `author/adventures/:adventureId/locations/:locationId/items/:itemId/contents`. `HeldItemEditorView extends ItemEditorView`, route `.../items/:itemId/contents/new` (there `:itemId` is the holder, not the new item). A held item is edited on the ordinary `.../items/:itemId/edit`.
- `ItemViewSupporter` takes the `ItemContainerData` it lists (plus the location for routes); `confirmDeleteItem(ItemContainerData aParent, ItemData, Runnable)`.

- [ ] **Step 1: Write the failing browserless tests** (patterns: `ItemEditorViewBrowserlessTest`, `ItemEditorViewRoutingTest`):
  - `canHoldThings_turnsTheItemIntoAContainer` — tick, save → the parent list holds an `ItemContainerData` with the same id, `maxSize` 10, all attributes and commands kept; the `items` document is removed
  - `untickingCanHoldThings_turnsItBackIntoAnItem`
  - `maximumWeight_isSavedAndShownAgain` — 3 is stored as `maxWeight` 3; clearing the field stores null
  - `savingAHeldItem_keepsItInItsHolder` — edit the coin, save → still in the cat, not in the hall's list; `parentContainerId` is the cat's id
  - `newItemFromContents_isPutIntoTheHolder`
  - `contentsView_listsWhatTheHolderHolds`; Back from a held item's editor goes to that holder's contents
  - `deletingAHolderThatHoldsSomething_isRefused` — notification `Cannot delete item '<id>' because it still holds 1 thing(s).`
  - `untickingCanHoldThings_isRefusedWhileItHolds` and while `findContentsUsages` is not empty
  - `commandsOfAHeldItem_canBeOpened` — the commands route resolves, no forward
- [ ] **Step 2: Run; expect FAIL.**
- [ ] **Step 3: Implement.** Item editor: checkbox `Can hold things`, `IntegerField` `Maximum number of things` (min 1, default 10, enabled with the box), `IntegerField` `Maximum weight` (min 0, empty means unlimited, enabled with the box), button `Contents` (enabled for a saved holder). On save, when the box no longer matches the object's class: build the other form, `copyAttributesTo` it, save it, put it in the parent list in place of the old one, save the adventure, then remove the old document. Replace every "the location's container" in `ItemEditorView` (`setData`, `validateSave`) and in `AdventureRouteResolver.resolveItem` with the parent found by `ItemTree.find` (or the holder for a new held item). `AllItemsMenuView` lists held items too. Navigate up with `HistoryNavigation`, as the neighbouring views do.
- [ ] **Step 4: Full suite; expect PASS. Commit:** `Edit what an item holds`

## Part 2: Quoted sentences

### Task 4: The parser keeps quoted logical sentences

**Files:** Modify `server/parser/{Parser,GenericCommandDescription}.java`, `server/engine/{GameContext,GameLoop}.java`; extend `server/parser/ParserTest.java`, `server/engine/GameLoopTest.java`

**Interfaces (Produces):**
- `GenericCommandDescription.getQuoted() : List<GenericCommandDescription>` (never null), `setQuoted(List)`; not part of `equals`/`hashCode`
- `GameContext.getQuotedSentences() : List<GenericCommandDescription>`, `setQuotedSentences(List)`

- [ ] **Step 1: Write the failing tests** (vocabulary: verbs `say`, `get`, `drop`, `examine`; nouns `cat`, `coin`, `key`; preposition `to`; conjunction `and`; pronoun `it`)

```java
@Test
void aQuote_belongsToTheSentenceItOpensIn() {
    GenericCommandDescription say = only(parser.handle("say to cat \"get coin and drop key.\""));
    assertThat(say).extracting(GenericCommandDescription::getVerb, GenericCommandDescription::getNoun)
                   .containsExactly("say", "cat");
    assertThat(say.getQuoted()).extracting(GenericCommandDescription::getVerb, GenericCommandDescription::getNoun)
                               .containsExactly(tuple("get", "coin"), tuple("drop", "key"));
}

@ParameterizedTest
@ValueSource(strings = {"say to cat “get coin”", "say to cat „get coin“", "say to cat «get coin»",
                        "say to cat, \"get coin\"", "say to cat \"get coin"})
void otherMarks_aCommaBefore_andNoClosingMark_allWork(String anInput) {
    GenericCommandDescription say = only(parser.handle(anInput));
    assertThat(say.getNoun()).isEqualTo("cat");
    assertThat(say.getQuoted()).extracting(GenericCommandDescription::getNoun).containsExactly("coin");
}

@Test
void pronounsInAndOutsideAQuoteDoNotMix() {
    List<GenericCommandDescription> commands = parser.handle("say to cat \"get coin\" and examine it").commands();
    assertThat(commands.get(1).getNoun()).isEqualTo("cat");
    assertThatThrownBy(() -> parser.handle("say to cat \"drop it\""))
            .isInstanceOf(UnresolvedReferenceException.class);
}

@Test
void aBlankQuote_holdsNoSentences() {
    assertThat(only(parser.handle("say to cat \"  \"")).getQuoted()).isEmpty();
}
```
(`only(sequence)` asserts size 1 and returns it.) In `GameLoopTest`: after `say "get coin" and describe`, a Response action sees one quoted sentence during `say` and none during `describe`.

- [ ] **Step 2: Run; expect FAIL.**
- [ ] **Step 3: Implement.** Before `withSpacedTerminators` (which lowercases and splits on `.` `,`), replace each quoted span with a sentinel token containing neither; any of `" “ ” „ « »` opens, the next one closes, end of line closes. A separator directly followed by a sentinel is skipped. Parse each span with a new `Parser` on the same vocabulary; a blank span gives no sentences; several quotes in one sentence append. `GameLoop.processCommand` sets the quoted list together with the other current words, for every sub-command.
- [ ] **Step 4: Full suite; expect PASS** (inputs without quotes parse as before). **Commit:** `Keep quoted sentences apart in the parser`

## Part 3: Speak

### Task 5: The actor

**Files:** Modify `server/engine/GameContext.java`, `server/action/{AbstractNounItemAction,TakeAction,DropAction,AutoTakeAction,AutoDropAction,AutoWearAction,AutoRemoveAction,ExamineAction,InventoryAction}.java`, `server/mapper/action/{TakeActionMapper,DropActionMapper,InventoryActionMapper}.java`, `server/condition/{CarriedCondition,HereCondition}.java`; create `server/engine/ActorTest.java`

**Interfaces:**
- Consumes: holders are `GenericContainer`s with a `parentContainer` (Task 1).
- Produces on `GameContext`: `setActor(Item)` (null = the player), `getActor()`, `getActorContainer()` (the pocket; the actor itself if it is a `Container`; else null), `getActorPlace()` (the location container the actor is in, may be null). `getPocket()` is unchanged.

`getActorPlace`: no actor → current location's container. Otherwise follow `getParentContainer()` upwards from the actor: reaching the pocket → current location's container; the first container with no parent of its own is the place; an actor with no parent → null.

- [ ] **Step 1: Write the failing tests** with a cat (holder) in the room and `setActor(cat)`:
  `autoTake_fillsTheCatNotThePocket`; `aCatElsewhere_takesFromItsOwnRoom`; `aCarriedCat_actsInTheCurrentLocation`; `drop_putsTheThingWhereTheCatIs`; `inventory_listsTheCatsThings`; `carriedAndHere_askAboutTheCat`; `anActorThatHoldsNothing_cannotTake` (message SM8; Carried is false); `aCat_refusesWhatExceedsItsMaximumWeight` (cat `setMaxWeight(3)`, gold of weight 5 → SM43, gold stays). Use the real mappers for Take, Drop and Inventory so their suppliers are covered.
- [ ] **Step 2: Run; expect FAIL.**
- [ ] **Step 3: Implement.** The three mappers supply `getActorContainer` / `getActorPlace`. `AbstractNounItemAction.pocket()` / `here()` ask the actor lookups; each action using them returns SM8 first when either is null. `HereCondition` keeps its present call when there is no actor. Ability, `CommandExecutor` and the snapshotter keep `getPocket()`.
- [ ] **Step 4: Full suite; expect PASS.** Tests that mock `GameContext` may need the new accessor stubbed; their expectations must not change. **Commit:** `Let actions act for someone other than the player`

### Task 6: The Orders table

**Files:** Create `server/parser/CommandLookup.java`; modify `model/ItemData.java`, `server/tangible/Item.java`, `server/mapper/ItemMapper.java`, `server/engine/Workflow.java`, `view/support/ActionScanner.java`; extend `ItemMapperTest`, `ItemUsageTrackerPlacesTest`, `VariableUsageTrackerTest`

**Interfaces (Produces):**
- `ItemData.ordersData : CommandProviderData`, default empty
- `Item.getOrders() : GenericCommandProvider` (never null), `setOrders(...)`, `hasOrders() : boolean`
- `ItemData.copyAttributesTo` (Task 1) also copies `ordersData`, so ticking "Can hold things" keeps a character's orders
- `static CommandChain CommandLookup.find(Map<CommandDescription, CommandChain> aTable, CommandDescription aCommand)` — exact; else same adjective with noun `~`; else no adjective with `~`; else null

- [ ] **Step 1: Write the failing tests:** `ItemMapperTest` maps an order into `getOrders()` and not into `getCommandProvider()`; typed `get coin` does not run the cat's order (GameLoop test); an action or condition inside an order is a usage of its item, location and variable, labelled `Item 'a cat' order`; the cat's own orders do not block deleting the cat; turning an item with an order into a holder and back keeps the order.
- [ ] **Step 2: Run; expect FAIL.**
- [ ] **Step 3: Implement.** Move `Workflow.findResponseChain` into `CommandLookup` and call it from `Workflow`. Do **not** use `GenericCommandProvider.getMatchingCommandChain` for orders: it has no `~` and treats an empty noun as matching anything. Orders are mapped in `ItemMapper.mapCommands` (phase 2). `ActionScanner` walks `ordersData` with a label that starts `Item '` so `WordUsageTracker` still types it as Item.
- [ ] **Step 4: Run `WorkflowTest` and the full suite; expect PASS. Commit:** `Give items an Orders table`

### Task 7: The Speak action

**Files:** Create `model/action/SpeakActionData.java`, `server/action/SpeakAction.java`, `server/mapper/action/SpeakActionMapper.java`, `view/command/action/SpeakActionEditor.java`, test `server/engine/SpeakGameLoopTest.java`; modify `server/storage/message/SystemMessageKey.java`, `view/command/action/ActionSelector.java`, `view/command/PreconditionActionFormatter.java`, handbook chapter 8 and appendix A

**Interfaces:**
- Consumes: Tasks 4, 5, 6.
- Produces: `SpeakAction(GameContext aGameContext, Map<String, Item> anAllItems) extends AbstractNounItemAction`; formatter text `SPEAK`; selector entry `new ActionTypeDescriptor("Speak", "Gives the quoted words to the named character as orders", SpeakActionData::new)`; editor and mapper shaped like their `AutoTake` counterparts.

| Key | Text |
|-----|------|
| SM78 | `%1$s says: "%2$s"` |
| SM79 | `Say what?` |
| SM80 | `Whom should I talk to?` |
| SM81 | `Which %s do you mean?` |
| SM82 | `Nothing happens.` |

- [ ] **Step 1: Write the failing tests** in `SpeakGameLoopTest` (setup like `AutoTakeDropGameLoopTest`; Response `say ~` → Speak; cat with orders `get ~` → AutoTake, `drop ~` → AutoDrop, `inventory` → Inventory, `give coin` → Move Item coin → pocket):
  - `say to cat "get coin"` → coin in cat; told `The cat says: "I now have the coin."`
  - then `say to cat "give coin"` → coin in pocket
  - one test per row of the spec's reply table (SM79, SM80, SM81, SM82, SM26, SM8)
  - a cat in the room wins over one in the pocket; with none in the room the carried one answers
  - unknown order → `The cat says: "I can't do that."`
  - `say to cat "get anvil and drop coin"` stops after the first sentence
  - a line with two quoted sentences raises `TURNS` by 1
  - a Process running afterwards sees verb `say`, noun `cat`, and `getActor()` is null
  - an order whose action is Speak ends with SM79 (no recursion)
- [ ] **Step 2: Run; expect FAIL.**
- [ ] **Step 3: Implement `SpeakAction.execute()`.**
  1. No quoted sentences → SM79; no noun → SM80.
  2. `resolve(here(), pocket(), Item::hasOrders)`; if not FOUND/AMBIGUOUS, `resolve(pocket(), here(), Item::hasOrders)`. FOUND → addressee; AMBIGUOUS → SM81 with the noun; candidates in either without orders → SM82; no candidate → SM26 if `isKnownObject()`, else SM8. A null `pocket()` or `here()` (a non-holder speaking) → SM8.
  3. Save all current words, the quoted list and the actor. In `try`, per sentence: set the words, **set the quoted list to that sentence's (empty) list**, set the actor; empty verb → SM6; else `CommandLookup.find` in the addressee's orders and run the chain (none, or a failure without text → SM8). Wrap non-blank text in SM78 with the capitalised `getEnrichedBasicDescription()`. Stop at the first failure. Restore in `finally`.
  4. Return the lines joined by the line separator; SUCCESS only if every sentence succeeded.
- [ ] **Step 4: Run `SpeakGameLoopTest,AutoMapperRegistrationTest` and the full suite; expect PASS. Commit:** `Add the Speak action`

### Task 8: Editing orders

**Files:** Create `view/command/{OrdersMenuView,OrderEditorView}.java`, test `view/command/OrderViewsTest.java`; modify `view/command/{CommandsMenuView,CommandEditorView}.java`, `view/item/ItemEditorView.java`, handbook items chapter

**Interfaces:**
- `OrdersMenuView extends CommandsMenuView`, route `author/adventures/:adventureId/locations/:locationId/items/:itemId/orders`
- `OrderEditorView extends CommandEditorView`, routes `.../orders/new` and `.../orders/:commandId/edit`
- Hooks on the base views (subclasses, as the workflow editors do; route aliases would not let `navigate(Class, params)` pick the table): `protected CommandProviderData tableOf(ItemData)`, `protected Class<? extends CommandEditorView> editorView()` / `listView()`, `protected String titlePrefix()` (`Commands for ` / `Orders for `), `protected boolean fixesTriggerToItem()` (true / false)

- [ ] **Step 1: Write the failing tests:** the list shows only `ordersData` rows; saving a new order adds to `ordersData` and leaves `commandProviderData` untouched; noun and adjective are empty and editable; the noun picker offers `~`; deleting an order removes it; Back and double-click stay on the order views; the item editor button reads `Orders (2)` and is disabled for an unsaved item.
- [ ] **Step 2: Run; expect FAIL.**
- [ ] **Step 3: Implement.** The order editor calls `vocabularyData.ensureWildcardNoun()` before filling the noun picker; if that created the word, save the adventure data when the order is saved, before the item. New variable names are stored as for item commands.
- [ ] **Step 4: Full suite; expect PASS. Commit:** `Edit a character's orders`

### Task 9: See it work

- [ ] **Step 1:** Follow `AGENTS-verification.md` (repository's parent folder): throwaway database `adventures_e2e`, never the owner's instance on 8080.
- [ ] **Step 2:** In the browser build the spec's "Intent" example: cat (can hold things, containable), orders `get ~`, `inventory`, `give coin`, Response `say ~` → Speak. Play `say to cat "get coin"`, `say to cat "inventory"`, `say to cat “give coin”`, save, load.
- [ ] **Step 3:** Edit a held item and confirm it stays with its holder after a reload; export and import the adventure and play again.
- [ ] **Step 4:** Report what was seen, what was not (Safari), drop the database, and set the spec's status line to built.

# View Building Blocks Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Editors and list views share one tested editor lifecycle and one tested list behaviour, and the rules buried in the large views become plain classes.

**Architecture:** Views stay plain layouts and *own* an `EditorLifecycle<T>` (binder, dirty state, Save/Reset/Back, leave guard, save failures) or an `EntityList<T>` (search, menu, double-click, usages, delete). Each view is migrated once, its rules moving out in the same task. `AdventureRunView` and `ViewSupporter` are split along their seams.

**Tech Stack:** Java 25, Spring Boot 4.1, Vaadin 25.3 (Flow), JUnit 5 + AssertJ + Mockito, Vaadin browserless tests, Maven.

**Spec:** `docs/superpowers/specs/2026-12-14-view-building-blocks-design.md`

All paths are relative to `server/` unless they start with `../`. `view/…` means `src/main/java/com/pdg/adventure/view/…`; tests mirror it under `src/test/java/com/pdg/adventure/view/…`.

## Global Constraints

- Branch `refactor/views` from `main` (`da2ec539`). The user commits; every task ends at a **checkpoint**: stop, report the pass count, propose the commit message, name what to look at in Safari.
- Maven: `JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn test` in `server/`; after deleting classes `mvn clean test`. Baseline: 2828 tests, 0 failures. Logs go to `.superpowers/logs/`.
- Layouts, texts, field order and routes stay as they are, except for the behaviour changes listed below.
- Back keeps using `HistoryNavigation.navigateUp`; leaving a dirty form stays a server-side `ui.navigate`.
- Composition only: no new view base class. What one view needs specially, it does next to the piece, not inside it.
- Deleting a picture, sound or word keeps its order: take it out of the adventure → save the adventure → delete the document.
- Never touch the owner's dev data or processes; check on the throwaway database `adventures_e2e` and drop it afterwards.
- Add `// TODO: Review needed — [reason]` where ambiguity is met.

## Behaviour changes

From the spec:

1. A failed save always shows "Could not save …: <message>" (Location, Item, Direction, Adventure and the command editors only log it today). The form still counts as unsaved afterwards.
2. The Adventure editor asks before leaving with unsaved changes. That includes its twelve menu buttons (Locations, Items, …), which today leave without a word and drop the edit.

Found while planning. 3–5 were confirmed by a throwaway test on 2026-12-17; 6 and 7 are plain in the code:

3. Adventure editor: **Save** is enabled only after a change (today: as soon as the view opens), as in every other editor. An empty title now also shows "You must provide a title."; today it only greys out Save.
4. Item editor: ticking "Can be picked up" no longer writes the whole form into the item at once. Today **Reset** restores nothing after that tick.
5. Messages list: the "Total messages" line appears. Today it is never filled, because it listens to a data provider that is replaced.
6. Pictures list: the usage dialog names the picture instead of its internal id, as the sound list does.
7. Messages list: two typos in the notification for a message still in use ("stille referenced", "times(s). .").

## Builder's calls (left open by the spec)

- **`markChanged()` instead of `addDirtySource(BooleanSupplier)`.** Every extra source today (pending upload, changed actions) is a flag that is set on a change and cleared on load, reset and save. The lifecycle keeps that flag, so four views lose theirs.
- **`EntityList` is not a layout.** It wires a grid and a search field that the view places itself; the views arrange hint, search and grid differently, and layouts must not change. Hence not "Panel".
- **`ResetBackSaveView` stays** a component of its own, created by the lifecycle.
- **List views that keep their own code:** `VocabularyMenuView` (edits in a dialog, groups usages, greys out Delete), `SubWorkflowsMenuView` (no search; three dialogs of its own), `AdventuresMenuView`, `AbstractCommandsMenuView`, `ItemsMenuView` with `ItemViewSupporter`, `DirectionsMenuView` (no common usage/delete flow).
- **Not editors with a form, so not migrated:** `CommandListEditorView`, `SubWorkflowEditorView`, `SystemMessagesView`.
- **No `WordBinding` class.** `ViewSupporter.bindField` (all overloads), `setWord`, `getWord` and `populateStartLocation` have no caller; they are deleted.

## Review Focus

1. **The database refuses a save.** The author keeps the typed text, sees why, can press Save again, and is asked before leaving → Task 1 `aFailedSave_keepsTheFormUnsaved`.
2. **An unsaved title, then a click on "Locations"** in the Adventure editor: the author is asked → Task 5 `aMenuButton_withUnsavedChanges_asksBeforeLeaving`.
3. **A save that goes back to the list** must not ask about unsaved changes → Task 1 `aSaveThatGoesBack_doesNotAsk`.
4. **The dangerous-destination question is cancelled:** nothing is saved, and the form stays unsaved → Task 2 `cancellingTheLoopQuestion_savesNothingAndStaysUnsaved`.
5. **Deleting while a search is typed in:** the search stays, and Edit does not keep pointing at the deleted entry → Task 6 `newItems_keepTheSearchAndClearTheSelection`.

## File structure

| New file | Responsibility |
|---|---|
| `view/component/EditorLifecycle.java` | everything around an editor's form |
| `view/component/EntityList.java` | search, menu, usages and delete of a list |
| `view/support/UserDialogs.java` | `showError`; from Task 10 also the delete question and the usages dialog |
| `view/item/ItemForms.java` | item ↔ holding item, placing it, when it must keep holding |
| `view/command/CommandChains.java` | put, move and remove a command in its chain |
| `view/vocabulary/WordRules.java` | valid, duplicate, circular and wildcard words; applying an edit |
| `view/adventure/PictureDisplay.java`, `RunTakeover.java` | the two parts of the run view |
| `view/support/AdventureContents.java`, `DescriptionTexts.java`, `ViewHints.java` | what is left of `ViewSupporter` |

Deleted: `view/component/BaseEditorView.java`, `view/support/ViewSupporter.java`.

---

### Task 1: `EditorLifecycle`, with the Message and Location editors

**Files:** Create `view/component/EditorLifecycle.java`, `view/support/UserDialogs.java`, test `view/component/EditorLifecycleTest.java`. Modify `view/message/MessageEditorView.java`, `view/location/LocationEditorView.java`. Delete `view/component/BaseEditorView.java`.

**Interfaces — Produces:**

```java
public final class EditorLifecycle<T> implements Serializable {
    public EditorLifecycle(Class<T> aBeanType, String aSubject);      // aSubject: "the location", for the failure text
    public Binder<T> binder();                                        // the view binds its fields to it
    public ResetBackSaveView buttons();                               // the view places them

    // set up once, in the view's constructor
    public void onBack(SerializableSupplier<BackTarget> aTarget);     // asked when Back is pressed; null: do nothing
    public void onSave(SaveStep<T> aStep);
    public void onSaved(SerializableRunnable anAction);               // optional, e.g. this::back
    public void onReset(SerializableRunnable anAction);               // optional: what the binder does not know of
    public void onRefresh(SerializableRunnable anAction);             // optional: after the buttons were updated
    public void alsoValidWhen(SerializableSupplier<Boolean> aCondition); // optional: Save needs it too
    public void checkBeforeSave(PreSaveCheck aCheck);                 // optional

    // in use
    public void load(T aBean);          // readBean; the form is clean
    public T bean();
    public void markChanged();          // a change the binder does not see
    public boolean isDirty();
    public void refresh();              // Save: dirty and valid; Reset: something to reset
    public boolean save();              // true only if the step ran and succeeded
    public void back();
    public void beforeLeave(BeforeLeaveEvent anEvent);

    @FunctionalInterface public interface SaveStep<T> extends Serializable { void save(T aBean) throws Exception; }
    @FunctionalInterface public interface PreSaveCheck extends Serializable { void check(Runnable aProceed); }
    public record BackTarget(Class<? extends Component> view, RouteParameters parameters, QueryParameters query) {
        public BackTarget(Class<? extends Component> aView, RouteParameters someParameters) // empty query
    }
}
// UserDialogs
public static void showError(String aMessage);   // 5000 ms, MIDDLE, LUMO_ERROR
```

Rules the signatures do not show:

- **Order of a save:** `binder.validate()` and every `alsoValidWhen` → the pre-save check, which calls `proceed` now, later or never → `binder.writeBean` → the step → the form is clean → `refresh()` → `onSaved`.
- **`writeBean` empties the binder's list of changes even if the step fails afterwards.** Keep a second flag for "written but not saved": set it when anything after `writeBean` throws, clear it on the next successful save and on `load`. It counts for `isDirty()` but not for Reset, which cannot bring the old values back any more.
- A failure is logged with its stack trace and shown as `"Could not save " + subject + ": " + message`.
- Escape sits on **Cancel**, once. No `setBean` is offered.

- [x] **Step 1: Write `EditorLifecycleTest`** (extends `BrowserlessTest`; bean: a small class with one required `text`; leaving is a mocked `BeforeLeaveEvent`):

| Test | Asserts |
|---|---|
| `aLoadedForm_isClean` | Save and Reset disabled; `beforeLeave` does not call `postpone()` |
| `aValidChange_enablesSaveAndReset` / `anInvalidChange_enablesResetOnly` | button states |
| `markChanged_countsAsAChange` | `isDirty()`, Save enabled, leaving postponed |
| `saveNeedsTheExtraCondition` | condition false: Save disabled and `save()` returns false without running the step |
| `reset_bringsTheLoadedValuesBack` | field value, the `onReset` action ran, `isDirty()` false |
| `save_writesTheBeanBeforeTheStep` | the step sees the new text; afterwards clean |
| `aFailedSave_keepsTheFormUnsaved` | step throws `IllegalStateException("no connection")`: notification "Could not save the note: no connection", field keeps its text, Save enabled, Reset disabled, leaving postponed; a second `save()` that succeeds makes it clean |
| `thePreSaveCheck_canDeferOrRefuse` | not proceeded: `save()` is false, step not run, still dirty; calling `proceed` later runs it |
| `aSaveThatGoesBack_doesNotAsk` | `onSaved` runs when `isDirty()` is already false |
| `escape_goesBackOnce` | Escape pressed as in `CommandEditorViewRoutingTest`: the back target is asked for exactly once |

- [x] **Step 2: Run it.** `mvn test -Dtest=EditorLifecycleTest` → compile error: `EditorLifecycle` is missing.
- [x] **Step 3: Implement `UserDialogs.showError` and `EditorLifecycle`.** Run again → 11 tests pass.
- [x] **Step 4: Add failing view tests.** `MessageEditorViewRoutingTest` and `LocationEditorViewBrowserlessTest`: `aFailedSave_tellsTheAuthor` (`saveAdventureData` throws; one notification starting "Could not save the message: " / "Could not save the location: "; `beforeLeave` postpones). Both must fail: Location shows nothing today, Message lets the exception escape. Also `savingANewMessageAgainAfterAFailure_storesItOnce`: a save step must be repeatable.
- [x] **Step 5: Migrate the two editors** with this table. Keep a field `binder = lifecycle.binder()`. Remove their `validateSave`/`validateAndSave`, `navigateBack`, `setUpNavigationButtons`, status listener and the two button fields; `beforeLeave` is one line; loading ends in `lifecycle.load(viewModel)`.

| View | Back to | Extra condition | Before saving | After saving | Subject | Reset also |
|---|---|---|---|---|---|---|
| Message | `MessagesMenuView` | – | – | back | the message | preview |
| Location | `LocationsMenuView` | – | – | stay | the location | – |

- [x] **Step 6: Delete `BaseEditorView`** (`grep -rn BaseEditorView src` → nothing) and run `mvn clean test` → all green.
- [x] **Step 7: Docs.** Spec 07: replace "Editor template: `BaseEditorView<T>`" (which claims every editor extends it) with `EditorLifecycle`, and the two other mentions (component table, `CommandListEditorView`). CHANGELOG, *Changed*: behaviour change 1.
- [x] **Step 8: Checkpoint.** Message `refactor: shared editor lifecycle, used by the message and location editors`.

### Task 2: Sound, Picture and Direction editors

**Files:** Modify `view/sound/SoundEditorView.java`, `view/picture/PictureEditorView.java`, `view/direction/DirectionEditorView.java` and their tests.

**Consumes:** `EditorLifecycle`, `UserDialogs.showError` (Task 1).

| View | Back to | Extra condition | Before saving | After saving | Subject | Reset also |
|---|---|---|---|---|---|---|
| Sound | `SoundMenuView` | `hasContent()` | – | stay; Delete enabled | the sound | drop the upload, play button |
| Picture | `PictureMenuView` | stored bytes or an upload | – | stay | the picture | drop the upload, preview |
| Direction | `DirectionsMenuView` (adventure, location); null while nothing is loaded | – | the "Dangerous Destination" question | back | the direction | – |

- A staged upload calls `lifecycle.markChanged()`; `hasPendingUpload` goes. The save step passes `pendingContent` (null if none) and drops the upload as its **last** action, so a failed save keeps it.
- `PictureEditorView.handleUpload` no longer sets `saveButton` itself.
- Deleting a sound from its editor calls `lifecycle.load(...)` before it navigates, so that nobody is asked about a deleted sound.
- `DirectionEditorViewBinderTest` reads the field `binder` by reflection: keep the field.

- [ ] **Step 1: Failing tests.** `DirectionEditorViewTest.aFailedSave_tellsTheAuthor`. Guards, which may pass already: `SoundEditorViewBrowserlessTest` and `PictureEditorViewBrowserlessTest` `aFailedSave_keepsTheUpload` (a second save passes the same bytes to the service); `DirectionEditorViewTest.cancellingTheLoopQuestion_savesNothingAndStaysUnsaved` (`saveAdventureData` never called, leaving postponed).
- [ ] **Step 2: Run them.** The first must fail with "no notification"; note which guards fail today.
- [ ] **Step 3: Migrate the three views.** Run `mvn test -Dtest='Sound*Test,Picture*Test,Direction*Test'` → green.
- [ ] **Step 4: `mvn test`** → green. **Checkpoint:** `refactor: sound, picture and direction editors use the editor lifecycle`.

### Task 3: Item editor and its rules

**Files:** Create `view/item/ItemForms.java`, test `view/item/ItemFormsTest.java`. Modify `view/item/AbstractItemEditorView.java`, test `ItemEditorViewBrowserlessTest`.

**Interfaces — Produces** (package-private, static; bodies move over from the view):

```java
final class ItemForms {
    static ItemData inChosenForm(ItemData anItem, ItemViewModel aModel);
    static void putInto(ItemContainerData aParent, ItemData anItem);          // replaces by id, else appends
    static Optional<String> reasonToKeepHolding(AdventureData anAdventure, ItemData anItem);
    // "it still holds 2 thing(s)" | "1 command(s) use its contents" | empty
}
```

Lifecycle: Back as in today's `navigateBack` (three targets, with the query parameters' origin) · before saving: if "Can hold things" is unticked and there is a reason, `showError("'Can hold things' cannot be unticked because " + reason + ".")` and do not proceed · after saving: back · subject "the item".

- [ ] **Step 1: Failing tests.** `ItemFormsTest`: `tickingHolding_makesAContainerWithTheSameIdAndAttributes`, `unticking_makesAPlainItem`, `anUnchangedForm_isTheSameObject`, `putInto_replacesTheItemInItsPlace`, `putInto_appendsANewItem`, `reasonToKeepHolding_namesTheThingsThenTheCommands`, `anEmptyHolder_mayStop`. `ItemEditorViewBrowserlessTest`: `resetAfterTickingPickedUp_restoresEverything` (type a short description, tick "Can be picked up / Is containable", Reset → the old text, unticked, and the stored `ItemData` unchanged) and `aFailedSave_tellsTheAuthor`.
- [ ] **Step 2: Run them** → `ItemForms` missing. With an empty `ItemForms` stub, the reset test fails with "typed text" still in the field.
- [ ] **Step 3: Implement `ItemForms`, migrate the view**, and remove the checkbox's `writeBeanIfValid` listener. Run `mvn test -Dtest='Item*Test,HeldItem*Test,AllItems*Test'` → green.
- [ ] **Step 4: CHANGELOG**, *Fixed*: Reset in the item editor after ticking "Can be picked up". `mvn test` → green. **Checkpoint:** `refactor: item editor uses the lifecycle; its rules are plain code`.

### Task 4: Command editors and their rules

**Files:** Create `view/command/CommandChains.java`, test `CommandChainsTest.java`. Modify `view/command/AbstractCommandEditorView.java`, `view/command/CommandVariables.java`, `view/workflow/SingleCommandEditorView.java`; tests `CommandEditorViewTest`, `CommandVariablesTest`, `WorkflowTwoEntryEditorViewTest`.

**Interfaces — Produces** (static):

```java
final class CommandChains {
    /** Keeps a known chain and its id; otherwise joins a chain with the same trigger or starts one. @return its id */
    static String put(CommandProviderData aTable, String aChainIdOrNull, CommandData aCommand);
    /** @return the new index; empty if there is no room in that direction or the command is not in the chain */
    static OptionalInt move(CommandChainData aChain, CommandData aCommand, int aDelta);
    /** Drops the chain itself with its last command. @return whether the chain is gone */
    static boolean remove(CommandProviderData aTable, String aChainId, CommandData aCommand);
}
// CommandVariables: the stored variables plus the new ones the command defines; everything else the editors added goes
static Map<String, Integer> keepStoredAndDefined(VariableData someVariables, Map<String, Integer> aStored, CommandData aCommand);
```

| View | Back to | Extra condition | Before saving | After saving | Subject | Reset also |
|---|---|---|---|---|---|---|
| Command | `listView()` (adventure, location, item if any; query parameters) | – | `preconditionActionEditor.validate()` | back | the command | put the stored command into the action editor |
| SingleCommand | `listViewClass`, `routeParameters(null)` | `preconditionActionEditor != null && preconditionActionEditor.validate()` | – | back | "the " + `itemLabel` | same |

- In the command editor the actions are checked only when Save is pressed (checking marks empty fields red); the single-command editor checks them all the time, as today. Keep both.
- The action editor's change callback, moving and deleting a command in the chain call `markChanged()`; both `editorHasChanges` fields go.
- The spec's "save validation of a command provider" needs no class: the binder and the pre-save check cover it.
- `SingleCommandEditorView.persistCommand()` stays as the test seam and returns `lifecycle.save()`. "Save <label>" is set on `buttons().getSave()`; Escape is on the lifecycle's Cancel, so the view's own shortcut on Back must go, or one Escape leaves twice.
- `CommandEditorViewTest` calls `validateSave`, `swivelTheSaveButton` and `deleteCommandFromChain` by reflection, which breaks only at run time. The trigger and delete cases become `CommandChainsTest` cases; what is about the view calls the package-private `deleteCommandFromChain` and a new package-private `boolean save()`. It also reads the fields `cvm` and `commandChainGrid`: keep both names.

- [ ] **Step 1: Failing tests.** `CommandChainsTest`: `put_keepsTheChainWhenTheTriggerChanges`, `put_joinsAChainWithTheSameTrigger`, `put_startsAChainForANewTrigger`, `move_reorders`, `move_stopsAtBothEnds`, `remove_keepsTheSiblings`, `remove_dropsAnEmptyChain`. `CommandVariablesTest.keepStoredAndDefined_dropsNamesOnlyTriedOut`. `CommandEditorViewTest.aFailedSave_tellsTheAuthor`. Guard, passing before and after: `WorkflowTwoEntryEditorViewTest.escape_leavesOnce`.
- [ ] **Step 2: Run them** → `CommandChains` missing.
- [ ] **Step 3: Implement the rules, migrate both views.** Run `mvn test -Dtest='Command*Test,Order*Test,Workflow*Test,Response*Test,SubWorkflow*Test'` → green.
- [ ] **Step 4: `mvn test`** → green. **Checkpoint:** `refactor: command editors use the lifecycle; chain rules are plain code`.

### Task 5: Adventure editor

**Files:** Modify `view/adventure/AdventureEditorView.java`; tests `AdventureEditorViewRoutingTest`, `AdventureEditorViewFontTest`, `AdventureEditorViewWorldMapTest`.

The spec's "risk to check first", as it turned out: the `writeBeanIfValid` calls in the menu buttons have no purpose left (the fields were already written by `setBean` mode), and in buffered mode they would mark the form as clean and silence the guard. All twelve go.

- The view takes Back and Save out of `lifecycle.buttons()` into its own row (Back, Test, Save). It never adds `lifecycle.buttons()` itself to the page (hiding Cancel is not enough: its Escape would leave a second time) and puts Escape on Back.
- `unsavedChanges`, `checkIfSaveAvailable` and `onFieldValueChanged` go. `checkIfTestAvailable` runs in `onRefresh`; "saved" is `!isNewAdventure && !lifecycle.isDirty()`.
- Title: one chain `forField(field).asRequired("You must provide a title.").bind(...)`. Today a second `forField` throws the first away.
- One helper `menuButton(String aText, Class<? extends Component> aView)` replaces the twelve copies and the three button records; order and texts stay.
- Save step: `createAdventure` for a new adventure, then `isNewAdventure = false`; else `accessService.saveAdventureData`. Stay; subject "the adventure".

- [ ] **Step 1: Failing tests** in `AdventureEditorViewRoutingTest`: `openingAnAdventure_leavesSaveDisabled`; `leavingWithAnUnsavedTitle_asks`; `aMenuButton_withUnsavedChanges_asksBeforeLeaving` (edit the title, click "Locations", then call `view.beforeLeave` with a mocked event: it postpones, and the adventure still has its old title); `anEmptyTitle_keepsSaveDisabledAndSaysWhy`; `aFailedSave_tellsTheAuthorAndKeepsTestDisabled`. Guard, passing before and after: `escape_leavesOnce`.
- [ ] **Step 2: Run them** → all fail except the guard.
- [ ] **Step 3: Migrate the view.** Three existing tests expect the adventure to change before Save (`choosingAFont…`, `choosingAPicture…`, `clearingTheField…`): they press Save first, then check the adventure. Then `grep -rn "Key.ESCAPE" src/main/java/com/pdg/adventure/view` finds, among the editors with a lifecycle, only this view's Back.
- [ ] **Step 4: `mvn test`** → green.
- [ ] **Step 5: Docs.** CHANGELOG, *Changed*: behaviour changes 2 and 3. Handbook `docs/handbooks/author/13-tips-and-current-limits.md`: drop "The Adventure Editor does not warn about unsaved edits"; "Most editors warn you" becomes "Every editor warns you". Check handbook 04 for the Save button.
- [ ] **Step 6: Checkpoint.** `refactor: adventure editor uses the lifecycle and asks before leaving`.

### Task 6: `EntityList`, with the Sound and Picture lists

**Files:** Create `view/component/EntityList.java`, test `EntityListTest.java`. Modify `view/sound/SoundMenuView.java`, `view/picture/PictureMenuView.java` and their tests.

**Interfaces — Produces:**

```java
public final class EntityList<T> implements Serializable {
    /** @param aFilter entry and search term (trimmed, lower case); not asked for a blank term */
    public EntityList(Grid<T> aGrid, String aSearchPlaceholder, String aSearchTooltipOrNull,
                      SerializableBiPredicate<T, String> aFilter);
    public Grid<T> grid();
    public TextField searchField();                // 50% wide, search icon, EAGER
    public GridContextMenu<T> contextMenu();       // for what only one view needs

    // menu entries appear in the order of these calls
    public void onOpen(String aLabel, SerializableConsumer<T> anAction);   // menu entry and double-click
    public void addAction(String aLabel, SerializableConsumer<T> anAction);
    public void usages(String aType, SerializableFunction<T, String> aName,
                       SerializableFunction<T, List<? extends TrackedUsage>> aFinder);   // "Find Usage"
    public void onDelete(SerializableConsumer<T> aDelete);      // "Delete"; needs usages(...) first
    public void onBlockedDelete(SerializableBiConsumer<T, Integer> aReaction);  // default: the usages dialog
    public void enableWithSelection(Button aButton);

    public void requestDelete(T anEntry);          // what "Delete" does: blocked, or ask and then delete
    public void showUsages(T anEntry);
    public Optional<T> selected();
    public void setItems(Collection<T> someItems); // keeps the search, clears the selection
}
```

Dialogs come from `ViewSupporter.getConfirmDialog` / `showUsages` with the headers "Delete <Type>" and "<Type> Usage" (type with a capital first letter). All lists to be migrated use exactly these words today; only what they call an entry differs (the `aName` function: the name; messages: the summary; locations: the id).

- [ ] **Step 1: Write `EntityListTest`** (browserless, a record with name and usage count): `theSearch_filtersByTheTrimmedLowerCaseTerm`, `newItems_keepTheSearchAndClearTheSelection` (also: the button from `enableWithSelection` is disabled again), `doubleClick_opensTheEntry`, `deletingAnUnusedEntry_asksFirst` (header "Delete Note", text "Are you sure you want to delete note 'first'?"; the callback runs only after confirming), `deletingAUsedEntry_showsTheUsagesAndDeletesNothing`, `aViewCanReactToABlockedDeleteItself`.
- [ ] **Step 2: Run it** → `EntityList` missing. Implement → 6 tests pass.
- [ ] **Step 3: Add to both list tests** `confirmingDelete_savesTheAdventureBeforeItDeletesTheDocument` (Mockito `InOrder`: `saveAdventureData`, then `delete`). It passes today and must keep passing.
- [ ] **Step 4: Migrate both views.** They keep columns, left side, hint, `formatSize` and the delete callback. `confirmDelete…` and `buildDeleteConfirmDialog` go; a package-private `EntityList<…> list()` replaces them in the tests (`view.list().requestDelete(picture)`, then confirm the one open dialog). The empty `beforeLeave` in `PictureMenuView` goes too.
- [ ] **Step 5: `mvn test`** → green. `diff` the two views with the names swapped: only columns, texts and callbacks may differ. **Checkpoint:** `refactor: shared list behaviour, used by the sound and picture lists`.

### Task 7: Messages, Variables, Locations and All Items lists

**Files:** Modify `view/message/MessagesMenuView.java`, `view/variable/VariablesMenuView.java`, `view/location/LocationsMenuView.java`, `view/item/AllItemsMenuView.java` and their tests.

**Consumes:** `EntityList` (Task 6).

| View | Double-click | Menu, in order | Blocked delete | Next to the piece |
|---|---|---|---|---|
| Messages | edit | Edit, Find Usage, Duplicate, Delete | today's notification | message text on top of the menu |
| Variables | show usages | Find Usage, Delete | today's notification | "Remove unused"; `rows()`, `unusedVariables()`, `deleteVariables()` stay |
| Locations | edit | Edit, Select as start, Find Usage, line, long description, line, Delete | today's notification | `setDynamicContentHandler` for the description; deleting the start location clears it |
| All Items | edit (`from=all-items`) | Edit, Find Usage, line, Delete | – | Delete is `addAction` with `ItemViewSupporter.confirmDeleteItem`, whose rule differs (what it holds, commands only) |

- Grids still come from `GridProvider`. Filters keep their fields: Messages summary and text; Variables name; Locations noun, short description, id; All Items id, adjective, noun, short description, location.
- The views' own replacements for `GridProvider.setFilter` leave that method without callers: check, then delete it together with the commented-out code in `GridProvider`.
- `LocationsMenuView`'s unused `binder` and its empty `beforeLeave` go.

- [ ] **Step 1: Failing test** `MessagesMenuViewTest.theNumberOfMessages_isShown` ("Total messages: 2", also after a search). It fails today with an empty text. For Messages, Variables and Locations `aUsedEntry_isNotDeletedAndSaysWhy`: for Variables and Locations with today's exact text, so it passes before and after; for Messages without the two typos ("still referenced", "time(s). Please"), so it fails first.
- [ ] **Step 2: Migrate one view at a time**, running its tests after each.
- [ ] **Step 3: `mvn test`** → green.
- [ ] **Step 4: Docs.** Spec 07: a section on `EntityList` and which lists use it. CHANGELOG, *Fixed*: the number of messages; the typos; the picture's name in its usage dialog. **Checkpoint:** `refactor: message, variable, location and item lists share the list behaviour`.

### Task 8: Word rules out of `WordEditorDialogue`

**Files:** Create `view/vocabulary/WordRules.java`, test `WordRulesTest.java`. Modify `view/vocabulary/WordEditorDialogue.java`, test `WordEditorDialogueTest`.

**Interfaces — Produces** (static):

```java
final class WordRules {
    static boolean isSingleWord(String aText);                       // one word of Unicode letters, trimmed
    static boolean isTaken(VocabularyData aVocabulary, String aText, Word anEditedOrNull); // its own text is not taken
    static boolean isCircular(Word aWord, Word aSynonym);
    /** Why the word cannot be changed like this: the wildcard noun, a circular synonym. Today's texts. */
    static Optional<String> problemWith(Word aWord, String aText, Word aSynonymOrNull, Word.Type aType);
    /** Applies the edit, pointing at the synonym's root. @return the words that now point at a synonym instead of a root */
    static List<Word> apply(VocabularyData aVocabulary, Word aWord, String aText, Word aSynonymOrNull, Word.Type aType);
    static void pointTo(Collection<Word> someWords, Word aRoot);     // synonym and type
}
```

- The dialogue checks `problemWith` **before** it changes anything, so the "re-add the word" step goes.
- `apply` throws `IllegalArgumentException("Word not found: …")` for a word that is not in the vocabulary, as today.
- `WordEditorDialogueTest` sets `editType` and `currentWord` by reflection: keep the fields. Its three `hasCircularReference` tests move to `WordRulesTest`.

- [ ] **Step 1: Write `WordRulesTest`:** `isSingleWord_acceptsLettersOnly` (parameterised: `"sword"`, `"Schlüssel"`, `" lamp "` yes; `""`, `"50%"`, `"two words"`, `"a1"`, `"it's"` no), `aWordMayKeepItsOwnText`, the three circular cases, `theWildcardNoun_mustStayWhatItIs`, `apply_pointsAtTheRootOfTheSynonym`, `apply_returnsTheWordsThatPointedAtTheEditedOne`, `pointTo_alsoGivesTheType`, `aProblem_leavesTheVocabularyUnchanged`.
- [ ] **Step 2: Run it** → `WordRules` missing. Implement, switch the dialogue over, then `mvn test -Dtest='Word*Test,Vocabulary*Test'` → green.
- [ ] **Step 3: `mvn test`** → green. **Checkpoint:** `refactor: word rules are plain code`.

### Task 9: Split `AdventureRunView`

**Files:** Create `view/adventure/PictureDisplay.java`, `view/adventure/RunTakeover.java`, tests `PictureDisplayTest.java`, `RunTakeoverTest.java`. Modify `view/adventure/AdventureRunView.java`.

**Interfaces — Produces** (package-private):

```java
/** The former picture container itself (a Div with the picture and the overlay layer), so the page does not change. */
class PictureDisplay extends Div {
    interface CellListener extends Serializable { void clicked(int aColumn, int aRow); }
    PictureDisplay(CellListener aListener);
    /** Shows the picture with its overlays; hidden if the picture is not among the given ones. Unchanged: does nothing. */
    void show(String aPictureIdOrNull, List<PictureOverlayData> someOverlays, Map<String, PictureData> somePictures);
    void clear();
    void clickAt(double anOffsetX, double anOffsetY, double aBoxWidth, double aBoxHeight,
                 double aNaturalWidth, double aNaturalHeight);      // reports a cell only inside the drawn picture
}
class RunTakeover implements Serializable {
    RunTakeover(SerializableRunnable aTakeOver, SerializableRunnable aBack);
    void offer(boolean isViewAttached);    // opens the dialog now, or remembers it for viewAttached()
    void viewAttached();
}
```

- `FIT_OVERLAY_LAYER`, the event-data constants, `streamOf` and `showOverlays` move to `PictureDisplay`. It never sees `GameContext`.
- `takeOverRun()` stays in the view, which owns session, input and sounds; it is the `aTakeOver` callback.
- The view's `handlePictureClick(six doubles)` stays and passes on to `clickAt`, because the tests call it. "No session or input disabled → ignore" stays in the view's listener.
- The commented-out code in `handleSubmit` and `renderNarratorLines` and the unused `NARRATOR` go.

- [ ] **Step 1: Failing tests.** `PictureDisplayTest`: `anUnknownPicture_hidesTheDisplay`, `overlaysFillTheirCells` (percentages for column 2, row 3, size 2 × 1), `anOverlayWithoutItsPicture_isSkipped`, `theSamePictureAgain_changesNothing` (same image component and source), `aClickInTheMargin_isNotReported`, `clear_showsTheNextPictureAfresh`. `RunTakeoverTest`: `offeredBeforeAttach_opensOnAttachOnce`, `offeredWhileAttached_opensNow`, `confirmAndBack_callTheirAction`.
- [ ] **Step 2: Run them** → classes missing. Implement and switch the view; `AdventureRunViewTest` stays unchanged and green.
- [ ] **Step 3: `mvn test`** → green. **Checkpoint:** `refactor: picture display and run takeover out of the run view`. In Safari: a picture with overlays, a click on it, a resized window, a game started in a second tab.

### Task 10: Split `ViewSupporter`; finish the docs

**Files:** Create `view/support/AdventureContents.java`, `DescriptionTexts.java`, `ViewHints.java`; extend `UserDialogs.java`. Delete `ViewSupporter.java`; split `ViewSupporterTest` the same way. Update all callers.

Method names and signatures stay:

| Class | Methods |
|---|---|
| `AdventureContents` | `getItemLocationPairs`, `collectAllItems`, `collectAllContainers`, `collectAllLocations`, `containerLabel` |
| `DescriptionTexts` | `formatDescription` (5 overloads), `getDescriptionText` (2), `getLocationsShortedDescription` (2), `getWordText`, `formatId` (2), `MAX_TEXT_IN_GRID`, `MAX_ID_LENGTH` (both become `final`) |
| `ViewHints` | `doubleClickEditHint`, `doubleClickHint`, `enableIfStartable`, `NO_START_LOCATION_TEXT`, `setSize`, `getCurrentUser` |
| `UserDialogs` | `getConfirmDialog`, `showUsages`, `showError` |
| deleted | `bindField` (4 overloads), `setWord`, `getWord`, `populateStartLocation` |

- [ ] **Step 1: Prove the deleted methods unused:** `grep -rnE "bindField|populateStartLocation|ViewSupporter[.:]+(set|get)Word\b" src` → only `ViewSupporter.java` itself.
- [ ] **Step 2: Move the methods and rewrite the callers with a script** that maps `ViewSupporter.<name>` and `ViewSupporter::<name>` to the new class and fixes the imports. Then `grep -rn ViewSupporter src` finds only `ItemViewSupporter`.
- [ ] **Step 3: `mvn clean test`** → green.
- [ ] **Step 4: App start** on `adventures_e2e` (port 8080 free, own process only): log without errors, `/login` answers 200. Stop it, drop the database.
- [ ] **Step 5: Docs.** Specs 02, 07, 08, 09 (`grep -rn "ViewSupporter\|BaseEditorView" docs/specs`); in spec 07 also drop the deleted `LocationProvider` from the file list. Outside git, after a backup to `.superpowers/logs/agents-backup/before-view-blocks/`: `../AGENTS-views.md` (how to build an editor and a list view now; its table says Cancel stays in the view, but it goes back and asks), `../AGENTS-overview.md`, `../AGENTS-testing.md`.
- [ ] **Step 6: Checkpoint.** `refactor: split ViewSupporter by theme; docs`. Then the final whole-branch review.

## What to check in Safari

| After task | Check |
|---|---|
| 1, 2 | Change something, then Back → Cancel → Back: asked both times. Save: not asked. Escape leaves once. |
| 3, 4 | An item with "Can hold things"; a command with two actions: move, delete, save, Reset |
| 5 | Change the title, click Locations: asked. Test is greyed out until saved. |
| 6, 7 | Search, delete an unused entry, try to delete a used one, right-click menus |
| 8 | Turn a word that has synonyms into a synonym: "Update All" |
| 9 | Picture with overlays, click, resize; the same game in a second tab |

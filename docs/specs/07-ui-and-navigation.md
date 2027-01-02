# 07 — UI and Navigation

## Purpose

This chapter documents the **Vaadin view tree**: every routed page, the
layout each one lives inside, the role required to reach it, the reusable
components that authoring views compose, and the conventions for
view-models, validation, and navigation. The product capabilities exposed
by the UI are described in
[`02-functional-requirements.md`](02-functional-requirements.md); the
authentication wiring is in
[`06-security-and-access-control.md`](06-security-and-access-control.md).

## Top-level shape

The application is a **single-page Vaadin Flow app** rendered by Spring Boot.
There is one top-level `AppShellConfigurator` (`AdventureBuilderServer`),
one root entry point (`RootView`), and a small family of `AppLayout`
subclasses that frame each functional area with a header and drawer.

```
AppShell: AdventureBuilderServer (@PWA Adventure Builder)
   ├── RootView ("/", anonymous) — dispatcher
   ├── LoginView ("/login", anonymous) — login form
   ├── LogoutView ("/logout", any authenticated)
   ├── AboutView ("/about", anonymous)
   │
   └── AdventureAppLayout (base @PermitAll)
        ├── AdventuresMainLayout — used by adventure / admin / about / dashboards,
        │                          the Player library, AdventureRunView (Test/Run),
        │                          and SystemMessagesView
        ├── LocationsMainLayout  — used by location / map editors
        ├── ItemsMainLayout      — used by item editors
        ├── DirectionsMainLayout — used by direction editors
        ├── CommandMainLayout    — alternative for commands menu (see route table)
        ├── MessagesMainLayout   — used by message editors
        ├── VocabularyMainLayout — used by vocabulary editors
        └── WorkflowMainLayout   — used by WorkflowOneEditorView, WorkflowTwoEditorView and ResponsesEditorView
```

The drawer always carries: **About** (all users), **Dashboard** (ADMIN /
AUTHOR — links to `AdminDashboardView` or `AuthorDashboardView`), **Library**
(AUTHOR without ADMIN, and PLAYER — links to `PlayerLibraryView`), **Logout**
(all). Sub-layouts add a section icon and image to brand the area.

The layout JS shim in `AdventureAppLayout.createDrawer` highlights the active
drawer entry by matching `window.location.pathname` against every
`vaadin-side-nav a` element on each `vaadin-router-location-changed` event;
this is a workaround for the lack of an out-of-the-box `aria-current` mark in
Vaadin's `SideNav` at the time of writing.

The drawer's `SideNav` replaces the browser-history entry instead of adding one when an
entry is clicked (see [Browser history](#browser-history)).

## Route × role matrix

This is the canonical list of routed views with their `@Route` value, layout,
and role gate. Routes containing `:adventureId`, `:locationId`, etc. use
Vaadin's `@RouteParameter` matching; the parameter names are centralised in
`view/support/RouteIds`. `@RouteAlias` entries are listed underneath their
primary route.

| Route | View | Layout | Role |
|-------|------|--------|------|
| `""` | `RootView` | none | anonymous (dispatcher) |
| `login` | `LoginView` | `autoLayout=false` | anonymous |
| `logout` | `LogoutView` | none | `@PermitAll` |
| `about` | `AboutView` | `AdventuresMainLayout` | anonymous |
| `admin/dashboard` | `AdminDashboardView` | `AdventuresMainLayout` | `ROLE_ADMIN` |
| `admin/users` | `UserManagementView` | `AdventuresMainLayout` | `ROLE_ADMIN` |
| `admin/adventures/assignments` | `AdventureAssignmentView` | `AdventuresMainLayout` | `ROLE_ADMIN` |
| `author/dashboard` | `AuthorDashboardView` | `AdventuresMainLayout` | `ROLE_AUTHOR` |
| `author/adventures` | `AdventuresMenuView` | `AdventuresMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/edit` | `AdventureEditorView` | `AdventuresMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/new` | `AdventureEditorView` | `AdventuresMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/test` | `AdventureRunView` | `AdventuresMainLayout` | `ROLE_AUTHOR`, `ROLE_PLAYER` |
| ↳ alias `player/library/:adventureId/run` | `AdventureRunView` | `AdventuresMainLayout` | `ROLE_AUTHOR`, `ROLE_PLAYER` |
| `author/adventures/:adventureId/workflow2` | `WorkflowTwoEditorView` (Workflow II) | `WorkflowMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/responses` | `ResponsesEditorView` | `WorkflowMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/workflow1` | `WorkflowOneEditorView` (Workflow I) | `WorkflowMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/subworkflows` | `SubWorkflowsMenuView` (Sub-workflows) | `WorkflowMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/subworkflows/:subWorkflowId` | `SubWorkflowEditorView` | `WorkflowMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/subworkflows/:subWorkflowId/:commandId/edit` | `SubWorkflowEntryEditorView` | `WorkflowMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/subworkflows/:subWorkflowId/new` | `SubWorkflowEntryEditorView` | `WorkflowMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/system-messages` | `SystemMessagesView` | `AdventuresMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/locations` | `LocationsMenuView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/locations` | `LocationsMenuView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/locations/:locationId/edit` | `LocationEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/locations/new` | `LocationEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/map` | `LocationMapView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/items` | `AllItemsMenuView` | `ItemsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/locations/:locationId/items` | `ItemsMenuView` | `ItemsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/items/:itemId/edit` | `ItemEditorView` | `ItemsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/items/new` (`?in=<container id>`: where the item goes; without it, it is not placed) | `ItemEditorView` | `ItemsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/items/:itemId/orders` | `OrdersMenuView` | `AdventuresMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/items/:itemId/orders/:commandId/edit` | `OrderEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/items/:itemId/orders/new` | `OrderEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/items/:itemId/contents` (`:itemId` = the holder) | `ItemContentsMenuView` | `ItemsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/locations/:locationId/directions` | `DirectionsMenuView` | `DirectionsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/locations/:locationId/direction/:directionId/edit` | `DirectionEditorView` | `DirectionsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/locations/:locationId/direction/new` | `DirectionEditorView` | `DirectionsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/locations/:locationId/commands` | `CommandsMenuView` | `AdventuresMainLayout` (note: not `CommandMainLayout` — see Known gaps) | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/items/:itemId/commands` | `CommandsMenuView` | `AdventuresMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/locations/:locationId/commands/:commandId/edit` | `CommandEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/locations/:locationId/commands/new` | `CommandEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/items/:itemId/commands/:commandId/edit` | `CommandEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/items/:itemId/commands/new` | `CommandEditorView` | `LocationsMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/messages` | `MessagesMenuView` | `MessagesMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/messages/:messageId/edit` | `MessageEditorView` | `MessagesMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/messages/new` | `MessageEditorView` | `MessagesMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/variables` | `VariablesMenuView` | `VariablesMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/pictures` | `PictureMenuView` | `PicturesMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/pictures/:pictureId/edit` | `PictureEditorView` | `PicturesMainLayout` | `ROLE_AUTHOR` |
| ↳ alias `author/adventures/:adventureId/pictures/new` | `PictureEditorView` | `PicturesMainLayout` | `ROLE_AUTHOR` |
| `author/adventures/:adventureId/vocabulary` | `VocabularyMenuView` | `VocabularyMainLayout` | `ROLE_AUTHOR` |
| `player/library` | `PlayerLibraryView` | `AdventuresMainLayout` | `ROLE_PLAYER` |

The role hierarchy (`ROLE_ADMIN > ROLE_AUTHOR > ROLE_PLAYER`) means an admin
can reach every route, an author every author + player route, and a player
only player routes.

**`AdventureRunView`'s three logical origins, two physical routes.** The
table above shows its `@Route` (`…/test`) and `@RouteAlias` (`player/library/:id/run`),
but a third origin — `AdventuresMenuView`'s "Run Adventure" button — reuses
the *first* route template with a `?from=menu` query parameter instead of a
third mapping,
because Vaadin's outbound URL generation for class-based `navigate(...)`
calls can't disambiguate between two templates with an identically-shaped
`:adventureId` parameter (it always resolves to the primary `@Route`).
Callers navigate via literal path strings from the static
`AdventureRunView.editorTestPath(id)` / `.menuRunPath(id)` /
`.libraryRunPath(id)` helpers instead of `navigate(AdventureRunView.class, …)`
— incoming route *matching* does correctly consider aliases, so this only
affects outbound link generation. The view's own `beforeEnter` resolves
which of the three origins sent it here (from the path prefix and the
query parameter) and uses that to decide both its `HasDynamicTitle` value
(`"Test: …"` for the two author origins, `"Playing: …"` for the library
origin) and where its **Back** button returns to.

## Layouts

All authoring layouts extend `AdventureAppLayout` (`view/component/`), which
is the base `@PermitAll` AppLayout. Common behaviour:

- `createHeader(title)` — adds a `DrawerToggle`, the brand image
  (`images/adventure.png`, 30 px), and an `H2` title.
- `createDrawer(name)` — adds an `H1` brand and a `SideNav` with the standard
  *About / Dashboard / Logout* entries; the `SideNav` runs
  `HistoryNavigation.DRAWER_REPLACE_SCRIPT` so its links replace the history entry.
- `extendDrawer(...)` — hook for sub-layouts to add their own `SideNavItem`s.
- `afterNavigation(...)` — picks up the routed view's title (either via
  `@PageTitle` or `HasDynamicTitle.getPageTitle()`) and writes it into the
  header.

Each functional area has a thin sub-layout that brands the drawer with a
themed image:

| Sub-layout | Brand image | Extra nav |
|------------|-------------|-----------|
| `AdventuresMainLayout` | `images/adventure.png` | (Dashboard / About / Logout only) |
| `LocationsMainLayout` | `icons/maps.gif` | (none) — "The World" is a button on `LocationsMenuView`, not a drawer entry |
| `ItemsMainLayout` | `icons/treasure.gif` | (none) |
| `DirectionsMainLayout` | `icons/path.gif` | (none) |
| `CommandMainLayout` | `icons/to-do-list.gif` | (none) — note: `CommandsMenuView` currently uses `AdventuresMainLayout` instead |
| `MessagesMainLayout` | `icons/scroll-with-quill.gif` | (none) |
| `PicturesMainLayout` | (none — drawer titled "Pictures" only) | (none) |
| `VocabularyMainLayout` | `icons/grammar.gif` | (none) |
| `WorkflowMainLayout` | `icons/to-do-list.gif` | (none) — used by `WorkflowTwoEditorView` (Workflow II) and `ResponsesEditorView` |

`AdventuresMainLayout.checkIfUserWantsToLeavePage(event, hasChanges)` is the
shared unsaved-change guard called by every editor's `beforeLeave(...)`.

## Browser history

Authors move between views a lot, so views must not add a browser-history entry for every hop
(`view/support/HistoryNavigation`, `HistoryNavigationInitializer`):

- A client script, started once per UI by the `HistoryNavigationInitializer`
  (`VaadinServiceInitListener`), records `history.state.idx → path` in `sessionStorage`
  (`adventure-nav-trail`) on every `vaadin-navigated`. That is the only way to know the browser's
  previous entry; the server never sees it. It offers `window.adventureTrail.stepBackTo(parent)`.
- **BACK buttons** (and their Escape shortcut) call
  `HistoryNavigation.navigateUp(Parent.class, params, hasUnsavedChanges)` instead of
  `UI.navigate`. The server asks the browser to `stepBackTo` the parent's path; the browser steps
  back (`history.back()`) only when the previous entry is that path, and otherwise the server falls
  back to the plain `ui.navigate` (after a refresh, a deep link, or an error answering). Editors pass
  the same condition their `beforeLeave` guard uses; menus pass nothing.
- **With unsaved changes `navigateUp` always navigates normally.** After one Cancel on the
  "uncommitted changes" prompt Flow silently ignores further client-side navigations (browser Back,
  `history.back()`, drawer links), while a server-side `ui.navigate` keeps prompting. A history step must
  never be what leaves a dirty view.
- **Drawer links** replace the current entry: `DRAWER_REPLACE_SCRIPT` sets the `SideNav`'s `onNavigate`
  hook to dispatch `vaadin-navigate` with `replace: true`; modifier clicks (new tab) keep their default.
  After a drawer switch the browser's Back button therefore does not return to the view that was left.
- Drill-down (menu → editor, double-click or button) stays a normal `ui.navigate`, which pushes an entry.
- `LocationMapView`'s **Back** button (below the picture, no Escape shortcut because Escape closes the
  map's dialogs) uses `navigateUp(LocationsMenuView.class, …)`.
- **The item editor returns to the list it was opened from.** `AllItemsMenuView` opens `ItemEditorView` (double-click,
  **Edit**, **Create Item**) with the query parameter `from=all-items`; **Back**, **Cancel**, Escape and **Save** then
  go to `AllItemsMenuView`. Without the parameter (opened from `ItemsMenuView`, or an editor URL without it) they go
  to the list the item is in: its location's `ItemsMenuView`, its holder's `ItemContentsMenuView`, or
  `AllItemsMenuView` for an item in the pocket or one that is not placed. The editor hands its query parameters to **Manage Commands**; `CommandsMenuView`
  and `CommandEditorView` do not read them but pass them on and back
  (`navigateUp(parent, params, query, unsavedChanges)`), so the origin survives the round trip, a refresh, and a way
  back that is a new navigation. A history step restores them by itself, as only the path is compared. Leaving through
  the drawer drops them.

- **Items that hold things.** `ItemContentsMenuView extends ItemsMenuView` lists a holder's items; a held item is
  edited on the ordinary `items/:itemId/edit`.
- **An item's address does not name its location.** The editor, contents, commands and orders of an item sit below
  `items/:itemId` (`RouteIds.item`) and find the item wherever it is (`ItemTree.find`): in a location, in another item,
  in the pocket or not placed. So the addresses survive a move. An unknown item, or an unknown container in `in`,
  forwards to `AllItemsMenuView` with a message. The editor shows where the item is in the read-only field
  **Starts in**.
- `@RouteAlias` is inherited, so a routed view must not be subclassed. That is why `CommandsMenuView`/`OrdersMenuView` extend
  `AbstractCommandsMenuView`, and `CommandEditorView`/`OrderEditorView` extend `AbstractCommandEditorView`.

## Editors: `EditorLifecycle<T>`

An editor view is a plain layout. It *owns* an `EditorLifecycle<T>` (in `view/component/`) for everything around its
form, instead of inheriting it. The message, location, sound, picture, direction, item, command (the command chain editors `CommandEditorView` and `OrderEditorView`, and `SingleCommandEditorView` with its Workflow I, Response and sub-workflow entry editors) and adventure editors use it. `CommandListEditorView` (with `WorkflowOneEditorView`, `WorkflowTwoEditorView`, `ResponsesEditorView`, `SubWorkflowEditorView`) and `SystemMessagesView` are lists without a form and do not use it.
In the command chain editors the precondition/action editor works on copies (`EditingCopy`); the edited rows of a command stay with it while the author selects, moves or deletes other commands of the chain, are all written on Save (with the variables they name), and are dropped by Reset. Save hands the stored command copies of the rows, so an edit after a failed save waits for the next save.
Moving and deleting change the chain in memory at once; Reset restores the chain's commands and their order (also a chain that is gone with its last command) as they were when the view was entered, or as the last failed save wrote them. A command of an item always shows the item's own noun and adjective: a new trigger starts with them, and they are set again whenever the form is refilled. A staged sound or picture upload counts as
a change (`markChanged()`) and is dropped only once the save has succeeded, so a failed save keeps it.
The adventure editor shows only Back and Save of `buttons()`, in its own row with Test, and puts Escape on Back; it
never adds the four-button row, whose Cancel would leave a second time. Its twelve menu buttons simply navigate, so
leaving through them asks too; they are disabled until a new adventure was saved once, as they open the stored one.

| The view does | With |
|---|---|
| bind its fields | `binder()` (always buffered: `readBean`/`writeBean`) |
| place the buttons | `buttons()`, a `ResetBackSaveView` |
| say where Back leads | `onBack(() -> new BackTarget(Parent.class, parameters[, query]))` |
| say how to store the bean | `onSave(step)`; the bean already holds the form's values |
| optional: act after a save or a reset | `onSaved(…)`, for example `lifecycle::back`; `onReset(…)` |
| optional: ask a question before saving | `checkBeforeSave(proceed -> …)`: call `proceed` now, later or never |
| optional: require more than valid fields | `alsoValidWhen(…)`, then `refresh()` when it changes |
| optional: report a change the binder does not see | `markChanged()` |
| load in `beforeEnter` | `load(bean)` |
| delegate `beforeLeave` | `beforeLeave(event)` |

What every such editor then does:

1. **Save** is enabled while there are unsaved changes and the form is valid, **Reset** while there are changes.
2. **Back** calls `HistoryNavigation.navigateUp` with the unsaved state. **Cancel** clicks Back, and Escape clicks
   Cancel, so all three ask before unsaved changes are lost.
3. **Saving** validates, runs the pre-save check, writes the bean, runs the save step and is clean afterwards.
4. **A failed save** is logged and shown as "Could not save the …: <message>". The form still counts as unsaved:
   Save can be pressed again and leaving asks. Reset is off then, because the bean already holds the new values; after
   a further change it goes back to those. A save step must therefore be repeatable. A view that swaps its bean while
   editing uses `replaceBean(bean)`, which, unlike `load`, keeps the form unsaved after a failed save.

`ResetBackSaveView` (`view/component/`) is a `Composite<HorizontalLayout>`
containing the four buttons in fixed order: **Cancel, Reset, Back, Save**.

## Lists: `EntityList<T>`

A list view of an adventure's things (sounds, pictures, messages, variables, locations, all items) *owns* an
`EntityList<T>` (in `view/component/`). It is not a layout: the view builds the grid and its columns (often from
`GridProvider`), hands it over, and places `grid()` and `searchField()` where it wants them.

| The view does | With |
|---|---|
| hand over the grid and the search | `new EntityList<>(grid, placeholder, tooltipOrNull, (entry, term) -> …)`; the term is trimmed and lower case, and a blank term shows everything |
| open an entry (menu entry and double-click) | `onOpen("Edit", entry -> …)` |
| add a menu entry | `addAction(label, entry -> …)`; entries appear in the order of the calls; `contextMenu()` for lines and the like |
| offer "Find Usage" | `usages("sound", nameOf, usageFinder)`: the dialog is headed "Sound Usage: <name>" |
| offer "Delete" | `onDelete(entry -> …)` after `usages(…)`: a used entry shows the usages dialog (or what `onBlockedDelete((entry, count) -> …)` does instead), an unused one asks "Delete Sound" first |
| keep a button in step with the selection | `enableWithSelection(button)`; `selected()` |
| fill or refill the list | `setItems(entries)`: the search stays, the selection is cleared |

Which list does what:

| List | Double-click | Menu | Blocked delete |
|---|---|---|---|
| Sounds, Pictures | edit | Edit, Find Usage, Delete | the usages dialog |
| Messages | edit | (the message text,) Edit, Find Usage, Duplicate, Delete | a notification |
| Variables | the usages | Find Usage, Delete | a notification |
| Locations | edit | Edit, Select as start, Find Usage, (the long description,) Delete | a notification |
| All Items | edit | Edit, Find Usage, Move to…, Delete | Lists `ItemTree.all` with a **Starts in** column; **Create in** offers `ItemPlacement.places`, *Not placed* first and preselected. Delete is an `addAction` with the item's own rule (`ItemViewSupporter.confirmDeleteItem`) |

A location's items and an item's contents (`ItemViewSupporter`) have the same menu as All Items. **Move to…** opens
`MoveItemDialog`: it offers `ItemPlacement.destinations`, names the reason if the place refuses the item (full, or
nested too deep), moves the item with what it holds, and saves at once. If saving fails, the item goes back.

## Reusable components

`view/component/`:

| Class | Role |
|-------|------|
| `AdventureAppLayout` | Base layout. Adds the standard header + drawer; auto-updates the title on navigation. |
| `EditorLifecycle<T>` | Everything around an editor's form (above). |
| `EntityList<T>` | Search, menu, double-click, usages and delete of a list (above). |
| `ResetBackSaveView` | Standard Cancel / Reset / Back / Save button bar. |
| `VocabularyPicker` | `ComboBox<Word>` extension. Configurable populate from a vocabulary; renders `Word.text`. |
| `VocabularyPickerField` | Convenience subclass with `(label)` and `(label, tooltip)` constructors; the view populates it, in command and condition editors with root words only. The editors of the Noun2, Adjective2, Preposition and Adverb conditions offer the stored word as well, even if it has become a synonym. |
| `AdventureGrid` / `GridFactory` | Shared grid set-up so every menu view has consistent column widths and selection behaviour. |
| `NavigationHelper` | Static utilities for assembling typed `RouteParameters` and routing back from an editor. |

`view/support/`:

| Class | Role |
|-------|------|
| `AdventureContents` | What an adventure holds, for lists and pickers: `collectAllItems(AdventureData)`, `collectAllContainers(AdventureData)` (pocket, location containers, items that hold things, placed or not), `collectAllLocations(AdventureData)`, `containerLabel(adventure, container)` ("your pocket", the location, or "Contents of …"). |
| `DescriptionTexts` | How grids write things: `formatDescription` (location, item, command, `Describable`, `DescriptionData`; cut to `MAX_TEXT_IN_GRID = 32` with "..."), `getDescriptionText`, `getLocationsShortedDescription`, `getWordText`, `formatId` (cuts ids to `MAX_ID_LENGTH = 26`). Both constants are `final`. |
| `ViewHints` | Small things every view uses: `doubleClickEditHint()` / `doubleClickHint(action)`, `enableIfStartable(button, startable, tooltip)` with `NO_START_LOCATION_TEXT`, `setSize(grid)` (full size, at least 640 × 500 px, at most 640 px high) and `getCurrentUser()` (throws without a security context). |
| `UserDialogs` | Messages and questions that look the same everywhere: `showError(message)`, the standard delete question `getConfirmDialog(header, type, name)` and the usage list `showUsages(header, type, name, usages)`. |
| `RouteIds` | Enum mapping logical route parameter names → string keys: `ADVENTURE_ID`, `LOCATION_ID`, `COMMAND_ID`, `DIRECTION_ID`, `MESSAGE_ID`, `PICTURE_ID`, `ITEM_ID`. |
| `GridProvider` | Builds a grid with the hidden Id and the Short Description columns, plus column and listener helpers. |
| `TrackedUsage` | Interface for usage trackers (see below). |

## Usage trackers

Authoring requires showing where a vocabulary word, location, item, or
message is referenced — both for context and to refuse deletion when in use.
The pattern is uniform: a `*UsageTracker` aggregates references across the
adventure and surfaces them via `UserDialogs.showUsages(...)`.

| Tracker | Tracks |
|---------|--------|
| `WordUsageTracker` (`view/vocabulary/`) | Words that name this word as their synonym; commands (verb, adjective, noun) anywhere a command can live (see below); item, location and direction descriptions, including items in containers, in the pocket and not placed; and the Noun2, Adjective2, Preposition and Adverb conditions, which hold a word's text and count for the word with that text and type (case ignored). |
| `LocationUsageTracker` (`view/location/`) | The starting location, directions leading to a location, and — anywhere a command can live (see below) — `MovePlayerAction`s to it, Move Item, List At and Create actions that name its item container, and Player At and Item At conditions. What lives in the location itself (its commands, exits, items) does not count: it is deleted with it. |
| `ItemUsageTracker` (`view/item/`) | A location holding the item, and actions that name it (Take, Drop, Wear, Remove, Move Item, Create, Destroy, Light, Describe) anywhere a command can hold actions (see below). The item's own commands do not count: they are deleted with it. Preconditions that name an item (Carried, Here, Worn, Item At, also inside a Not) count as well. |
| `VariableUsageTracker` (`view/variable/`) | Actions that name a variable (Set, Increment, Decrement, Add, Subtract, Random, Print, Diagnose) and Equals, Greater than, Less than and Same conditions (also inside a Not), anywhere a command can live (see below). `findAllUsages` does one pass for all variables. |
| `PictureUsageTracker` (`view/picture/`) | A location's default picture, the adventure's world map, and `PictureAction`s and `OverlayAction`s anywhere a command can hold actions (see below). |
| `MessageUsageTracker` (`view/message/`) | Message and Msg actions referencing a message by its id, anywhere a command can hold actions (see below). Msg actions count since December 2026; before, a message used only by a Msg could be deleted. |
| `SubWorkflowUsageTracker` (`view/workflow/`) | The Call actions that name a Sub-workflow, anywhere a command can hold actions (see below). Calls from the table's own entries do not count: they are deleted with it. |

`MessageUsageTracker`, `PictureUsageTracker`, `ItemUsageTracker`,
`LocationUsageTracker`, `WordUsageTracker`, `VariableUsageTracker` and `SubWorkflowUsageTracker` share one traversal, `view/support/ActionScanner`, which
finds every action (`scan`), precondition (`scanConditions`, also those inside
a Not), command (`scanCommands`) or reference (`scanReferences`) in the eight places a command can live: a location's own commands, its exits, items lying
in a location (including items nested in containers), items in the player's
pocket, items that are not placed, the Workflow I, Workflow II and Response lists, and the Sub-workflows. An item reachable
twice is visited once, and an unresolved (`null`) item is skipped. Each usage
names its source, e.g. `Item 'brass key' in 'Hall'`, `Direction 'north' in
'Hall'`, `Item 'torch' (in pocket)`, `Item 'ghost' (not placed)`, `Workflow I entry` or `Sub-workflow 'wizard moves' entry`. What an action or condition points at comes from the data itself:
`references()` (see 03-domain-model) gives kind and key, and `scanReferences` pairs each reference with the usage
label of the type's editor entry (`ActionEditorRegistry.usageLabel` / `ConditionEditorRegistry.usageLabel`, e.g.
`Move Item Action`) and its context (`Action #2`, `Condition #1`). A Not is not listed itself; its wrapped
condition is. The trackers filter by kind and key: ITEM for the item tracker, CONTAINER for both the item and the
location tracker, LOCATION, VARIABLE, MESSAGE, PICTURE, SOUND, SUB_WORKFLOW, and the four word kinds (matched by
text and type) for the word tracker. Action references come before condition references, each in the order the
commands are found; so a picture's Picture and Overlay usages are now listed in that order, mixed, not first all
Pictures and then all Overlays. The item and location trackers leave out what is deleted together
with the object (an item's own commands; a location's commands, exits and
items).

A delete attempt that finds a non-empty usage list MUST refuse the delete
and present the usages in a `Dialog`.

## View model pattern

Authoring views bind to a *view model* — a small POJO matching the form's
shape — rather than to the raw `*Data` document. Existing view models:

| ViewModel | View |
|-----------|------|
| `LocationViewModel` | `LocationEditorView` |
| `ItemViewModel` | `ItemEditorView` |
| `DirectionViewModel` | `DirectionEditorView` |
| `CommandViewModel` | `CommandEditorView` |
| `MessageViewModel` | `MessageEditorView` |

Each view model exposes only the fields the form binds to. The editor's
`save()` translates `viewModel → *Data` (or directly mutates the bound
`*Data`) and calls the appropriate service.

## Adapters

Some Vaadin components (`ComboBox`, `Grid` row renderers) need a flat
"display" object rather than a deeply nested `*Data`. Adapters in each domain
folder bridge the gap:

| Adapter | Purpose |
|---------|---------|
| `LocationDescriptionAdapter` | Flattens `LocationData` for grid rendering. |
| `DirectionDescriptionAdapter` | Same for directions. |
| `CommandDescriptionAdapter` | Flattens `CommandDescriptionData` for inline grid editing. |
| `MessageDescriptionAdapter` | Same for messages. |
| `DescribableWordAdapter` | Bridges `Word` for `Describable`-aware components. |
| `ItemRow` | An item with the place it starts in, for the rows of `AllItemsMenuView`. |

## Validation feedback

The contract from [`02-functional-requirements.md` § Validation feedback](02-functional-requirements.md#validation-feedback) is:

| Severity | Mechanism | Implementation pointer |
|----------|-----------|-------------------------|
| Field-level constraint (required, format, length) | `Binder` inline error | `BeanValidationBinder<T>` + `jakarta.validation` annotations on the view model |
| Operation success (save, assign, delete) | `Notification` toast | `NotificationVariant.LUMO_SUCCESS`, 2000 ms, `BOTTOM_START` |
| Operation failure (error, conflict) | `Notification` toast | `NotificationVariant.LUMO_ERROR`, 5000 ms, `MIDDLE` |
| Destructive or blocking action | `ConfirmDialog` | `UserDialogs.getConfirmDialog()` |
| In-use deletion refused | `Dialog` listing usages | `*UsageTracker.show(...)` |

## Special components

### `WordEditorDialogue` synonym cascade

`WordEditorDialogue` (`view/vocabulary/`) opens as a `Dialog` when creating or
editing a word. The rules themselves are plain code in `WordRules` (same package):
`isSingleWord` (one word of Unicode letters, trimmed), `isTaken` (a word keeps its
own text), `isCircular`, `problemWith` (the wildcard noun `~` must stay a noun of
its own; no circular synonym), `apply` and `pointTo`. When the author saves an
edited word, the dialogue:

1. Refuses a text another word has (error on the word field), then asks
   `WordRules.problemWith` and shows its text as an error notification. Both
   checks come **before** anything changes.
2. Asks `WordRules.wordsToRepoint` which words point at the edited word
   (`VocabularyData.findWordsBySynonym`) and would point at a synonym instead
   of a root once it becomes a synonym itself. Still nothing has changed.
3. With no such words, calls `WordRules.apply`, which renames the word, points
   it at the **root** of the chosen synonym (never at an intermediate word) or
   gives it the chosen type.
4. With such words, opens a confirmation `Dialog` listing them and offering
   **Cancel** (back to the word dialog, nothing saved), **Skip** (`apply`; they
   keep pointing at the edited word) or **Update All** (`apply`, then
   `WordRules.pointTo`: point them at the new root and give them its type). It
   warns that the update changes their `Word.Type`, because a synonym inherits
   its root's type. Escape does nothing in this dialog.

This cascade is `VocabularyData.findWordsBySynonym`'s primary call site.

### World map: `LocationMapView`

`LocationMapView` (`…/:adventureId/map`, `LocationsMainLayout`, `ROLE_AUTHOR`) shows the adventure's
`worldMapPictureId` picture stretched into a 16:9 frame of at most 1280×720 px and at most half the
window height, with `PictureGrid.createOverlay(callback)` (20 × 20 cells, `styles/world-map.css`) laid over
it. Without a chosen picture it shows a hint and a button to the adventure editor. Below the picture is a
**Back** button (see [Browser history](#browser-history)).

- A cell that holds a location (`mapColumn`/`mapRow`, see [`03-domain-model.md`](03-domain-model.md)) gets the
  class `world-map-cell-occupied` and the location's description as its `title`. The cell of the location
  whose id is the adventure's `currentLocationId` also gets `world-map-cell-start`, which the style sheet
  draws as a yellow star with a dark outline (two clipped `::before`/`::after` boxes sized only in percentages of the cell; container-query or viewport units are avoided because some browsers drew the star as big as the window). `refresh()` redraws
  both after every change.
- A `RadioButtonGroup<Mode>` chooses what a click does; one dialog is open at a time
  (`onCellClicked` ignores clicks while one is open):

| Mode | Click | Result |
|------|-------|--------|
| `PLACE` | empty cell | `PlaceLocationDialog`: two tabs, *Unplaced locations* (choose one) and *New location* (a required noun picker over the vocabulary's nouns, an optional adjective picker and a short-description field). With no unplaced location only the new-location form is shown; with no noun in the vocabulary it says so and **Place** stays disabled. A new location is made by `LocationCreator.create` (also used by the location editor for the item container's description), placed on the cell and stored, like an existing one, by saving the adventure (`LocationMapSaver.saveAdventure`). The start location is not offered. |
| `PLACE` | occupied cell | `ReplaceLocationDialog`: an unplaced location takes the cell; directions that led to the old one lead to the new one, the ticked directions of the old one move over (`LocationMapPlacement.replace`). |
| `CONNECT` | a location, then another | `ConnectLocationsDialog`: lists existing directions between them, adds one, optionally with the opposite direction. Words are chosen from the vocabulary. |
| `REMOVE` | occupied cell | `RemoveLocationDialog`; also works when no location is unplaced. An empty cell only shows "Click a cell that holds a location." |

- **Removing** (`LocationMapPlacement.remove`) sets `mapColumn`/`mapRow` to `null`; the location stays in
  the adventure. The dialog has two `CheckboxGroup`s, *Directions leading away from here* (the location's own
  `directionsData`) and *Directions leading here* (`LocationMapPlacement.incomingDirections`: directions of other
  locations whose `destinationId` is the location; a direction to itself is listed once, under *away*), each with
  a **Select all**. Nothing is ticked at first and a section without directions is not shown. Only ticked
  directions are deleted, and only if they lead away from or to the location; unticked ones stay and keep
  pointing at the now unplaced location. The start location is not special-cased (no warning; it stays the
  start). Everything is saved in one go through `LocationMapSaver.saveAdventure`.
- `LocationMapPlacement` holds these rules on plain data and never saves; the dialogs save the adventure afterwards.

### Locations list and editor: counts

`LocationsMenuView`'s left column holds the **Entry location** picker, the location count and the buttons
**The World** (opens `LocationMapView`; a plain navigation, always enabled, just above **Edit Location**),
**Edit Location**, **Create Location** and **Back**. Its grid (via `GridProvider`, ID column hidden) shows the location's
description plus **Lumen**, **Used** (`LocationUsageTracker.countLocationUsages`, exits
leading here) and, as its rightmost column, **Commands**
(`LocationDescriptionAdapter.getCommandCount()`). `LocationEditorView` has the required field
**Maximum number of things** (`LocationData.maxItems`, default 99, at least 1) and shows the read-only
integer fields **Number of exits** and **Number of commands** in the row of Adjective and Noun, both
bound with `bindReadOnly` to `LocationViewModel.getNumberOfExits()` /
`getNumberOfCommands()`, read when the location is loaded. The number of commands is
`CommandProviderData.countCommands()`: the commands summed over all chains, i.e. the
rows `CommandsMenuView` lists for the location.

### `CommandEditorView` layout

`CommandEditorView` is a two-column layout below the Verb/Adjective/Noun
picker row (`commandLayout`):

- **Left column** (`vl1`): a "Command Chain" label, the Command Chain grid
  (one row per command variant; **Preconditions** and **Actions** columns that
  list *all* of the variant's preconditions and actions, one per line, via
  `PreconditionActionFormatter` and `CommandGrid.stack` — an empty list shows an
  empty cell; see [Preconditions and actions as text](#preconditions-and-actions-as-text)),
  and the `ResetBackSaveView` button bar directly beneath it —
  Save/Reset/Back apply to the whole editor (chain + currently selected
  variant), not just the grid, but sit in this column rather than spanning
  the full view width.
- **Right column** (`details`): a "Preconditions & Actions" label followed
  by the lazily-built `PreconditionActionEditor` for whichever command in
  the chain is currently selected.

Both columns are wrapped in one `HorizontalLayout` (`hl1`).

### `CommandsMenuView` grid

`CommandsMenuView` shows a **read-only** summary grid of the scope's commands
(verb / adjective / noun / preconditions / actions — every precondition and action of a command, one per line). Editing is via
double-click or a right-click **Edit** into `CommandEditorView`; right-click
**Delete** removes one chain variant after a `ConfirmDialog` (header
"Delete Command"; the view has no Save/Reset buttons — a delete persists
immediately). The grid itself (columns, alphabetical row order, double-click
and Edit/Delete context-menu wiring) is the shared `view/command/CommandGrid`,
which `CommandListEditorView` uses too (a Sub-workflow's entries keep the author's order instead,
`showInGivenOrder`). (The former in-place
`GridUnbufferedInlineEditor` / `SimpleCommandDescription` spec-string editors
were deleted — commands are now identified by a stable chain id, not a
derived spec string.)

### Preconditions and actions as text

`PreconditionActionFormatter` (`view/command/`) turns each `PreConditionData` and
`ActionData` into one compact line, used by `CommandGrid` (commands listing, and the
workflow editors) and by the Command Chain grid in `CommandEditorView`. It is pure:
ids are resolved to names from the `AdventureData` given at construction (items,
locations, pictures, messages, the player's pocket); an unresolvable id is shown
verbatim, a missing one as `?`, and an unknown type falls back to its class name
without `ConditionData`/`ActionData`, upper-cased.

| Precondition | Reads as |
|--------------|----------|
| Here / Carried / Worn | `HERE x`, `CARRIED x`, `WORN x` |
| Player At | `PLAYER AT location` |
| Item At | `ITEM x AT location` |
| Equals / Greater Than / Less Than | `VAR name =? 5`, `VAR name >? 5`, `VAR name <? 5` |
| Same | `VAR a =? b` |
| Chance | `CHANCE <? 75` |
| Clicked | `CLICKED 3, 4, 5, 8` (first column, first row, last column, last row) |
| Timeout | `TIMEOUT` |
| Preposition / Adverb / Noun 2 / Adjective 2 | `PREPOSITION =? on`, `ADVERB =? slowly`, `NOUN2 =? x`, `ADJECTIVE2 =? x` |
| Not | `NOT_` + the wrapped condition, e.g. `NOT_HERE dragon` |

| Action | Reads as |
|--------|----------|
| Set / Increment / Decrement Variable | `SETVAR name = 1`, `INCVAR name += 2`, `DECVAR name -= 1` |
| Add / Subtract Variable | `ADD first TO second`, `DEDUCT first FROM second` |
| Random | `RANDOM -> name` |
| Print / Diagnose Variable / Diagnose Variables | `PRINT name`, `DIAGNOSE_VAR name`, `DIAGNOSE_VARS` |
| Message / Msg | `MESSAGE summary`, `MSG summary` (the message's summary, else the id verbatim) |
| SystemMsg / NewLine | `SYSMESS key`, `NEWLINE` |
| ListAt | `LISTAT container` |
| AutoTake2 | `AUTOTAKE2 place` (`AUTOTAKE2 ?` without one) |
| Do All | `DO ALL here`, `DO ALL carried`, `DO ALL wearable`, `DO ALL worn`, `DO ALL in place` |
| PictureMode | `PICTUREMODE ON` / `PICTUREMODE OFF` / `PICTUREMODE DEFAULT` (`?` without a mode) |
| ClickMode | `CLICKMODE ON` / `CLICKMODE OFF` (`?` without a mode) |
| Ink / Paper | `INK RED`, `PAPER #1A2B3C`, `INK DEFAULT` (`?` without a colour) |
| Create / Destroy / Drop / Take / Wear / Remove | `CREATE x`, `DESTROY x`, `DROP x`, `TAKE x`, `WEAR x`, `REMOVE x` |
| Light | `LIGHT x 50` |
| Move Item | `MOVE x TO container`, `MOVE ~ TO container` (the typed item) |
| Move Player | `MOVE PLAYER TO location` |
| Describe / Picture | `DESCRIBE x`, `PICTURE name` |
| Time | `TIME 20`, `TIME 20 (nothing typed)` |
| Look, Examine, AutoTake/Drop/Wear/Remove, Save, Load, Inventory, Quit, Break, Exit | `LOOK`, `EXAMINE`, `AUTOTAKE`, `AUTODROP`, `AUTOWEAR`, `AUTOREMOVE`, `SAVE`, `LOAD`, `INVENTORY`, `QUIT`, `BREAK`, `EXIT` |
| Call | `CALL name` of the Sub-workflow (`CALL ?` if there is none with that id) |

A *container* (ListAt, Move Item destination) reads as `pocket` for the player's
pocket and as the location's description for a location's item container.

### Workflow editors: `CommandListEditorView`

`view/workflow/CommandListEditorView` is a single concrete, constructor-
parameterized class — it has no form and no `EditorLifecycle` — providing a
grid-of-commands + single-command editor with a **Back / New / Delete /
Save** button set (Delete prompts a `ConfirmDialog`). Two thin subclasses
differ only in fixed data (label, page-title prefix, help text, empty-state
text, `CommandListType`, and which `WorkflowData` list they read/write):

| Subclass | `@Route` | Edits | Verb required? |
|----------|----------|-------|----------------|
| `WorkflowTwoEditorView` | `…/workflow2` | `WorkflowData.commands` (Workflow II) | no |
| `ResponsesEditorView` | `…/responses` | `WorkflowData.interceptorCommands` (Responses) | yes |
| `WorkflowOneEditorView` | `…/workflow1` | `WorkflowData.workflowOne` (Workflow I, stored as `arrivalProcesses`) | no |

Both reuse `PreconditionActionEditor` / `PreconditionActionFormatter` from
`view/command/`.

An entry page is titled "New <label>" or "Edit <label>: <words>"; an entry without any word is titled
"Edit <label>", without the colon.

#### Sub-workflows

- `SubWorkflowsMenuView` (`…/subworkflows`) lists the tables by name with **Entries** and **Used by**
  (the distinct callers joined with "; ", a dash for none). **Create** and **Back**; double-click opens the
  table; the context menu has Open, Rename, Find Usage and Delete. A name is required and unique ignoring
  case. Deleting a called table opens the "Cannot delete sub-workflow" usage dialog; an uncalled one is
  confirmed first.
- `SubWorkflowEditorView` (`…/subworkflows/:subWorkflowId`) extends `CommandListEditorView`, overriding
  which list it shows, its route parameters, title and **Back**. It shows the entries in the author's order,
  with column sorting off, and adds **Move up** / **Move down** (disabled with no row selected; each move is
  saved at once, and past either end nothing happens). An unknown id forwards to the list with a notice.
- `SubWorkflowEntryEditorView` extends `SingleCommandEditorView` (`CommandListType.SUB_WORKFLOW`): the verb
  is optional, the noun `~` and the Clicked and Timeout conditions are offered. The route parameter is
  `RouteIds.SUB_WORKFLOW_ID`.

### Adventures list: `AdventuresMenuView`

The grid has one sortable **Title** column; the left column holds **Create
Adventure**, **Import Adventure** and **Run Adventure**. The right-click menu
offers **Edit**, **Duplicate**, **Export**, an informational line with the
adventure's notes, and **Delete** (behind a confirm dialog). Duplicate, export
and import are the package-private seams `duplicateAdventure`,
`exportAdventure`, `buildImportDialog` and `importAdventure`, so browserless
tests can drive them without a context-menu click.

- **Export** calls `AdventureAccessService.exportAdventure` *on the UI thread*,
  so a refusal becomes an error notification, not a broken download. It then
  points one hidden `Anchor` (`routerIgnore`, so Vaadin does not treat the
  click as navigation) at a `DownloadHandler.fromInputStream` response
  (`application/json`, the file name `exportFileName(title)`, the known length)
  and clicks it with `executeJs("this.click()")`. The same anchor serves every
  export; the handler closes over the bytes already fetched.
- **Import** opens a `Dialog` with a single-file `Upload` (`.json`) and
  **Cancel** / **Import** buttons. The upload handler is an
  `InMemoryUploadHandler` that only stores the bytes in an `AtomicReference`:
  its callback runs without the UI lock, so it must not touch components. The
  **Import** button (disabled until all uploads have finished, and again after
  the file is removed) reads that reference on the UI thread and calls
  `AdventureAccessService.importAdventure`. `Upload.setMaxFileSize` is checked
  only by the browser, so the handler overrides `getFileSizeMax`,
  `getRequestSizeMax` (both the import limit) and `getFileCountMax` (1);
  without that, any author could make the server buffer an arbitrarily large
  request in memory.
- The dialog closes only when the import succeeded. A success adds the new
  adventure to the grid's `ListDataProvider` and shows a success notification
  (longer, with a "please check the adventure" hint, when the builder version
  differs); an `AdventureImportException` is shown with its own message, any
  other `RuntimeException` as a generic "Could not import the adventure." and
  is logged.

### Pictures: `PictureMenuView` and `PictureEditorView`

`view/picture/`, layout `PicturesMainLayout`.

- **`PictureMenuView`** (`…/pictures`) — left column: a **Pictures: N** count,
  **Edit Picture** (enabled when a row is selected), **Create Picture** and
  **Back**. Right: a hint ("any JPG, PNG or WebP image … smaller than 2MB"), a
  name search field and a `Grid<PictureData>` with **Preview** (a 48 px
  thumbnail rendered from the stored bytes), **Name** (sortable) and **Used**
  (`PictureUsageTracker` count). Double-click or the context menu →
  **Edit**, **Find Usage**, **Delete**. Deleting a picture that has usages shows
  the usage dialog instead of a confirmation; otherwise the confirm dialog
  removes it from `AdventureData.pictureData`, saves the adventure and deletes the
  `PictureData` document (`PictureService.delete`).
- **`PictureEditorView`** (`…/pictures/:pictureId/edit`, alias
  `…/pictures/new`) — a required **Name** `TextField` and a single-file
  `Upload` (accepts `image/png`, `image/jpeg`, `image/webp`; at most 2 MB) with a
  preview below it. The preview sits in a `position: relative`, `fit-content`
  frame (the image in its own proportions, at most the frame's width and
  `min(720px, 60vh)` high) with `PictureGrid.createOverlay()` laid over it: the
  same 20 × 20 hover-highlighted, clickable grid as the world map
  (`styles/world-map.css`; a click says "Location x : y"), so an author sees the
  cells of the area a `Clicked` condition names. The frame hugs the drawn picture, so the cells
  cover it exactly as `AdventureRunView` maps a click (`PictureGrid.cellAt`).
  The upload is handled by an `UploadHandler` (`handleUpload`),
  which runs without the UI lock and so reaches the UI only through
  `ui.access(...)`. It reads at most 2 MB + 1 byte, so an oversized body is
  refused without being buffered whole, and the content type is **sniffed from
  the bytes' magic numbers** (PNG, JPEG, WebP), so a mislabelled file is
  rejected too. Each refusal (too large, unrecognised, unreadable) is an error
  notification: a server-side `UploadEvent.reject` would not reach the
  `Upload`'s file-rejected listener, which the web component fires only for
  its own browser-side checks. A valid upload is **staged**
  (`stagePendingUpload`), not written. **Save** is enabled
  only when the name is valid, an image exists (stored or staged) and something
  changed; saving applies the staged bytes, puts the `PictureData` into
  `AdventureData.pictureData`, then calls `PictureService.save`
  followed by `saveAdventureData`. **Reset** drops the staged upload; leaving
  with a staged upload or edited name raises the unsaved-changes prompt.
- **Where pictures are chosen** — `LocationEditorView` has an optional
  **Default Picture** `ComboBox<PictureData>` (labelled by name) bound to
  `LocationViewModel.pictureId`; `PictureActionEditor` (below) has a required
  **Picture** combo box, as has `OverlayActionEditor`. `PreconditionActionFormatter`
  renders a Picture action as `PICTURE <name>` and an Overlay action as
  `OVERLAY <x> <y> <width> <height> <name>` (`?` for a missing value or an unknown id).
- **Ink and paper** — `RunColours` gives each ink used a class (`run-ink-ff0000`) and a rule in a `<style>` element of the
  view, because a `MessageListItem` takes classes but no style. The paper is the background of `#play-section`, behind
  picture and transcript, and sets the text colour of messages without an ink to black or white. The input box and the
  Back button keep the app's colours.
- **Where they are shown** — `AdventureRunView` has a picture panel above the
  transcript, `view/adventure/PictureDisplay` (a `Div` holding an `Image`, at most 1280×720 and at most half the window height so the transcript keeps its room, hidden when empty, and the overlay layer). After each submit the view calls
  `PictureDisplay.show(pictureId, overlays, pictures)` with what `GameContext` holds; it does nothing when neither changed, and `clear()` forgets it when the view is entered again. `PictureDisplay` never sees `GameContext`. The picture is **clickable**: a DOM `click`
  listener on the image requests `event.offsetX/offsetY`, `element.clientWidth/clientHeight`
  and `element.naturalWidth/naturalHeight`; `PictureDisplay.clickAt` (also reached through `AdventureRunView.handlePictureClick`) hands them
  to `view/support/PictureGrid.cellAt`, which draws the picture like CSS `object-fit: contain`
  (scaled to fit and centred), ignores clicks in the empty margin, and numbers the cell on
  the same 20 × 20 grid as `LocationMapView` (`PictureGrid.SIZE`; column from the left, row
  from the top, from 0). The display reports the cell to the view, and the view hands it to `AdventureRunSession.submitClick` and its result is
  rendered like a typed turn (the click itself is not echoed). Clicks are ignored while the message input is disabled (game over, or a run conflict), so a finished game cannot be clicked on, and while the game's click mode is OFF (`AdventureRunSession.acceptsClicks()`). `PictureDisplay.setClickable` shows a hand as mouse pointer while clicks count. The overlays of
  `GameContext.getOverlays()` are images in a layer kept exactly over the drawn picture, each placed and
  sized in percent of it; the layer has `pointer-events: none`, so a click reaches the picture. The rules for what is shown when
  are in [`04-runtime-engine.md` § Pictures](04-runtime-engine.md#pictures).

### The input timer

A **Time** action makes the game move on when the player does nothing
([`04-runtime-engine.md` § Timeouts](04-runtime-engine.md#timeouts-gameloopprocesstimeout)).
The countdown runs in the browser: `view/adventure/InputTimer` runs a script on the
`MessageInput`, and nothing waits on the server (no push, no polling).

- **Armed** by `AdventureRunView` from `AdventureRunSession.inputTimeout()` after the opening
  room and after every turn (typed, click or timeout), also when a typed turn or a click threw.
- **Disarmed** on game over, when the view is entered again, after a timeout turn that threw
  (until the next input), and whenever the game asks for no timeout. Disarming reaches the
  browser only if a countdown is armed, so an adventure without Time sends no script at all.
- **In the browser:** a key press or a change of the text starts the countdown again; with
  "only while nothing has been typed" it does not run while the input holds text. Submitting a
  line stops it until it is armed again. It pauses while the tab is hidden and starts afresh
  when it is shown, and does nothing once the input is gone or disabled. The page has one
  `visibilitychange` listener for this, which holds on to no input.
- When it runs out the input fires the DOM event `ab-timeout` with a **token**.
  `handleTimeout` plays `submitTimeout()` only for the current token, while armed, with a
  session and an enabled input; the token goes up on every arm, disarm and detach, so a timeout that runs out
  while a picture click is on its way is dropped. A timeout never reaches the game after a line
  was sent (the line stops the countdown at once); one that runs out just before is played first,
  then the line. The result is rendered like a typed turn.
- `InputTimerTest` and `AdventureRunViewTest` cover the Java side; the script itself is only
  checked in a real browser.

### System-messages editor: `SystemMessagesView`

`view/systemmessage/SystemMessagesView` (`…/system-messages`,
`AdventuresMainLayout`) renders the fixed `SystemMessageKey` catalog as a
grid (Key / Current Text) synthesized from the enum plus this adventure's
sparse `SystemMessageData` overrides. Double-click opens an edit `Dialog`
(`ModalityMode.STRICT`) showing the English original, the translator
description, and an editable text area. Save validates
placeholder parity via `PlaceholderSpec` and writes an override row on first
edit only. No create / delete / rename. `SystemMessageEntry` is the
grid/dialog read-model record.

### Action editor factory

`view/command/action/` contains:

| Class | Role |
|-------|------|
| `ActionEditorComponent` | Abstract base for all per-action sub-editors. Validation (`validate()`, which marks the empty required fields invalid) is not run while the author edits: the command editor's Save button is enabled by the changes and the command's own fields alone, and pressing Save validates all conditions and all actions at once (`PreconditionActionEditor.validate()`), marking every invalid field and not saving. `focusFirstSelectBox()` puts the cursor into the editor's first select box (`ComboBox` or `Select`, found in display order) and scrolls it into view; an editor without a select box ignores it. `ActionListEditor` calls it for a freshly added action (not for actions loaded into folded rows), so the author can start choosing right away. |
| `AbstractSingleItemActionEditor<T extends ActionData>` | Generic abstract mid-layer for the 8 editors that need one `ItemData` selector (title, description, label, placeholder, error text customised per subclass). |
| `ActionSelector` | A combo-box of the 50 authorable `Action` kinds, the entries of `ActionEditorRegistry` in their `pickerOrder` (alphabetical by display name). Picking one and clicking **Add** doesn't build an editor itself — it calls `ActionEditorSelectedListener.onEditorSelected(ActionData)` with a freshly-constructed, empty `ActionData`; the listener (`ActionListEditor`) turns that into the matching editor via `ActionEditorFactory`. This mirrors `ConditionSelector` / `ConditionListEditor` exactly. |
| `ActionEditorFactory` | `createEditor(ActionData, AdventureData)` — the stable entry point every call site uses. Looks the type up in `ActionEditorRegistry` and builds the editor with the entry's `editor` function; an unknown type throws `UnsupportedOperationException`. |
| `ActionEditorRegistry` | Static registry of `ActionEditorEntry` records, collected from `ItemActionEditors`, `VariableActionEditors`, `MediaActionEditors` and `FlowActionEditors`. An entry holds the data type, picker order, label and description, the usage label of the "used where?" panels, a factory for new data, the editor constructor and the one-line text of the command grids (`format(action, NameResolver)`, used by `PreconditionActionFormatter`). A duplicate type fails on class initialisation; `ActionEditorRegistryTest` fails for an action type without an entry. |
| `PictureActionEditor` | Required **Picture** combo box over the adventure's pictures (sorted by name, labelled by name); stores the picture's id. |
| `OverlayActionEditor` | Required integer fields "X (column, 0–19)", "Y (row, 0–19)", "Width (cells)" and "Height (cells)" (both 1 in a new action), and a required **Overlay picture** combo box (like `PictureActionEditor`'s). The largest width is `PictureGrid.SIZE - x` and the largest height `PictureGrid.SIZE - y`, shown as helper text ("At most 4 from column 16"); a width or height that does not fit, also after x or y moved, is marked invalid and blocks saving, never cut. 0 is accepted. Summary: `x, y, width x height name`. Shown in the selector as "Overlay". |
| `MessageActionEditor` | Combo box over the adventure's messages — stores the chosen message's id, shows its summary — with a live preview of the text. A typed custom value is kept as literal text. |
| `MesActionEditor` | Same as `MessageActionEditor` (both extend `AbstractMessageActionEditor`), titled "Msg Action"; `getActionTypeName()` returns `MsgActionData`, so authors see "Msg" in the action list and selector although the data class is `MesActionData`. |
| `ListAtActionEditor` | Combo box of the player's pocket ("your pocket") and every location (by its short description). Shown in the selector as "ListAt". |
| `DoAllActionEditor` | **Which things** select with the five scopes, "Things here that can be picked up" preselected; for "Things in a certain place that can be picked up" also a required **Location or container** combo box with the places `CreateActionEditor` offers (`PlaceChoices`). Its registry entry is `typedCommandOnly`: the editors of Workflow I and II do not offer it. Shown in the selector as "Do All". |
| `AutoTake2ActionEditor` | Required **Location or container** combo box with the places `CreateActionEditor` offers (`PlaceChoices`). Shown in the selector as "AutoTake2"; the command lists write `AUTOTAKE2 pocket` or `AUTOTAKE2 x`. |
| `PictureModeActionEditor` | Required **Mode** combo box with ON, OFF and DEFAULT (each with a short explanation); stores the `PictureMode`. Summary: the mode's name. Shown in the selector as "PictureMode". |
| `ClickModeActionEditor` | Required **Mode** combo box with ON and OFF (each with a short explanation); stores the `ClickMode`. Summary: the mode's name. Shown in the selector as "ClickMode". |
| `InkActionEditor`, `PaperActionEditor` | Share `AbstractColourActionEditor`: a required **Colour** combo box with Default and the eight names, which also takes a typed hex value, and a swatch (`<input type="color">`) that opens the browser's colour chooser; stores `#RRGGBB` or `DEFAULT`. A wrong entry clears the field and the stored colour. Preview: Ink on a light and a dark background, with a hint to set Paper too; Paper with black or white text. Summary: the name or hex value. |
| `NewLineActionEditor` | No parameters; explains the action in a short note. Shown in the selector as "NewLine". |
| `SysMesActionEditor` | Combo box of the system messages, labelled "id: text" (e.g. "15: OK."), with the message's description below it. Messages whose text contains a `%s` placeholder are not offered. `getActionTypeName()` returns `SystemMsgActionData`. Shown in the selector as "SystemMsg". |
| `RandomActionEditor` | Variable name combo box that accepts a new name (like Set Variable); a new name is defined in the adventure at 0 straight away, an existing variable keeps its initial value. Shown in the selector as "Random". |
| `PrintActionEditor` | Variable name dropdown (defined variables only, the engine's own included, see `VariableNameSelector` below). Shown in the selector as "Print". |
| `MoveItemActionEditor` | Item selector (uses `AdventureContents.collectAllItems`). |
| `MovePlayerActionEditor` | Location selector (uses `AdventureContents.collectAllLocations`). |
| `WearActionEditor` | Item selector (wearable items only, via `AbstractSingleItemActionEditor`). |
| `TakeActionEditor` | Item selector (via `AbstractSingleItemActionEditor`). |
| `DropActionEditor` | Item selector (via `AbstractSingleItemActionEditor`). |
| `RemoveActionEditor` | Item selector (via `AbstractSingleItemActionEditor`). |
| `DestroyActionEditor` | Item selector (via `AbstractSingleItemActionEditor`). |
| `CreateActionEditor` | Item selector (every item, placed or not) and destination: the player's pocket first (by its container id), then the locations (by their own id) and the items that hold things. |
| `DescribeActionEditor` | No extra input (describe current location). |
| `InventoryActionEditor` | No extra input (list pocket). |
| `DiagnoseVariableActionEditor` | Variable name dropdown (defined variables only, the engine's own included). Shown in the selector as "Diagnose Variable". |
| `DiagnoseVariablesActionEditor` | No extra input - informational panel only. Shown in the selector as "Diagnose Variables". |
| `TurnsActionEditor` | No extra input — informational panel only (prints the standard `TURNS` variable using SM17 to SM20). Shown in the selector as "Turns". |
| `QuitActionEditor` | No extra input. |
| `TimeActionEditor` | Integer field **Seconds** (0 to 999, `InputTimeout.MAX_SECONDS`; required) and the checkbox **Only while nothing has been typed**. Summary: `20 s`, with `, only while nothing typed` if checked. `PreconditionActionFormatter` renders `TIME 20` / `TIME 20 (nothing typed)`. Shown in the selector as "Time". |
| `IncrementVariableActionEditor` | Variable name text field. |
| `DecrementVariableActionEditor` | Variable name text field. |
| `AddVariableActionEditor` / `SubtractVariableActionEditor` | Two `VariableNameSelector` dropdowns, "First Variable" and "Second Variable" (via `AbstractTwoVariablesActionEditor`); summary reads `second += first` / `second -= first`. Shown in the selector as "Add Variable" and "Subtract Variable". |
| `SetVariableActionEditor` | Variable name + value text fields. |
| `BreakActionEditor` | No extra input (stops command chain execution immediately). |
| `ExitActionEditor` | No extra input — informational panel only (leaves the table being run). Shown in the selector as "Exit". |
| `CallActionEditor` | Required **Sub-workflow** combo box over the adventure's Sub-workflows (sorted by name); stores the table's id. An id that names no existing Sub-workflow is rejected on Save like a missing one, although the game would run it and do nothing. Summary: the name, or `(none)`. Shown in the selector as "Call". |
| `AutoTakeActionEditor` / `AutoDropActionEditor` / `AutoWearActionEditor` / `AutoRemoveActionEditor` | 
No extra input — informational panel only (AutoTake / AutoDrop / AutoWear / AutoRemove resolve the item from the typed noun at 
runtime; see [`04-runtime-engine.md` § Auto item actions](04-runtime-engine.md#auto-item-actions-autotake-autodrop-autowear-autoremove)).
 Shown in the selector as "AutoTake", "AutoDrop", "AutoWear", "AutoRemove". |
| `SaveGameActionEditor` / `LoadGameActionEditor` | No extra input — informational panel only (SaveGame saves into the typed slot or the first free one; LoadGame lists the saves or restores the typed slot; both are meant for a Response on the wildcard noun `~`). Shown in the selector as "Save Game" and "Load Game". |
| `SetVariableActionEditor` / `IncrementVariableActionEditor` / `DecrementVariableActionEditor`, and the 
`Equals`/`GreaterThan`/`LessThan`/`Same` condition editors | Variable names come from `VariableNameSelector` 
(`view/command/`), a `ComboBox<String>` fed live (re-read on focus) by `VariableChoices.of(adventureData)` 
(`view/support/`): the adventure's `AdventureData.variables` plus the engine's `VISITED`, `TURNS`, `PROMPT`, `TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY`. Set Variable allows typing a 
new name and calls `adventureData.defineVariable(name)` the moment the name is entered (and again on `validate()`), so 
conditions can pick it before the command is saved; it is persisted with the adventure on the next save. The others 
accept only defined names, and a stored name that is no longer defined fails `validate()`. Increment/Decrement do not 
define variables. |
| `LightActionEditor` | Item selector + a 0–100 lumen `IntegerField` (not via `AbstractSingleItemActionEditor`, since 
it needs two fields). Sets an item's light level. |

### Condition editor factory

`view/command/condition/` contains:

| Class | Role |
|-------|------|
| `ConditionEditorComponent` | Abstract base for all per-condition sub-editors. Like `ActionEditorComponent`, `focusFirstSelectBox()` (via `view/support/SelectBoxFocus`) focuses the first select box and scrolls it into view; `ConditionListEditor` calls it for a freshly added condition, not for conditions loaded into folded rows. |
| `AbstractSingleItemConditionEditor` | Abstract mid-layer for the 3 item-presence conditions (Carried / Here / Worn) that share one `ItemData` selector. |
| `AbstractNumericComparisonConditionEditor` | Abstract mid-layer for the 2 numeric-comparison conditions (GreaterThan / LessThan) that share a variable-name field and a numeric value field. |
| `AbstractSingleWordConditionEditor<T extends PreConditionData>` | Generic abstract mid-layer for the 4 conditions that pick one `Word` of a fixed `Word.Type` via a `VocabularyPickerField` (Preposition, Adverb, Noun 2, Adjective 2). |
| `ConditionSelector` | A combo-box of the 14 selectable `PreCondition` kinds (16 with "Clicked (matches a click on the picture)" and "Timeout (the player did nothing in time)", which `new ConditionSelector(true)` adds and only the Workflow II and sub-workflow entry editors ask for: `SingleCommandEditorView` passes `PreconditionActionEditor(adventureData, offersClickedAndTimeout)` down through `ConditionListEditor`; Responses, Workflow I and location/item commands use the one-argument forms, which leave it out), sorted alphabetically by display name; `NotCondition` is not among them (see below). Picking one and clicking **Add** calls `ConditionSelectedListener.onConditionSelected(PreConditionData)` with a freshly-constructed, empty data object — the listener (`ConditionListEditor`) builds the matching editor via `ConditionEditorFactory`. |
| `ConditionEditorFactory` | Entry point for condition editors, mirroring `ActionEditorFactory`'s shape. Looks the type up in `ConditionEditorRegistry` and builds the editor with the entry's `editor` function; covers all 16 condition types an author can add. |
| `ConditionEditorRegistry` | The condition-side twin of `ActionEditorRegistry`: static `ConditionEditorEntry` records from `ConditionEditors` (16, all but Not), each with picker order and label, usage label, `workflowTwoOnly` (Clicked, Timeout), new data, editor constructor and grid text. `available(forWorkflowTwo)` feeds `ConditionSelector`; `format` writes a Not as `NOT_` plus the wrapped condition. |
| `CarriedConditionEditor` | Item selector (via `AbstractSingleItemConditionEditor`). |
| `HereConditionEditor` | Item selector (via `AbstractSingleItemConditionEditor`). |
| `WornConditionEditor` | Item selector (via `AbstractSingleItemConditionEditor`). |
| `ChanceConditionEditor` | A single numeric field for the 1–100 chance percentage. |
| `ClickedConditionEditor` | Two required integer fields, "X (column, 0–19)" and "Y (row, 0–19)", validated against `PictureGrid.SIZE`. Matches a click on that cell of the picture grid (see [`04-runtime-engine.md` § Clicks on the picture](04-runtime-engine.md#clicks-on-the-picture-gameloopprocessclick)). |
| `TimeoutConditionEditor` | No extra input — a short note. Matches a run of Workflow II caused by a timeout. |
| `EqualsConditionEditor` | Variable name + value text fields. |
| `GreaterThanConditionEditor` | Variable name + numeric threshold (via `AbstractNumericComparisonConditionEditor`). |
| `LessThanConditionEditor` | Variable name + numeric threshold (via `AbstractNumericComparisonConditionEditor`). |
| `SameConditionEditor` | Two variable name text fields. |
| `PlayerAtConditionEditor` | Location selector. |
| `ItemAtConditionEditor` | Item selector + location selector. |
| `PrepositionConditionEditor` | Word selector (via `AbstractSingleWordConditionEditor`, `Word.Type.PREPOSITION`). Matches the preposition captured from the typed command (e.g. "on" in "switch lamp on"). |
| `AdverbConditionEditor` | Word selector (via `AbstractSingleWordConditionEditor`, `Word.Type.ADVERB`). Matches the adverb captured from the typed command (e.g. "slowly" in "slowly open chest"). |
| `Noun2ConditionEditor` | Word selector (via `AbstractSingleWordConditionEditor`, `Word.Type.NOUN`). Matches the second noun captured from a two-noun-phrase command (e.g. "machine" in "use spanner on ancient machine"). |
| `Adjective2ConditionEditor` | Word selector (via `AbstractSingleWordConditionEditor`, `Word.Type.ADJECTIVE`). Matches the second adjective captured the same way (e.g. "ancient" above). |

**There is no `NotConditionEditor`, by design.** `NotConditionData` is
applied structurally rather than picked as a kind: `ConditionRow`
(`view/command/condition/ConditionRow.java`) renders every condition row
with a **Negate** checkbox alongside whichever of the 14 kinds above was
chosen, and `ConditionRow.toConditionData()` wraps the underlying
`PreConditionData` in a `NotConditionData` when it's checked. This is a
structural choice, not a coverage gap — see
[`04-runtime-engine.md` § Composites](04-runtime-engine.md#composites).

## PWA configuration

`AdventureBuilderServer` is annotated `@PWA(name = "Adventure Builder",
shortName = "Adventure", offlineResources = {"./images/adventure.png"},
offlinePath = "offline.html")`. The web manifest, service worker, offline
HTML, and adventure logo are bundled into the production frontend by
`vaadin-maven-plugin`. The login page works offline only insofar as the
manifest resources are cached; live API access requires the server to be
reachable.

## Theme

The application uses Vaadin's **Lumo** theme. `AdventureAppLayout` carries
`@StyleSheet(Lumo.STYLESHEET)` and applies the **dark** lumo variant on the
header. There is no custom CSS theme today; visual customisation is done by
swapping the brand image per layout and using `LumoUtility` classes.

## Source pointers

- `src/main/java/com/pdg/adventure/AdventureBuilderServer.java`
- `src/main/java/com/pdg/adventure/view/RootView.java`
- `src/main/java/com/pdg/adventure/view/login/{LoginView,LogoutView}.java`
- `src/main/java/com/pdg/adventure/view/about/AboutView.java`
- `src/main/java/com/pdg/adventure/view/component/`
  — `AdventureAppLayout`, `EditorLifecycle`, `EntityList`, `ResetBackSaveView`, `VocabularyPicker`, `VocabularyPickerField`, `AdventureGrid`, `GridFactory`, `NavigationHelper`.
- `src/main/java/com/pdg/adventure/view/support/`
  — `AdventureContents`, `DescriptionTexts`, `ViewHints`, `UserDialogs`, `RouteIds`, `GridProvider`, `TrackedUsage`, `PictureGrid`, `HistoryNavigation`, `HistoryNavigationInitializer`.
- `src/main/java/com/pdg/adventure/view/admin/{AdminDashboardView,AdventureAssignmentView,UserManagementView}.java`
- `src/main/java/com/pdg/adventure/view/author/AuthorDashboardView.java`
- `src/main/java/com/pdg/adventure/view/player/PlayerLibraryView.java`
- `src/main/java/com/pdg/adventure/view/adventure/{AdventuresMainLayout,AdventuresMenuView,AdventureEditorView,AdventureRunView,PictureDisplay,RunTakeover,InputTimer,SoundPlayer}.java`
- `src/main/java/com/pdg/adventure/view/workflow/{WorkflowMainLayout,CommandListEditorView,WorkflowOneEditorView,WorkflowTwoEditorView,ResponsesEditorView}.java`
- `src/main/java/com/pdg/adventure/view/systemmessage/{SystemMessagesView,SystemMessageEntry}.java`
- `src/main/java/com/pdg/adventure/view/location/{LocationsMainLayout,LocationsMenuView,LocationEditorView,LocationMapView,LocationCreator,LocationMapPlacement,LocationMapSaver,PlaceLocationDialog,ReplaceLocationDialog,ConnectLocationsDialog,RemoveLocationDialog,LocationViewModel,LocationDescriptionAdapter,LocationUsageTracker}.java`
- `src/main/java/com/pdg/adventure/view/item/*.java`
- `src/main/java/com/pdg/adventure/view/direction/*.java`
- `src/main/java/com/pdg/adventure/view/command/*.java` (and `command/action/`, `command/condition/`)
- `src/main/java/com/pdg/adventure/view/support/ActionScanner.java` — the shared traversal behind the message, picture, item, location and word trackers.
- `src/main/java/com/pdg/adventure/view/picture/{PictureMenuView,PictureEditorView,PictureViewModel,PictureUsageTracker,PicturesMainLayout}.java`
- `src/main/java/com/pdg/adventure/view/message/*.java`
- `src/main/java/com/pdg/adventure/view/vocabulary/*.java`
- `src/main/resources/META-INF/resources/{images,icons}/` — assets.
- `src/main/resources/META-INF/resources/offline.html` — PWA fallback.

## Known gaps

- **`CommandsMenuView` uses `AdventuresMainLayout` instead of `CommandMainLayout`.**
  Verified in source (`view/command/CommandsMenuView.java`); a rebuild
  should standardise the layout choice.
- **`VocabularyMenuView` has a commented-out `@RouteAlias`**
  (`adventures/vocabulary`). Decide whether to keep the alias for
  bookmark-friendly URLs and re-enable it, or remove the dead annotation.
- **World-map changes that cannot be saved.** The dialogs save the whole adventure
  (`LocationMapSaver.saveAdventure`); if that fails, the author is told to reload the map, which still shows the
  change. Two locations stored on one cell: the first one wins and the other is not shown.
- **Unsaved-changes prompt and browser history.** After one Cancel on the prompt, Flow ignores further
  client-side navigations (browser Back, drawer links) on that view; BACK buttons are unaffected because they
  navigate on the server when there are unsaved changes (see [Browser history](#browser-history)).
- **ComboBox browserless test workarounds.** Two ComboBox quirks
  (silent `setValue`, wrong scope on `$()` queries) are documented in the
  testing strategy; until the upstream fix lands, browserless tests for
  combo-driven views need the reflection-based event-bus shim
  ([`08-build-test-and-ops.md`](08-build-test-and-ops.md#known-limitations-combobox-in-browserless)).
- **Active-link drawer highlighting is JS-driven.** `AdventureAppLayout`
  injects a small JavaScript snippet to mark the active drawer entry.
  Replace with native Vaadin `aria-current` once available.
- **Vaadin `MainLayout`-style top-level layout.** `AGENTS-conventions.md`
  mentions `MainLayout`/`SidebarLayout` as a possible class name; the
  current code names them `*MainLayout` per area. Prefer the `*MainLayout`
  pattern in a rebuild and retire the older naming.

# Shared building blocks for editor and list views

## Intent

The Vaadin views repeat the same machinery by hand, and several are large because they mix layout, binding,
navigation, validation, persistence and domain rules. Every new editor or list copies the machinery again, with small
drifts that turn into bugs. The goal is clean code: a new editor or list view should be mostly *its own* fields and
rules, with the shared behaviour coming from a few tested pieces.

What exists today (2026-12-14):

- **Editor lifecycle, copied ~10 times.** Seven editors have their own `validateSave`; about twelve repeat
  `navigateBack` (`HistoryNavigation.navigateUp(parent, params, dirty)`), the `beforeLeave` dirty guard
  (`AdventuresMainLayout.checkIfUserWantsToLeavePage`) and the Save/Reset enabling. `component/BaseEditorView` was
  written to share exactly this and **no view extends it**.
- **Drift already visible:**
  - Save failures: `LocationEditorView`, `AbstractItemEditorView`, `DirectionEditorView` only `LOG.error(e.getMessage())`
    — the author sees nothing; `SoundEditorView`, `PictureEditorView` show a notification.
  - Binder mode: every editor uses buffered `readBean`/`writeBean`, except `AdventureEditorView`, which uses
    `setBean` — where `binder.hasChanges()` is always false, so its leave-with-unsaved-changes guard **never fires**.
  - Extra dirty sources are bolted on ad hoc: `|| hasPendingUpload` (Picture, Sound), `|| editorHasChanges` (Command,
    SingleCommand).
- **List views, near copies.** `SoundMenuView` and `PictureMenuView` are 232 lines each and differ in ~47 lines once
  the names are swapped. Messages, Variables, Vocabulary, Locations, SubWorkflows, AllItems repeat the same shape:
  search field filtering a grid, context menu, "used where?" (a usage tracker), delete with a usage warning, duplicate.
- **Large classes:** `AdventureRunView` (649 lines; sound and input timer already extracted, picture/overlay display,
  picture clicks and the run-takeover dialog still inside), `AbstractCommandEditorView` (639; chain grid, save
  validation, storing new variables, chain move/delete), `WordEditorDialogue` (531; duplicate check, synonym cascade),
  `AbstractItemEditorView` (492; item/container form switch, re-parenting, "refuses to stop holding"),
  `ViewSupporter` (440; a grab-bag of static helpers: word binding, description formatting, collecting items /
  locations / containers, UI hints).

## Goals

- One **editor lifecycle** piece and one **list panel** piece that views *compose* (approach B, chosen by the user).
- Every editor behaves the same for: Save/Reset enabling, dirty tracking, leave guard, Back, save failures.
- Rules that don't need the UI live in plain classes, unit-testable without `BrowserlessTest`.
- Split `AdventureRunView` and `ViewSupporter` along their existing seams.
- Remove dead scaffolding (`BaseEditorView`).

## Non-goals

- Visual redesign; layouts, texts, field order and routes stay as they are.
- The action / condition editors and pickers (covered by the action-condition-registries spec).
- The play engine and `GameContext` (run-context spec).
- A generic CRUD framework or code generation.

## Anti-goals

- A deep inheritance tree with hooks for every special case (approach A).
- A building block so configurable it is harder to read than the copy it replaces: when one view needs something
  special, it does it next to the piece, not inside it.
- Changing navigation semantics proven on 2026-11-03 (see Constraints).

## Approaches considered

- **A. Revive base classes** (`BaseEditorView<T>` as a real template, `AbstractMenuView<T>`). Least new code, but Java
  has one superclass: the item and command editors already have abstract parents, and the special cases (pending
  upload as a dirty source, the location-loop question before saving a direction) become hooks in the base.
- **B. Composition** — *chosen*. Views stay plain layouts and own an `EditorLifecycle<T>` and/or an
  `EntityListPanel<T>`; non-UI rules move to plain classes. Views migrate one at a time.
- **C. Extract only the logic.** Smallest, but leaves the duplicated UI machinery — the main source of drift.

## Design

### 1. `EditorLifecycle<T>` (view/component)

Owns everything an editor does around its form, not the form itself:

- a **buffered** `Binder<T>` (`readBean` / `writeBean`); `setBean` is not offered. *(My call: one binder mode for all
  editors; `AdventureEditorView` moves to buffered mode, which makes its leave guard work.)*
- the `ResetBackSaveView` buttons and their wiring: Save enabled when dirty and valid, Reset when dirty, Escape on
  Cancel;
- **dirty state** = `binder.hasChanges()` OR any registered extra source, `addDirtySource(BooleanSupplier)`
  (pending upload, the embedded command editor's changes). The button state is refreshed on binder status changes and
  when a view calls `refresh()` after changing an extra source;
- **Back** = `HistoryNavigation.navigateUp(parent, parameters, isDirty())`, with parent class and parameters supplied by
  the view;
- the **leave guard**: the view's `beforeLeave` delegates to it (one line);
- **save**: the view supplies a `SaveStep<T>` (`void save(T bean) throws Exception`). The lifecycle validates, writes
  the bean, runs the step, then resets the dirty state. A view may also supply a **pre-save check** that can veto or
  defer saving (the Direction editor's "location loop" confirmation is such a check; it calls `proceed()` when the
  author confirms).
- **save failure** = log with stack trace + an error notification "Could not save …: <message>". *(Behaviour change,
  decided with the approach: today three editors fail silently.)*

What stays in the view: field creation and layout, binding of its own fields, loading in `beforeEnter`, page title,
and anything domain-specific (e.g. `LocationCreator.syncItemContainerDescription`) — inside its `SaveStep`.

### 2. `EntityListPanel<T>` (view/component)

A grid with the list-view behaviours, configured by the view:

- columns (the view adds them to the panel's grid);
- **search**: a field and a `BiPredicate<T, String>` filter;
- **actions** offered in the context menu and by double-click: edit (navigate to the editor), duplicate (optional),
  "used where?" (optional, given a function `T -> List<TrackedUsage>` — the existing usage trackers), delete;
- **delete**: when usages exist, the current warning dialog listing them; the delete itself is a callback;
- `refresh(items)` after a change.

`SoundMenuView` and `PictureMenuView` are the pilot: after migration they should differ only in their columns, texts,
filter and callbacks. The other list views follow; a list view that doesn't fit cleanly (e.g. `AdventuresMenuView`,
`AbstractCommandsMenuView`, `ItemsMenuView`) is left as it is rather than bending the panel — the builder decides per
view and notes why.

### 3. Plain rule classes (no Vaadin)

Move the domain rules out of the large views into classes in the same feature package, unit-tested directly. Names are
the builder's call; the cut is:

| From | What moves |
|---|---|
| `AbstractCommandEditorView` | save validation of a command provider; storing the new variables of a command; moving / deleting a command within its chain |
| `WordEditorDialogue` | duplicate-word check; the synonym-cascade decision (which words change when a word becomes a synonym) |
| `AbstractItemEditorView` | converting between item and container form (`inChosenForm`); re-parenting (`putIntoParent`); the "refuses to stop holding" check |

The views keep the dialogs and notifications and call the rule classes for the decisions.

### 4. `AdventureRunView` split

Along the seams it already has (sound and input timer were extracted earlier the same way):

- `PictureDisplay` component: current picture, overlays, `DownloadHandler` streaming, and turning a click into the
  game's column/row (`onPictureClick`) — the view passes it a listener for the click. It takes **plain values**
  (picture id or `PictureData`, the overlay list), never `GameContext`, so it is unaffected by the run-context spec,
  which changes where the view gets those values;
- `RunTakeover`: the "a game is already running" dialog and the takeover flow (`openRunConflictDialog`,
  `takeOverRun`);
- the view keeps routing (`beforeEnter`, origin, back), the input/output transcript and the wiring.

### 5. `ViewSupporter` split

Split by theme into small final utility classes *(names my call)*: `AdventureContents` (collect items, containers,
locations, item–location pairs, container labels), `DescriptionTexts` (short/long description formatting),
`WordBinding` (`bindField`, `setWord`, `getWord`), and `ViewHints` (double-click hints, `enableIfStartable`, current
user). Pure moves; callers updated with the IDE's refactoring.

### 6. Removed

`component/BaseEditorView` (unused). Each migrated view's copies of `validateSave`, `navigateBack`, the Save/Reset
wiring and `beforeLeave` bodies.

## Delivery order

Each step is releasable on its own and leaves all existing tests green:

1. `EditorLifecycle` + migrate Location and Message editors (simplest); remove `BaseEditorView`.
2. Remaining editors: Sound, Picture (dirty source), Direction (pre-save check), Item, Command, SingleCommand,
   Adventure (binder-mode switch).
3. `EntityListPanel` with Sound + Picture lists; then Messages, Variables, Vocabulary, Locations, SubWorkflows,
   AllItems as they fit.
4. Rule classes out of Command editor, Word dialogue, Item editor.
5. `AdventureRunView` split; `ViewSupporter` split.

## Constraints

- **Navigation (verified 2026-11-03):** Back must keep using `HistoryNavigation.navigateUp`; leaving a dirty form must
  stay a server-side `ui.navigate` (after a cancelled `postpone()` dialog Flow silently swallows later client-side
  navigations). `EditorLifecycle` wraps these calls, it does not replace them.
- The existing view tests (≈174 view test classes, incl. per-editor Routing/Binder/Navigation/Browserless tests) are
  the safety net and must stay green; new tests for `EditorLifecycle`, `EntityListPanel` and each rule class.
  Browserless tests run with `vaadin.copilot.enable=false` (see AGENTS-testing).
- Safari is the user's test browser: check migrated views there, not only in Chromium-based browsers
  (AGENTS-verification).
- Docs in step: `docs/specs/07-ui-and-navigation.md` (editor lifecycle and list panel), `AGENTS-views.md` (how to build
  an editor / list view now), CHANGELOG for the two behaviour changes.

## Behaviour changes (intended)

1. A failed save always shows an error notification (today Location, Item and Direction editors fail silently).
2. The Adventure editor asks before leaving with unsaved changes (its guard never fired).

Everything else must look and behave as today.

## Risk to check first

`AdventureEditorView` calls `writeBean` in ~13 places while in `setBean` mode, apparently to keep the Save/Test buttons
(`checkIfSaveAvailable`, `checkIfTestAvailable`) in step with every field change. The builder reads that flow before
switching it to buffered mode and keeps the Test button's behaviour (enabled only for a saved, startable adventure).

## Left to the builder

- Exact APIs of `EditorLifecycle` / `EntityListPanel` and names of the rule and utility classes.
- Which list views fit the panel (with a one-line reason for each that doesn't).
- Whether `ResetBackSaveView` is folded into `EditorLifecycle` or stays a separate component it uses.

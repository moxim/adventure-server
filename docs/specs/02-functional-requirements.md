# 02 — Functional Requirements

## Purpose

This chapter is the source of truth for *what users can do*. It enumerates user
stories grouped by role and codifies the cross-cutting editor navigation contract
that every authoring view must implement.

The acceptance criteria here are deliberately concrete: when a chapter says
"navigates back", a future test or screen review will check that BACK is wired,
not just that the user "returns somehow".

## Cross-cutting requirements

### Authentication

- **Login.** Anonymous users hitting any non-public URL are redirected to
  `/login`. The login form has username and password fields; failed attempts
  log the username at INFO and redirect to `/login?error`.
- **Single session per user.** Logging in from a second browser does not
  invalidate the first session, but only one session is recognised at a time.
- **Remember-me.** A signed cookie keeps the user logged in across browser
  restarts when they tick the "remember me" box.
- **Logout.** `/logout` ends the session and returns the user to `/`.
- **Post-login routing.** After authentication, `RootView` redirects:
  - ADMIN → `/admin/dashboard`
  - AUTHOR → `/author/dashboard`
  - PLAYER → `/player/library`

### Public pages

- `/about` is anonymously accessible and shows the application name, version,
  and credits.
- `/login` and `/logout` are anonymously accessible.
- Static assets under `/VAADIN/**`, `/icons/**`, `/images/**`, `/styles/**`,
  `/frontend/**`, `/favicon.ico`, `/robots.txt`, `/manifest.webmanifest`,
  `/sw.js`, `/offline.html` are anonymously accessible.

### Editor navigation contract

Every `*EditorView` MUST expose the same four-button bar (`ResetBackSaveView`):

| Button | Behaviour |
|--------|-----------|
| **BACK** | Navigate to the parent `*MenuView` (e.g. from `LocationEditorView` back to `LocationsMenuView`). If the form has unsaved changes, prompt with a `ConfirmDialog` before leaving. |
| **SAVE** | Validate via the `Binder`; if invalid, show inline field errors and do nothing else. If valid, persist the entity; depending on the editor, stay or return to the list. If saving fails, say why and keep the changes unsaved. |
| **CANCEL** | Leave without saving: the same as **BACK**, including the question when there are unsaved changes. |
| **RESET** | Reload the bound bean from its last saved state, restoring all fields. Stay on the editor. |

Unsaved-change handling is implemented in `EditorLifecycle.beforeLeave(...)` and
`AdventuresMainLayout.checkIfUserWantsToLeavePage(...)`.

### Validation feedback

| Severity | Mechanism |
|----------|-----------|
| Field-level (e.g. required field empty, command must have a verb) | Inline error via `Binder` |
| Operation failure (save error, conflict) | `Notification` (toast) |
| Destructive or blocking action (delete word in use, delete location in use) | `Dialog` |

### Confirmation dialogs

- Deleting a `Location`, `Item`, `Word`, `Command`, `Message`, or a workflow
  entry (Workflow I, Workflow II, Response or sub-workflow) MUST require explicit confirmation. Deleting an
  `Adventure` or a `Direction` (exit) currently does **not** — see
  [`07-ui-and-navigation.md` § Known gaps](07-ui-and-navigation.md#known-gaps).
- Deleting a `Word` that is referenced by any `Command` (wherever it lives,
  also in a Workflow I entry, Workflow II entry, Response or sub-workflow entry), `Item`, `Location` or
  `Direction`, or named by a Noun2, Adjective2, Preposition or Adverb condition,
  MUST be refused with a list of usages (see `WordUsageTracker`,
  `LocationUsageTracker`, `ItemUsageTracker`, `MessageUsageTracker`).
- Deleting an `Item` that an action or precondition names MUST be refused,
  wherever the command lives (location, exit, another item, pocket, Workflow I
  entry, Workflow II entry, Response, sub-workflow entry). The item's own commands do not count.
- Likewise for a `Location`: refused while an action (Move Player, or Move Item,
  List At, Create naming its item container) or a precondition (Player At, Item At)
  or an exit elsewhere names it, or it is the starting location. What lives in the
  location itself does not count.

### Page titles

Every routed view sets a title via `@PageTitle` or implements
`HasDynamicTitle`. The active title is rendered into the application header by
`AdventureAppLayout.afterNavigation(...)`. The item editor's title names the item
and the place it is in: `Edit Item: X (in Location L)`, `(in Item C)`,
`(in your pocket)` or `(Not placed)`, wherever it was opened from. The lists of
items name the holder: `Items of Location L` and `Contents of Item C`.

---

## Role: ADMIN

`@RolesAllowed("ROLE_ADMIN")` (or any view inheriting that, via the role
hierarchy).

### A1. View admin dashboard

- **As** an ADMIN
- **I want** a landing page with quick links to user management, adventure
  assignments, and overall game management
- **So that** I can perform any administrative task in two clicks
- **Acceptance:** `/admin/dashboard` renders the admin dashboard with buttons to
  *User Management*, *Adventure Assignments*, *Game Management*.

### A2. Manage users

- **As** an ADMIN
- **I want** to list, create, edit, enable/disable, and delete users
- **So that** I can grant or revoke access to the platform
- **Acceptance:**
  - `/admin/users` shows a grid of `UserData`: id, username, roles, enabled.
  - "Add New User" opens a form with username, password, role multi-select, enabled.
  - Editing a user opens the same form pre-filled.
  - Saving a user enforces username uniqueness; on conflict, a `Notification` reports it.
  - Disabling a user immediately prevents future logins (Spring Security `isEnabled()`).
  - Deleting a user requires confirmation. Deleting a user that is referenced as
    `AdventureAuthor` or `AdventurePlayer` MUST be refused or cascade per
    [`05-persistence-and-mappers.md`](05-persistence-and-mappers.md#mysql-relationships).

### A3. Manage adventure assignments

- **As** an ADMIN
- **I want** to assign authors and players to specific adventures
- **So that** the right people can edit and play each game
- **Acceptance:**
  - `/admin/adventures/assignments` shows the master list of adventures.
  - For each adventure, the ADMIN can view the current author and player list.
  - Assigning an author replaces the existing author (one-author-per-adventure
    invariant on `AdventureAuthor.adventureId` PK).
  - Assigning a player adds a row to `AdventurePlayer` with composite key
    `(adventureId, userId)`; assigning the same player twice is idempotent.
  - Removing an assignment requires confirmation.

### A4. Inherit author and player capabilities

ADMIN inherits all AUTHOR and PLAYER user stories below, by virtue of the
`ROLE_ADMIN > ROLE_AUTHOR > ROLE_PLAYER` hierarchy.

---

## Role: AUTHOR

`@RolesAllowed("ROLE_AUTHOR")` (also accessible by ADMIN via the hierarchy).

### B1. View author dashboard

- **As** an AUTHOR
- **I want** a landing page with a link to my adventures
- **So that** I can start managing my games
- **Acceptance:** `/author/dashboard` renders with a button leading to
  `/author/adventures`.

### B2. List my adventures

- **As** an AUTHOR
- **I want** to see only adventures I author
- **So that** I do not accidentally edit someone else's content
- **Acceptance:**
  - `/author/adventures` shows a grid of adventures returned by
    `AdventureAccessService.getEditableAdventuresForUser(currentUser)`. ADMINs
    see everything; AUTHORs see what they own. What an AUTHOR is assigned to
    as a player is only in `/player/library` (see C1), which the drawer's
    **Library** entry opens.
  - Double-clicking a row navigates to the `AdventureEditorView`; a
    right-click context menu offers **Edit** (same target), **Duplicate**,
    **Export** and **Delete** (see B3). An **Import Adventure** button next to
    **Create Adventure** opens the import dialog (see B3).
  - A "Run Adventure" button is enabled only when a row is selected; it
    launches `AdventureRunView` (see [C2](#c2-play-an-adventure)) with this
    adventure loaded.

### B3. Create, edit, delete an adventure

- **Acceptance:**
  - "Create Adventure" navigates to `/author/adventures/new`. Saving creates an
    `AdventureData` in MongoDB AND an `AdventureAuthor` row in MySQL pointing the
    current user at the new adventure id (handled by
    `AdventureAccessService.createAdventure`, `@Transactional` over the JPA write).
  - The grid's right-click menu offers **Duplicate**: it creates a complete,
    independent copy titled like the original with `(copy)` appended (all locations, items, pictures,
    vocabulary, messages under new ids), owned by the current user, and adds it
    to the grid (`AdventureAccessService.duplicateAdventure`). Requires write
    access to the source; saved games are not copied. Deleting either adventure never affects the other.
  - The grid's right-click menu also offers **Export**: it downloads the
    adventure as one JSON file named after its title plus the suffix
    `.adventure.json` (every character that is not a letter or digit becomes
    a dash; an empty title falls back to `adventure`). The file holds the adventure and every document it
    reaches through a `@DBRef` (pictures, sounds and their content,
    vocabulary, words); locations, containers and items are inside the adventure. See the file format in
    [05](05-persistence-and-mappers.md#adventure-files-export-and-import). It holds
    no MySQL data (authors, players) and no saved games. Requires write
    access (`AdventureAccessService.exportAdventure`); a refusal or failure is
    shown as an error notification and nothing is downloaded.
  - The **Import Adventure** button opens a dialog with a single-file
    `Upload` (accepts `.json`; the size limit is the configured
    `adventure.import.max-bytes`, default 50 MB, which the upload handler also
    enforces on the server) plus **Cancel** and **Import**; **Import** is
    enabled once a file has been uploaded and again disabled when it is
    removed. **Import** calls `AdventureAccessService.importAdventure`, which
    always creates a **new** adventure under new ids (importing never
    overwrites, and importing a file twice gives two adventures), adds
    "(imported)" to the title, and makes the importing user its AUTHOR. On success the
    dialog closes, the adventure is added to the grid and a success
    notification names it; if the file's `builderVersion` differs from the
    running build the notification adds a "please check the adventure"
    warning but the import still happens. On failure the dialog stays open,
    the grid is unchanged and an error notification shows the
    `AdventureImportException` message (or a generic text for any other
    failure). Requires the AUTHOR or ADMIN role.
  - Editing navigates to `/author/adventures/:adventureId/edit`. Title, notes,
    starting-location reference, and other top-level metadata can be modified.
    This editor's button bar is Back/Test/Save (not the four-button
    Cancel/Reset/Back/Save contract used elsewhere — see
    [§ Editor navigation contract](#editor-navigation-contract)); **Test**
    launches `AdventureRunView` in place (route `…/test`) and is gated on the
    adventure being saved, unchanged since save, and having at least one
    location. Its own body carries twelve "Manage" buttons — Locations,
    Vocabulary, Messages, Items, Pictures, Sounds, System Messages, Variables, **Workflow I**,
    **Workflow II**, **Responses** and **Sub-workflows**.
  - Deleting an adventure (right-click a row → **Delete** on
    `/author/adventures`) removes the `AdventureData` and all owned
    documents (pictures, sounds, vocabulary and words) as well as its players'
    saved games, the `AdventureAuthor` row and any `AdventurePlayer` rows. A **Delete Adventure** `ConfirmDialog`
    (`AdventuresMenuView.buildDeleteConfirmDialog`) asks first, like every
    other delete path in the app (exits included: `DirectionsMenuView.buildDeleteConfirmDialog`).
    The row disappears only after the delete succeeded; otherwise a message says that it failed.
  - Authors MUST NOT see or edit adventures they do not own, also when they are
    assigned to them as a player: every editor view and the test run load the
    adventure with `AdventureAccessService.findEditableAdventureById`, which needs
    write access, and forward to the adventures list otherwise.

### B4. Manage locations

- **Acceptance:**
  - `/author/adventures/:adventureId/locations` lists the adventure's locations.
  - `/author/adventures/:adventureId/locations/:locationId/edit` opens the
    location editor: noun & adjective (vocabulary pickers), short description,
    long description, lumen (light level, integer), an optional **Default
    Picture** (one of the adventure's pictures, see B13), commands, directions,
    items.
  - The map view at `/author/adventures/:adventureId/map` shows the picture the author chose as the adventure's
    world map (the "World Map" field of the adventure editor) with a clickable 20×20 grid; without a chosen
    picture it hints at the adventure editor. It is opened by the **The World** button of the locations list
    (just above **Edit Location**), and a **Back** button below the picture returns to that list. On the grid
    the author **places** an unplaced location in a cell or **creates** a new location right there (noun from the
    vocabulary, optional adjective and short description), **replaces** a placed one, **connects** two placed
    locations with directions and **removes** a placed location from the map (a mode toggle chooses which).
    Removing asks which of the location's directions go with it, those leading away and those leading to it
    (checkboxes, none ticked at first); the location itself stays, unplaced. The cell of the adventure's start
    location shows a yellow star.
  - A location MUST be referenced by the adventure's starting-location id or by
    at least one direction; orphan locations may exist during editing but are
    flagged.
  - Deleting a location is refused if any direction or command targets it.

### B5. Manage items

- **Acceptance:**
  - Two scopes are exposed:
    - `/author/adventures/:adventureId/items` shows every item, in
      the locations, in other items, in the player's pocket or not placed, and
      creates new ones in any of these places (`AllItemsMenuView`).
    - `/author/adventures/:adventureId/locations/:locationId/items` shows the
      items in one location (`ItemsMenuView`).
  - The item editor at `…/items/:itemId/edit` (or `…/items/new`) lets the author
    set noun & adjective, short and long description, `isContainable`,
    `isWearable`, and shows where the item starts (**Starts in**). An item can
    start in a location, in another item, in the player's pocket, or not be placed at all.
  - Leaving the item editor (**Back**, **Cancel**, **Save**) returns to the list it was opened from, also after a visit
    to the item's commands: all items, the location's items, or the contents of the item that holds it.
  - Items can be moved between containers via `MoveItemAction` at runtime; in
    the editor, **Move to…** in the item lists changes where an item starts.

### B6. Manage directions

- **Acceptance:**
  - `/author/adventures/:adventureId/locations/:locationId/directions` lists
    exits from a location.
  - The editor at `…/direction/:directionId/edit` (or `…/direction/new`)
    captures the destination location, the verb command (e.g. *north*), and a
    flag for whether the destination must be mentioned in the command.

### B7. Manage commands

- **Acceptance:**
  - `/author/adventures/:adventureId/locations/:locationId/commands` lists the
    location's commands (read-only summary grid); double-click a row, or
    right-click it for **Edit**, to open the full `CommandEditorView`.
  - The editor lets the author build a command from:
    - A `CommandDescription` (verb + optional adjective + optional noun, all
      drawn from the adventure's vocabulary — no free-text entry).
    - An ordered list of PreConditions, combined with AND. There is no
      separate "Not" entry to pick; each precondition row carries a
      **Negate** checkbox that wraps it in a `NotConditionData` when
      checked. There is no And/Or composite in the current data model —
      "either of these" logic is expressed as separate Command Chain
      variants instead (below).
    - An ordered list of Actions, all run in sequence when the command
      fires (no primary/follow-up split at the data level — see
      [`03-domain-model.md` § Commands and chains](03-domain-model.md#commands-and-chains)).
  - **Command Chain.** Multiple commands may share the same
    `CommandDescription`; they form a `CommandChainData` and the engine
    (and the `CommandEditorView`'s "Command Chain" grid) tries them **in
    order**, running every one whose PreConditions all pass (until one that
    contains a Break action has run). To add a new
    variant to an existing chain, create a new command with the same
    verb/adjective/noun and save; to remove one variant, right-click its
    row in the Command Chain grid.
  - Action sub-editors are listed in `ActionEditorRegistry`, one entry per
    type in four catalogues (items, variables, media, flow), which also feed
    `ActionSelector` and the command grids' text; all 22 authorable action types have editors —
    Message, Describe, Take, Drop, Wear, Remove, MovePlayer, MoveItem,
    Inventory, Quit, SetVariable, IncrementVariable, DecrementVariable,
    Create, Destroy, Light, and Break (see
    [`07-ui-and-navigation.md` § Action editor factory](07-ui-and-navigation.md#action-editor-factory)).
    `ActionSelector`'s dropdown lists them alphabetically by display name;
    picking one and clicking **Add** hands the new `ActionData` to a
    listener (`ActionEditorSelectedListener.onEditorSelected(ActionData)`)
    — the caller (`ActionListEditor`) creates the matching editor via
    `ActionEditorFactory`, mirroring how `ConditionSelector` /
    `ConditionListEditor` already worked.
  - Condition sub-editors are listed the same way, in
    `ConditionEditorRegistry` (catalogue `ConditionEditors`), which also feeds
    `ConditionSelector` and the command grids' text; all 14 selectable condition types have editors,
    including `ChanceCondition` (a random-roll gate) and the four
    ambient-state conditions `PrepositionCondition`, `AdverbCondition`,
    `Noun2Condition`, `Adjective2Condition`, and, in Workflow II and sub-workflow entries only,
    `ClickedCondition` (a click in an area of the picture grid, a second input
    stream) and `TimeoutCondition` (the player did nothing in time, see
    B15); see
    [`04-runtime-engine.md`](04-runtime-engine.md) for what these check.
    `NotConditionData` is applied structurally via the Negate checkbox
    above rather than being one of the 14 selectable kinds. Its dropdown
    is likewise sorted alphabetically by display name.

### B8. Manage messages

- **Acceptance:**
  - `/author/adventures/:adventureId/messages` lists message snippets.
  - The editor lets the author set a summary (a short free-text label, not
    required to be unique) and the body. Messages are referenced from
    `MessageAction` by their generated id, so changing a summary never
    breaks a reference.
  - An editor address whose id names no message (a stale link to a deleted one)
    opens an empty "New Message" form, without a notification.

### B8a. Manage variables

- **Acceptance:**
  - `/author/adventures/:adventureId/variables` lists the variables the
    adventure stores and those only a command names (a variable typed into a
    Set Variable action of a location or item command is not stored by the
    adventure), except the engine's own (`VISITED`, `TURNS`, `PROMPT`,
    `TIMEOUT_SECONDS`, `TIMEOUT_START_ONLY`). Each row shows the starting
    value (empty when only commands name the variable) and how many actions
    and conditions name it (`VariableUsageTracker`).
  - Deleting a variable that a command still names MUST be refused. **Remove
    unused** deletes every stored variable that no command names, after a
    confirmation that lists them.
  - Not done: a saved game that holds a deleted variable still sets it when
    loaded; nothing reads it, but *Diagnose Variables* would show it.

### B9. Manage vocabulary

- **Acceptance:**
  - `/author/adventures/:adventureId/vocabulary` shows the word list with
    filtering (`WordFilter`).
  - "Create Word" opens `WordEditorDialogue` with text and `Word.Type` (NOUN /
    ADJECTIVE / VERB, plus `CONJUNCTION` and `PRONOUN`; the engine seeds none of them).
  - A word can be made a synonym of another word; synonyms resolve to the
    canonical form during parsing.
  - When a word is saved with a new synonym, `WordEditorDialogue` detects
    any other words that still point to the old synonym and offers a
    confirmation dialog ("Update All" / "Skip"). The dialog warns when
    synonym adoption would mutate `Word.Type` for the affected words.
  - Deleting a word is refused if any command, item, location, or direction
    references it; the dialog enumerates usages.

### B10. Manage workflow: Workflow I, Workflow II and Responses

- **As** an AUTHOR
- **I want** to define commands that apply no matter where the player is —
  some that run every turn, some that run whenever a location is described,
  some that answer specific typed commands nothing local handles
- **So that** I can build global mechanics — ambient events, hazards, a
  win/lose check — and adventure-wide answers to verbs such as help or quit, without
  repeating a command on every location
- **Acceptance:**
  - All three editors are built from one shared component,
    `CommandListEditorView` (grid of commands + a single-command editor),
    with a **Back / New / Delete / Save** button set. Delete prompts a
    `ConfirmDialog`. Each command is built the same way as a location
    command: `CommandDescription` + ordered PreConditions + ordered
    Actions, using the same sub-editor components. None of the lists has a
    Command Chain concept; each command stands alone.
  - **Workflow II** — `/author/adventures/:adventureId/workflow2`
    (`WorkflowTwoEditorView`), reached via **Workflow II** on
    `AdventureEditorView`, edits `WorkflowData.commands`. These run
    automatically after **each parsed sub-command** (so a conjunction-joined
    turn runs them more than once), once that sub-command has been dispatched.
    The verb is **not** required here. **A Workflow II entry with an unmet
    precondition is not silent:** if a precondition (or the command) reports
    a message on failure, that message is shown **every time** the
    precondition is unmet. The editor's own help text warns of this
    explicitly.
  - **Responses** — `/author/adventures/:adventureId/responses`
    (`ResponsesEditorView`), reached via **Responses** on
    `AdventureEditorView`, edits `WorkflowData.interceptorCommands`. A
    Response is tried only as a **fallback** — when the player's verb (and
    adjective/noun, if set) matches it exactly **and** nothing in the
    current location or the player's pocket handled that verb. A location or
    item command sharing the same verb/adjective/noun therefore **wins over**
    the Response. The verb **is** required. The help, inventory, quit and
    look/describe verbs are ordinary Responses (Message, Inventory, Quit, Look and Examine
    actions) that the author defines.
  - **Workflow I** — `/author/adventures/:adventureId/workflow1`
    (`WorkflowOneEditorView`), reached via **Workflow I** on
    `AdventureEditorView`, edits `WorkflowData.workflowOne` (stored as `arrivalProcesses`). These run
    automatically whenever a location's description is shown — on arrival by
    movement and again on every explicit look / describe — after the
    description itself. The list is adventure-wide, so an entry needs a
    *player is at* precondition to apply to one location only, and there is
    no "only once" behaviour unless the author adds a guard condition. The
    verb is **not** required, and verb / adjective / noun are not matched
    against the player's input (they only label the entry).

### B11. Manage system messages

- **As** an AUTHOR
- **I want** to reword or translate the built-in engine messages for one
  adventure
- **So that** an adventure can run in another language, or match its own
  tone, without the messages leaking between adventures
- **Acceptance:**
  - `/author/adventures/:adventureId/system-messages` (`SystemMessagesView`),
    reached via **Manage System Messages** on `AdventureEditorView`, shows
    a grid of every entry in the fixed `SystemMessageKey` catalog with its
    current text. Double-click a row to open an edit dialog showing the
    original English, the translator-facing description and source
    location, and an editable text area.
  - Entries can only be **edited** — never created, deleted, or renamed.
  - Storage is **sparse**: a `SystemMessageData` row (in
    `AdventureData.systemMessages`) is written only the first time an entry
    is changed from its default; an unedited entry has no row and reads as
    `SystemMessageKey.defaultText()`.
  - Saving validates that the new text uses **exactly** the placeholders
    (`%s` / `%n$s`) of the original (`PlaceholderSpec`); a mismatch is
    refused with a `Notification`.

### B12. Inherit player capabilities

AUTHORs can also browse and play adventures they have been granted player
access to (or, by hierarchy, all adventures); the player flow is described
below.

---

### B13. Manage pictures

- **As** an AUTHOR
- **I want** to upload illustrations for my adventure and show them to the player
- **So that** locations (and scripted moments) have an image beside the text
- **Acceptance:**
  - **Pictures** on `AdventureEditorView` opens
    `/author/adventures/:adventureId/pictures` (`PictureMenuView`): a **Pictures: N**
    count, **Edit Picture**, **Create Picture**, **Back**, a name search, and a
    grid with a thumbnail **Preview**, the **Name** and a **Used** count.
    Double-click, or right-click → **Edit**, **Find Usage**, **Delete**.
  - The editor (`…/pictures/:pictureId/edit`, alias `…/pictures/new`) takes a
    required **Name** and one uploaded image: PNG, JPEG or WebP, **at most 2 MB**.
    The file's content is checked by its magic bytes, not its name — a file
    that is not really a PNG / JPEG / WebP, or one over 2 MB, is rejected with an
    error notification. A preview shows the staged image. **Save** needs a name
    and an image (stored or staged); **Reset** discards a staged upload.
  - Deleting a picture that is still referenced (as a location's default
    picture, as the world map, or by a Picture or Overlay action) is refused:
    the usage list is shown instead
    of the confirmation dialog. An unreferenced picture asks for confirmation,
    then is removed from the adventure and from the database. "Referenced"
    covers every place a command can hold actions: location commands, exits,
    items (in locations or in the player's pocket), the workflow lists and the sub-workflows.
  - The **Picture** action ("Show a picture to the player until the next move,
    look, or picture action") picks one picture of the adventure from a
    required combo box.
  - The **Overlay** action takes a start cell (X the column, Y the row, each 0
    to 19), a width and a height in cells (X + width and Y + height at most 20,
    so from column 16 the width is at most 4; both 0 or more, 1 in a new
    action) and a picture, all required, and lays that picture, stretched to
    the area, over the picture on show. It shows no text and does nothing if no
    picture is on show or the width or height is 0. A later overlay on exactly
    the same area replaces the earlier one; any other is drawn on top. The
    overlays go when another picture is shown, stay on a look, and are not part
    of a saved game. Actions stored without a width and height have 1 × 1.

### B14. Manage sounds and the PLAY action

- **As** an AUTHOR
- **I want** to upload mp3 sounds for my adventure and play or stop them from my commands
- **So that** scripted moments can be heard as well as read
- **Acceptance:**
  - **Sounds** on `AdventureEditorView` (with a read-only **Total Sounds** field) opens
    `/author/adventures/:adventureId/sounds` (`SoundMenuView`): a **Sounds: N** count, **Edit Sound**,
    **Create Sound**, **Back**, a name search, and a grid with a **Play** button, the **Name**, the **Size** and a
    **Used** count. Double-click, or right-click → **Edit**, **Find Usage**, **Delete**.
  - The editor (`…/sounds/:soundId/edit`, alias `…/sounds/new`) takes a required **Name**, unique within the
    adventure (compared trimmed and ignoring case), and one uploaded file: an mp3 of **at most 6 MiB** whose name ends
    in `.mp3` (any case). The MIME type is not checked, as it differs by browser. The file's first bytes are checked too (an ID3 tag or an MPEG Layer III frame header); a file
    that is named otherwise, is not an mp3 or is too large is rejected with an error notification. **Save** needs a name
    and a file (stored or staged); **Reset** discards a staged upload; a play button plays the staged or stored file.
    The name can be changed and the file replaced; **Delete** is offered for a stored sound.
  - Deleting a sound that a PLAY action uses (anywhere a command can hold actions, as for pictures) is refused: the
    usage list is shown instead of the confirmation dialog. An unused sound asks for confirmation, then is removed
    from the adventure, with its audio bytes. Deleting an adventure deletes its sounds; duplicating, exporting and
    importing an adventure carry them.
  - The **Play** action takes a sound (stored by id) and a whole number 0 to 99. A number from 1 to 99 plays the sound
    that many times in a row, starting at once; 0 stops every copy of the sound that is playing. A PLAY never
    interrupts other sounds, and a second PLAY of a playing sound starts another copy. Sounds keep playing when the
    player moves to another location. When the game ends or on quit, the sounds playing stop, but a sound the
    ending command itself started is heard; leaving the play screen and restarting the adventure in the same view stop
    everything. The action is silent and always succeeds; a sound that no longer
    exists is skipped. Sounds are not saved with a saved game.
  - Playing happens in the browser: the engine queues the instruction (`GameContext.playSound`) and
    `AdventureRunView` hands the queue to the page after every turn. The page plays each sound at once; a copy
    the browser refuses (autoplay rules: no interaction with the page yet, e.g. after a reload) waits and starts at
    the player's next key press, click or touch. A PLAY with 0 and stopping all sounds drop waiting copies too.
    The audio is served with byte-range support (206/416), which Safari needs. Audio bytes are fetched only when a
    sound is played or previewed; an adventure run does not load them with the adventure.

### B15. Let the game move on when the player does nothing

- **As** an AUTHOR
- **I want** a time limit on the player's input, and to react to it
- **So that** things can happen while the player hesitates
- **Acceptance:**
  - The **Time** action takes a duration in whole seconds, 0 to 999, and the checkbox **Only while nothing has been
    typed** (off in a new action). 0 switches the timeout off. Every game starts with it off, and it stays set until
    another Time action changes it. The action is silent.
  - When the player does nothing for that long, the game tells system message 35 ("Time passes..."), runs the
    Workflow II (no Responses, location or item commands, or Workflow I of its own) and asks its usual question.
    This repeats until the timeout is switched off or the game ends. A timeout is not a turn.
  - The **Timeout** condition, offered only in Workflow II and sub-workflow entries, is true only during such a run.
  - Checkbox off: every key press in the input starts the countdown again, so it can run out in the middle of a line;
    the typed text stays. Checkbox on: the countdown runs only while the input is empty, and starts anew when it is
    cleared.
  - A timeout never reaches the game after a line was sent. One that runs out just before the line is sent is played
    first, then the line. The countdown pauses while the tab is hidden
    and starts afresh when it is shown. If a timeout run fails with an error, the countdown stays off until the next
    input.
  - The settings are the variables `TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY`, saved with a saved game; a value set by
    hand of 0 or less is off, above 999 counts as 999.
  - PAW's timeouts on "More." and ANYKEY are not offered; the game has neither.

### B16. Manage sub-workflows

- **As** an AUTHOR
- **I want** named tables of entries that my other tables can call
- **So that** one check or one character's behaviour lives in one place (PAW's `PROCESS`)
- **Acceptance:**
  - **Sub-workflows** on `AdventureEditorView` opens `/author/adventures/:adventureId/subworkflows`: name,
    number of entries and "Used by", with create, rename, find usage and delete. A name MUST be given and
    be unique within the adventure, ignoring case.
  - Deleting a table that is called from somewhere else MUST be refused with the list of callers; calls from
    its own entries do not count.
  - A table's entries are listed in the author's order, cannot be sorted by column, and can be moved up and
    down. A new entry goes to the end; editing keeps the place. All three words are optional, the noun `~`
    and the Clicked and Timeout conditions are offered.
  - The **Call** action, offered in every action list, runs a table and then carries on with the next action.
    Called from Workflow I or II every entry runs; from a Response, a location or item command or an order,
    only those matching the typed words. A table called from a table behaves like its caller.
  - The **Exit** action leaves the table being run.
  - The run-time rules are in [`04-runtime-engine.md` § Sub-workflows](04-runtime-engine.md#sub-workflows).

## Role: PLAYER

`@RolesAllowed("ROLE_PLAYER")` (also accessible by AUTHOR and ADMIN via the
hierarchy).

### C1. Browse the library

- **As** a PLAYER
- **I want** a list of adventures I have access to
- **So that** I can choose what to play
- **Acceptance:** `/player/library` (`PlayerLibraryView`) lists adventures
  returned by `AdventureAccessService.getAdventuresForUser(currentUser)`
  filtered for player access (`AdventurePlayer` rows). A "Run Adventure"
  button is enabled once a row is selected; double-clicking a row does the
  same thing directly.

### C2. Play an adventure

The in-browser play surface is implemented: `AdventureRunView`, backed by
`AdventureRunSession` / `AdventureRunSessionFactory`
(`server/engine/`), and drives `GameLoop` / `GameContext`. It is reached three
ways — a player's "Run Adventure" from a library, an author's "Run Adventure"
from `/author/adventures`, or an author's **Test** from `AdventureEditorView` —
all landing on the identical view; only the **Back** destination and the
page title (`"Playing: …"` for the library origin, `"Test: …"` for the two
author origins) differ by origin.

- **As** a PLAYER
- **I want** to type natural verb-noun commands and see the game respond
- **So that** I can experience the adventure
- **Acceptance:**
  - Entering the view auto-submits `look`, so the current location's long
    description renders immediately, spoken by "Narrator" in a
    `MessageList` transcript. A `MessageInput` below accepts further
    commands, each echoed under the player's own username before the
    response renders.
  - Input runs through `Parser` → `GameLoop.processCommand` →
    `CommandExecutor` (pocket/location dispatch first; Workflow Responses
    only as a fallback for a verb nothing local handled). `Parser` splits
    the line into a `CommandSequence` of sub-commands on `and` / `then` /
    `.`; `GameLoop` runs them in order — running Workflow II
    before each — and stops at the first that fails or can't be understood.
    A missing verb is inferred
    from the previous sub-command of the same line, and `it` resolves to the last-mentioned
    noun (an unresolved `it` tells a message and ends the turn). Resulting
    messages are appended to the transcript.
  - The core verbs `look` (+ `l`/`desc`/`examine`/`x`), `inventory` (+
    `i`), `help`, `quit` (+ `exit`/`bye`), plus `and` (+ `then`) and `it`,
    are always available, registered directly by
    `AdventureRunSessionFactory` — independent of the adventure's own
    vocabulary/special-word setup. `take`/`get`, `drop`, `wear`, `remove`
    work only for items the author has actually made
    containable/wearable.
  - **Picture panel.** Above the transcript, a panel shows the *current
    picture* (`GameContext.currentPictureId`), scaled to fit (at most 640×480),
    and hides itself when there is none. It is refreshed after the opening
    arrival and after every submitted line. The picture changes on arrival at
    a location (its default picture on the **first** visit only — a repeat
    visit clears it), on every explicit look / describe (unless the location
    is too dark to see), and when a **Picture** action runs. **Overlay** actions
    lay further pictures over areas of it. See
    [`04-runtime-engine.md` § Pictures](04-runtime-engine.md#pictures).
  - Re-renders the current location whenever the player moves
    (`MovePlayerAction`).
  - On `quit`, the session ends (input disabled, a farewell line shown);
    the player then clicks **Back** to return to the library (or, for an
    author, to wherever they launched from).
  - `save`/`load` work when the author binds `save ~` / `load ~` Responses to
    the Save Game / Load Game actions (see
    [`04-runtime-engine.md` § Saving and loading games](04-runtime-engine.md#saving-and-loading-games)):
    each player has 10 saved games per adventure. An adventure is loaded only when a
    run starts (`AdventureRunSessionFactory` via `RunLoader`); the former
    console `load` command (which took an adventure id) was removed with the CLI runner
    (`MiniAdventure` / `AdventureClient`).

> **Isolation:** the engine state is scoped to the Vaadin session, so
> several players can run games at once. Within one browser session only
> one run is active; starting a second shows a dialog offering to end the
> other game. See
> [`04-runtime-engine.md` § AdventureRunSession](04-runtime-engine.md#adventurerunsession-the-in-browser-play-surface).

---

## Functional invariants

These are *system-level* invariants that emerge from the user stories and
should be enforced by the implementation, not just by the UI:

1. **Ownership.** Every adventure has exactly one row in `AdventureAuthor`
   (PK on `adventureId` enforces this). A user cannot be an author of an
   adventure they do not own.
2. **Read access.** A user MAY read an adventure iff they are ADMIN, **or**
   they author it (`AdventureAuthor`), **or** they have a row in
   `AdventurePlayer` for it. The check lives in
   `AdventureAccessService.canRead`.
3. **Write access.** A user MAY write an adventure iff they are ADMIN **or**
   they author it. Players never write. Check in
   `AdventureAccessService.canWrite`.
4. **Vocabulary uniqueness.** Within an adventure, two words MUST NOT have the
   same `(text, type)` pair. The `WordEditorDialogue` enforces this.
5. **Synonym chains terminate.** A word's synonym chain MUST resolve to a
   non-synonym; cycles are rejected at save time.
6. **Container capacity.** A container at capacity refuses the item and
   says so. Items that are not containable are refused, too, except by a Create
   action.
7. **Worn items are carried.** Dropping a worn item triggers a follow-up
   `RemoveAction` (the former drop wiring); the noun-driven
   `AutoDropAction` (AutoDrop) instead *refuses* to drop a worn item (`SM24`).
8. **Built-in verbs.** The run vocabulary always seeds `describe` (synonyms look, l, desc,
   examine, x), `inventory`, `help` and `quit`; `VocabularyData` has no special-word slots.
   `describe` without a noun shows the location, with the noun of an item here that item's
   long description, and with any other noun `SM26`.

## Source pointers

- `src/main/java/com/pdg/adventure/view/RootView.java`
- `src/main/java/com/pdg/adventure/view/login/LoginView.java`,
  `src/main/java/com/pdg/adventure/view/login/LogoutView.java`
- `src/main/java/com/pdg/adventure/view/component/EditorLifecycle.java`,
  `src/main/java/com/pdg/adventure/view/component/ResetBackSaveView.java`
- `src/main/java/com/pdg/adventure/view/admin/{AdminDashboardView,UserManagementView,AdventureAssignmentView}.java`
- `src/main/java/com/pdg/adventure/view/author/AuthorDashboardView.java`
- `src/main/java/com/pdg/adventure/view/adventure/{AdventuresMenuView,AdventureEditorView}.java`
- `src/main/java/com/pdg/adventure/view/location/{LocationsMenuView,LocationEditorView,LocationMapView}.java`
- `src/main/java/com/pdg/adventure/view/item/*`
- `src/main/java/com/pdg/adventure/view/direction/*`
- `src/main/java/com/pdg/adventure/view/command/*`
- `src/main/java/com/pdg/adventure/view/message/*`
- `src/main/java/com/pdg/adventure/view/vocabulary/*`
- `src/main/java/com/pdg/adventure/view/player/PlayerLibraryView.java`
- `src/main/java/com/pdg/adventure/view/adventure/AdventureRunView.java`
- `src/main/java/com/pdg/adventure/view/workflow/{WorkflowMainLayout,CommandListEditorView,WorkflowTwoEditorView,ResponsesEditorView}.java`
- `src/main/java/com/pdg/adventure/view/systemmessage/{SystemMessagesView,SystemMessageEntry}.java`
- `src/main/java/com/pdg/adventure/server/engine/{AdventureRunSession,AdventureRunSessionFactory}.java`
- `src/main/java/com/pdg/adventure/server/parser/{Parser,CommandSequence}.java`
- `src/main/java/com/pdg/adventure/server/security/service/AdventureAccessService.java`

## Known gaps

- **One active run per browser session.** Engine state is per Vaadin
  session; a second run in the same browser session must explicitly take
  over the first.
- **Saved games are restored in place.** An item the author added after a save keeps
  its current position on `load`; numbers above 10 are not words, so `save 11`
  behaves like a bare `save`; saves cannot be deleted. There is no
  player-facing cross-adventure load (the CLI's `load` command went away with
  `MiniAdventure`).
- **AI-augmented descriptions.** Authors cannot yet ask the system to enrich a
  description; `DescribeAction` has the integration code commented out.
- **Self-service signup.** No public registration view; ADMIN must create users
  manually.
- **Audit log.** No record of who changed what when; only Spring Data's
  `@CreatedDate` / `@LastModifiedDate` on `DatedData`.

# 01 — Product Overview

## Purpose

This chapter establishes *what* Adventure Builder is, *who* uses it, and *what* the
top-level capabilities are. It does not prescribe implementation; later chapters do.

## Vision

Adventure Builder is a **web platform for authoring and running text-based adventure
games**. A small team of authors creates self-contained adventures by composing
locations, items, vocabulary, commands, and messages in a browser. Players sign in
to a library of published adventures and play them turn-by-turn through a parser.

The platform is single-deployment and multi-user, with a strict role hierarchy.
Production-grade payments, marketplaces, social features, and an external API are
deliberately out of scope for the present specification.

## Target users and roles

The system has exactly three roles, in a strict hierarchy:

```
ROLE_ADMIN   ⊃   ROLE_AUTHOR   ⊃   ROLE_PLAYER
```

(`⊃` reads "inherits all permissions of".)

| Role | Persona | Primary jobs |
|------|---------|--------------|
| **ADMIN** | The platform operator. | Manage users (create/disable, assign roles); assign authors and players to specific adventures; oversight. Inherits AUTHOR and PLAYER capabilities. |
| **AUTHOR** | A game designer. | Create, edit, and delete adventures they author. Manage every nested concept inside their adventure: locations, items, directions, commands, messages, vocabulary. Inherits PLAYER capabilities. |
| **PLAYER** | An end user. | Browse the library of adventures they have been assigned to, and play them. |

Role inheritance is enforced both at the URL level (Spring Security
`RoleHierarchy` bean) and at the view level (`@RolesAllowed`); see
[`06-security-and-access-control.md`](06-security-and-access-control.md).

A bootstrap admin (`admin`, with a random password that is written to the log once) is seeded
by `DataInitializer` if there is no user `admin`. This is a development convenience; a production
rebuild SHOULD take the password from a secret instead of logging it.

## Top-level capabilities

The product provides the following capabilities. Each capability is expanded into
user stories in [`02-functional-requirements.md`](02-functional-requirements.md)
and into UI structure in [`07-ui-and-navigation.md`](07-ui-and-navigation.md).

### A. Authentication and session

- Form-based login at `/login`.
- Single active session per user.
- Optional remember-me cookie, signed with a configured key.
- Role-aware post-login routing: `RootView` redirects each user to their highest-
  privilege dashboard.

### B. User and access administration (ADMIN)

- CRUD over users (create, set roles, enable/disable).
- Assign authors and players to specific adventures (one author per adventure;
  many players per adventure).
- View overall adventure list across all authors.

### C. Adventure authoring (AUTHOR)

- Create, edit, and delete adventures the author owns.
- For each adventure, manage:
  - **Locations** — name, descriptions, light level, items, directions, commands.
  - **Items** — name, descriptions, container/wearable flags, parent container.
  - **Vocabulary** — nouns, adjectives, verbs, synonyms, and the special verbs
    (take, drop, look, examine, inventory, go, help, quit, save, load).
  - **Directions** — exits between locations, gated by a command.
  - **Commands** — verb/adjective/noun triggers that run an ordered list of
    Actions when their PreConditions hold. Multiple commands sharing one
    verb/adjective/noun form a **Command Chain**, tried in order until one
    passes.
  - **Messages** — reusable text snippets emitted by `MessageAction`.
  - **Pictures** — images (PNG, JPEG or WebP, up to 2 MB) uploaded per adventure
    via `PictureMenuView` ("Pictures") and shown in a panel above the play
    transcript: a location's optional *default picture*, or any picture shown
    by a **Picture** action.
  - **System messages** — the fixed catalog of built-in engine text
    (`SystemMessageKey`), reworded or translated per adventure via
    `SystemMessagesView` ("Manage System Messages"). Entries can only be
    edited, never created or deleted; storage is sparse (a row exists only
    once an entry is changed from its default).
  - **Workflow** — the adventure's *global* commands, built from the same
    CommandDescription + PreConditions + Actions shape as location commands,
    in four kinds:
    - **Workflow II** (`WorkflowTwoEditorView`, button "Workflow II") runs
      automatically after every parsed sub-command, regardless of the
      player's location.
    - **Workflow I** (`WorkflowOneEditorView`, button "Workflow I") runs automatically
      whenever a location's description is shown — on arrival by movement and
      on an explicit look / describe. It applies to the whole adventure; a
      *player is at* precondition scopes one to a location.
    - **Responses** (`ResponsesEditorView`, button "Responses") are a
      *fallback*: one fires only when the player's verb (and adjective/noun,
      if set) matches exactly **and** no location or pocket command handled
      that verb. The help / inventory / quit / look/describe
      verbs are ordinary Responses (the Look, Examine, Inventory and Quit actions);
      a Response sharing a verb with an authored location/item command now
      loses to it.
    - **Sub-workflows** (`SubWorkflowsMenuView`, button "Sub-workflows") are
      named tables of entries, which run only when a **Call** action calls them.
- Visualise the adventure as a location map (`LocationMapView` — the world-map
  picture with a 20 × 20 grid on which the author places, replaces, connects and
  removes the adventure's locations; the start location is starred).
- Save/Reset/Cancel/Back semantics consistent across nested editor views
  (see
  [`02-functional-requirements.md`](02-functional-requirements.md#editor-navigation-contract));
  `AdventureEditorView` itself is the one exception, with a simpler
  Back/Test/Save bar instead.

### D. Adventure play (PLAYER)

- Browse a library of adventures the player has been granted access to.
- Launch and play an adventure turn-by-turn through a parser interface that
  accepts verb [adjective] noun input, processes a sentence, runs PreConditions,
  executes the matching Action, and emits text output.

### E. Author tooling

- Vocabulary picker components prefilled with the adventure's words.
- Word-usage tracking: every vocabulary word, item, and location can show the
  list of commands and other entities that reference it (`*UsageTracker`).
- Confirmation dialogs for destructive operations and unsaved-change checks
  before navigating away from an editor.

### F. Operability

- Embedded Mongo for tests; Dockerised Mongo and MySQL for local development.
- Vaadin frontend hot-deploy in dev; ahead-of-time compiled frontend in
  production (`-Pproduction`).
- JaCoCo coverage at `target/site/jacoco/`.
- OWASP dependency-check plugin (`mvn dependency-check:check`).
- GitHub Actions CI on push to `main` with SonarQube.

## What the product is **not**

| Not in product | Why it matters here |
|----------------|--------------------|
| A REST or GraphQL API for external clients | All interaction is through Vaadin views; do not introduce DTOs or controllers expecting external consumers. |
| A marketplace, payments, or licensing layer | The library shows assigned adventures; there is no purchase flow. |
| Real-time collaboration on the same adventure | Editor views are single-author; concurrent edits are not designed for. |
| Social features (comments, ratings, profiles) | Out of scope. |
| Self-service signup | Users are created by an ADMIN. There is no public registration page. |
| Email or notifications | The system never sends mail. |

## In-scope but explicitly aspirational

These are referenced by the current code but not yet wired up. They appear in
"Known gaps" sections of the relevant chapters and are consolidated in
[`09-rebuild-blueprint.md` § Roadmap](09-rebuild-blueprint.md#roadmap--known-gaps-consolidated):

- **AI-augmented descriptions.** `DescribeAction` contains commented-out Spring AI /
  Ollama wiring; the long-term intent is to allow authors to enrich location and
  item descriptions through a configured LLM. The spec describes the integration
  shape; a rebuild MAY ship it as a feature flag.
- **NLP command parser.** The current parser is vocabulary-token based. It now
  splits a line into a *sequence* of sub-commands on `and` / `then` /
  `.`, infers a missing verb from the previous sub-command, and resolves the
  pronoun `it` to the last-mentioned noun; it still does not handle
  prepositions ("put X in Y"), multi-noun objects, or articles. The product
  intends a richer parser eventually; the spec leaves this as a clearly
  pluggable interface.
- **Module split.** The current `server` module is intended to be carved into
  `backend`, `editor`, `player`, and `api` Maven modules. The spec is written so
  that this split is a refactor, not a redesign.

## Glossary

This is the canonical list. Other chapters reference it.

| Term | Definition |
|------|-----------|
| **Adventure** | The root aggregate. A self-contained game: title, starting location, set of locations, vocabulary, message catalog, and the player's pocket (a container). One owner (`AdventureAuthor`); zero-to-many players (`AdventurePlayer`). |
| **Location** | A `Thing` extended with directions and an item container. Has a *lumen* (light level) and a visit counter. Players move between locations through directions. |
| **Direction** | An exit from one location to another. Carries its own `Command` so the verb that triggers it (e.g. *north*, *enter*, *climb*) is data, not hard-coded. |
| **Item** | A `Thing` that is `Containable` (can be placed in a container) and optionally `Wearable`. May be in a container or in a location. |
| **Container** | A `Thing` that owns a list of `Containable`s with a capacity. The player's *pocket* is a container; locations have a container; items can be containers. |
| **Thing** | Base abstract for every described object: holds a description provider and a map of commands. Both `Location` and `Item` extend it. |
| **Vocabulary** | The dictionary an adventure understands. A `Vocabulary` wraps a `VocabularyData` and exposes lookup, synonym creation, and the special-word slots. |
| **Word** | A string + a `Word.Type` + an optional synonym pointing at the canonical word. Five types: `NOUN`, `ADJECTIVE`, `VERB` (author-creatable), plus `CONJUNCTION` (`and` / `then`) and `PRONOUN` (`it`) — the last two are ordinary vocabulary entries the author creates in the type picker (`WordEditorDialogue`); the engine seeds only the save/load slot numbers. |
| **Command** | A unit composed of a `CommandDescription` (verb/adjective/noun), a list of `PreCondition`s, and an ordered list of `Action`s (all run in sequence when the command fires). |
| **Command Chain** | Multiple `Command`s that share one `CommandDescription`; the engine tries them in order and runs every one whose `PreCondition`s all pass (a `BreakAction` stops the walk). This is how one verb/noun pair can behave differently depending on game state. |
| **CommandDescription** | A 3-slot tuple `(verb, adjective?, noun?)` produced by the parser and used by the matcher to find a `Command`. |
| **Action** | A side-effect executed when a Command's PreConditions all pass. Returns an `ExecutionResult`. 22 concrete kinds, all authorable (see [`04-runtime-engine.md`](04-runtime-engine.md#action-catalog)). |
| **PreCondition** | A boolean predicate evaluated in the current `GameContext`; gates an Action. 11 concrete kinds, 10 of them directly selectable — `NotCondition` is applied via a per-row Negate toggle instead (see [`04-runtime-engine.md`](04-runtime-engine.md#precondition-catalog)). |
| **GameContext** | The runtime carrier: current location, player pocket, message holder, workflow, variable provider, and an injectable output sink (default `java.lang.IO::println`). |
| **Workflow** | The engine's holder of an adventure's *global* commands: **Workflow I** (the `workflowOne` table, run when a location is described), **Workflow II** (the `workflowTwo` table, run after every parsed sub-command) and **Responses** (the `responses` table, tried as a *fallback* only when no location/pocket command matched the typed verb). The engine plants none of them: help / inventory / quit / look and every other Response, Process and Workflow I entry is the author's, layered on by `WorkflowMapper.populate`. |
| **Variable** | A named integer/value tracked in the `VariableProvider`; readable/writable by Actions and PreConditions. |
| **Message** | A reusable text snippet with a generated id and a free-text summary; referenced by id from `MessageAction`. |
| **Picture** | An uploaded image (`PictureData`) owned by one adventure. A location may name one as its default picture; a `PictureAction` shows one on demand. |
| **Mapper** | A `Mapper<DO, BO>` one-way translator (data → business object) that maps into a given run (`mapToBO(data, run)`). Actions and conditions are mapped by the action and condition mapping registries instead, from one mapping line per type in a catalogue. |
| **RunContext** | Everything one run of an adventure has: its world (locations, items, containers by id), `GameContext`, vocabulary, variables, messages and system-message overrides. Built fresh by `RunLoader` for every start. |
| **AdventureAuthor / AdventurePlayer** | JPA rows linking a `UserData` (MySQL) to an `AdventureData` (MongoDB) by adventure ID. Implements ownership and access rights respectively. |

## Source pointers

- `src/main/java/com/pdg/adventure/AdventureBuilderServer.java` — entry point and `@PWA`.
- `src/main/java/com/pdg/adventure/security/model/Role.java` — the three role enum values.
- `src/main/java/com/pdg/adventure/config/SecurityConfig.java` — role hierarchy bean.
- `src/main/java/com/pdg/adventure/config/DataInitializer.java` — seeded admin.
- `src/main/java/com/pdg/adventure/view/RootView.java` — post-login dispatcher.
- `src/main/java/com/pdg/adventure/server/Adventure.java` — root business object.
- `src/main/java/com/pdg/adventure/model/AdventureData.java` — root persistence document.

## Known gaps

- The random password of the bootstrap admin is written to the log in plain text
  (`config/DataInitializer.java`). A production rebuild SHOULD source it from a secret. See [`06-security-and-access-control.md`](06-security-and-access-control.md#known-gaps).

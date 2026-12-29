# 05 — Persistence and Mappers

## Purpose

This chapter documents the **two-database design** (MongoDB for game content,
MySQL for user identity and access), how an adventure is **saved and deleted as
one aggregate**, the **mapper subsystem** that translates
DOs to BOs at runtime, and the **service / repository layer** sitting on top.

It complements [`03-domain-model.md`](03-domain-model.md), which describes
*what* is stored, by explaining *how* it is stored, retrieved, and translated.

## Two-database split

`com.pdg.adventure.config.DatabaseConfig` registers both Spring Data stacks in
a single configuration class:

```java
@Configuration
@EnableJpaRepositories(basePackages = "com.pdg.adventure.server.security.repository")  // MySQL
@EnableMongoRepositories(basePackages = "com.pdg.adventure.server.storage.repository")  // MongoDB
public class DatabaseConfig { }
```

| Concern | Store | Reason |
|---------|-------|--------|
| Authentication, role assignment, adventure ownership, adventure player access | MySQL via Spring Data JPA | Strong relational consistency, `UserDetails` integrates naturally with Spring Security. |
| Adventures, locations, items, vocabulary, words, messages, containers | MongoDB via Spring Data MongoDB | Free-form, deeply nested aggregates; cheap document-level updates. |

A single `adventureId` (a 26-char ULID) bridges the two: it is the primary key
of `AdventureData` in MongoDB and also stored as a string column in
`adventure_authors.adventure_id` and `adventure_players.adventure_id`.

## MongoDB schema

### Collections

| Collection | Document class | Notes |
|------------|----------------|-------|
| `adventures` | `AdventureData` | Root aggregate. The player's pocket, the items that are not placed, all locations, their containers and the items in them, messages, system messages, variables and workflows are **embedded**. References its vocabulary, pictures and sounds by `@DBRef`. |
| `vocabularies` | `VocabularyData` | One per adventure. References its `Word` documents by `@DBRef`. |
| `words` | `Word` | Vocabulary entries. Synonyms link via `@DBRef`; descriptions and commands anywhere in the adventure refer to words by `@DBRef`. |
| `pictures` | `PictureData` | Uploaded images (`name`, `contentType`, `adventureId`), one document per picture. The bytes are not in it but behind a lazy `@DBRef` in `picturecontent`. |
| `picturecontent` | `PictureContentData` | The image bytes of one picture (`content`), so loading an adventure never loads images. Pictures stored before the split carried the bytes inline; `PictureContentMigration` moves them at startup. |
| `sounds` | `SoundData` | Uploaded mp3 sounds, one document per sound; the bytes are behind a lazy `@DBRef` in `soundcontent`. |
| `soundcontent` | `SoundContentData` | The audio bytes of one sound. |
| `savedgames` | `SavedGameData` | Players' saved games. Not part of the adventure (never exported or duplicated), but deleted with it. |

### The embedded aggregate

```
adventures/<id>
  ├── playerPocket: container
  │     └── items[]
  ├── unplacedItems: container      items that are nowhere at the start
  │     └── items[]
  └── locationData: { <locationId>: location }
        └── itemContainerData: container
              └── items[]            an item, or a container that holds items[] itself
```

- Locations, containers and items keep the ids they were created with. Commands refer to them by these plain ids, and
  the key in `locationData` is the location's own id.
- An `ItemContainerData` among the items of another container is told from a plain item by its stored full class name
  (`_class`). Do not rename or move that class without a migration. Everywhere else the declared type is enough and no
  `_class` is stored.
- MongoDB limits a document to 16 MB and 100 nesting levels. The largest adventure at the time of the change was 65 KB.
  Containers may sit 30 deep inside each other when old data is converted (`ItemContainerData.MAX_DEPTH`).
- Auditing stamps the adventure document only: `createdAt` / `updatedAt` of locations and items are not maintained.

### Index conventions

There are none besides `_id`. Every lookup goes by id, except the saved games of one user and adventure. Add an index
when a query needs it.

### Startup migrations

They run at every start, change only what is still in the old form, and work on the raw documents. The first two run in
this order, the others after them in no fixed order.

| Class (`server/storage/service/`) | What it changes |
|-----------------------------------|-----------------|
| `ActionConditionAliasMigration` | Runs first (`@Order(HIGHEST_PRECEDENCE)`). Through `ActionConditionDocumentUpgrade`, rewrites every action and condition at any depth of the `adventures`, `locations`, `items` and `containers` documents: a full class name in `_class` becomes its type alias, and the renamed reference fields get their new keys (also on nodes that already carry an alias). An unknown class name is logged and left alone; `DBRef`s are not touched. |
| `OwnedDocumentsMigration` | Runs second (`@Order(HIGHEST_PRECEDENCE + 10)`). Earlier builders stored locations, containers and items in the collections `locations`, `containers` and `items`; this moves them into their adventures. See below. |
| `PictureContentMigration` | Moves image bytes stored inline in a `pictures` document to `picturecontent`. |
| `OverlayActionSizeMigration` | Gives every stored Overlay action (`action.Overlay` or the old full class name) without a `width` or `height` the value 1, at any depth of the `adventures`, `locations`, `items` and `containers` documents. An action imported later without them (an older export file) reads as 1 × 1 through the field defaults. |

**Moving locations, containers and items into their adventure.** `OwnedDocumentsMigration` replaces every reference to
one of the three collections by its document, recursively (`OwnedDocuments.embed`), and writes each adventure with one
`replaceOne`. Only then does it delete old documents, and only those that some adventure now holds and that no
unconverted adventure still reaches. An emptied collection is dropped. A run that was cut off is finished by the next
start. Cases it does not convert:

| Case | What happens |
|------|--------------|
| An adventure refers to a missing document, refers to one twice, nests more than 30 containers, or has such a reference in an unexpected place | Logged as an error; the adventure and its old documents stay as they are and the other adventures are converted. It is still listed, opens and can be duplicated, but not exported. Its next save converts it (and drops a dangling entry). If it is deleted, its old documents stay behind. |
| A document that no adventure holds or refers to | Left where it is and logged at every start. |

A converted database cannot be read by an older builder.

### Type aliases on a cold start

Actions and conditions are stored under `@TypeAlias` names (see 03-domain-model). Spring Data turns an
alias back into a class only for types its mapping context already knows, so a freshly started
application that reads before it writes would fail on `action.Drop`. `MongoTypeAliasConfig` therefore
replaces Boot's `MongoManagedTypes` bean (which is `@ConditionalOnMissingBean`) with the `@Document`
classes plus every `@TypeAlias` class under `com.pdg.adventure.model`. `TypeAliasColdReadTest` reads raw
aliased documents in a fresh context; `@DataMongoTest` classes import the config.

### Auditing

`com.pdg.adventure.server.storage.mongo.MongoDbConfig` enables
`@EnableMongoAuditing`. Every `DatedData` **document** therefore receives
`@CreatedDate` and `@LastModifiedDate` automatically; embedded objects do not.

### ID generation

`UuidIdGenerationMongoEventListener` (annotated `@Order(HIGHEST_PRECEDENCE)`)
intercepts `BeforeConvertEvent<Ided>` and assigns a fresh ULID if the document
has no id. It sees top-level documents only; embedded objects have the id
`BasicData` gives every object when it is constructed.

### Saving an adventure

`AdventureService.saveAdventureData` is the only way an adventure, a location, a
container or an item is saved. Every view changes the loaded `AdventureData` and
saves it as a whole. In order:

1. stamp the builder version,
2. take out every picture and sound whose document no longer exists (logged as a
   warning): it was deleted in another browser tab since this adventure was loaded,
3. save every word of the adventure's vocabulary,
4. save the vocabulary,
5. save the adventure document, with everything embedded in it.

**Never store a reference to a missing picture, sound or word.** Spring Data
cannot read a map of two or more `@DBRef`s when one target is missing, so the
adventure could no longer be opened. For the same reason a picture, sound or word
is deleted only after the adventure has been saved without it.

**Rule: a word that a text or a command refers to must be in the adventure's
vocabulary**, because only the vocabulary's words are saved. A word that is not
in it would be stored as a reference to nothing.

Pictures and sounds are saved on their own, before the adventure that refers to
them: `PictureService.save` and `SoundService.save` write the content document
first, then the picture or sound.

### Deleting an adventure

`AdventureService.deleteAdventure` deletes the parts first. It reads the ids of
the parts from the stored documents instead of loading the adventure, so a failure
part-way leaves an adventure that may no longer open but can be deleted again:

1. each picture with its `picturecontent` (`PictureService.delete`),
2. each sound with its `soundcontent` (`SoundService.delete`),
3. the words, then the vocabulary,
4. the saved games of all its players,
5. the adventure document, and with it everything embedded.

Deleting a location or an item is removing it from the loaded adventure and
saving that. The content of a picture or sound is found through
`LazyReferences.idOf`, which does not load the bytes.

### Listing adventures

Lists never load adventures. `AdventureRepository.findSummaries` and
`findSummariesByIds` are aggregations that return `AdventureSummary(id, title,
notes, startable)`; the database computes `startable` by the rule of
`AdventureData.hasStartLocation()`. It is a type of its own, so a partly loaded
adventure can never be saved over a complete one.

### Word lifecycle

Words are first-class documents because synonym chains and reuse across
commands require sharing. Deleting an adventure deletes its vocabulary with
all its words; **author-driven word deletion** (via the editor) is
refused while any command, item, location, or direction references the word
(see [`02-functional-requirements.md` § B9](02-functional-requirements.md#b9-manage-vocabulary)).

## MySQL schema

Schema is generated by Hibernate today (`spring.jpa.hibernate.ddl-auto=update`)
because no Flyway migrations exist yet. The expected tables are:

### `users`

| Column | Type | Notes |
|--------|------|-------|
| `id` | CHAR(26) PK | ULID, generated by `UserData.@PrePersist`. |
| `username` | VARCHAR, NOT NULL, UNIQUE | |
| `password` | VARCHAR, NOT NULL | BCrypt-encoded. |
| `is_enabled` | BOOLEAN | Backs `UserDetails.isEnabled()`. |

Plus `users_roles` (the JPA `@ElementCollection`):

| Column | Type | Notes |
|--------|------|-------|
| `user_data_id` | CHAR(26) FK → `users.id` | Hibernate-derived name. |
| `roles` | VARCHAR | `Role` enum stored as STRING (`@Enumerated(EnumType.STRING)`). |

### `adventure_authors`

| Column | Type | Notes |
|--------|------|-------|
| `adventure_id` | CHAR(26) PK | The MongoDB ULID; one row per adventure enforces one-author-per-adventure. |
| `user_id` | CHAR(26) FK → `users.id`, NOT NULL | EAGER `@ManyToOne`. |

### `adventure_players`

Composite PK `(adventure_id, user_id)`:

| Column | Type | Notes |
|--------|------|-------|
| `adventure_id` | CHAR(26) | Part of `AdventurePlayerId`. |
| `user_id` | CHAR(26) FK → `users.id`, NOT NULL | EAGER `@ManyToOne` `@MapsId("userId")`. |

### MySQL relationships

- `AdventureAuthor.user` is an EAGER `@ManyToOne(optional=false)`. Deleting
  a `UserData` that is referenced by any `AdventureAuthor` row MUST be
  prevented by the application (or cascade to `RESTRICT`); otherwise Hibernate
  raises a constraint violation. The current code does not enforce this — see
  [Known gaps](#known-gaps).
- `AdventurePlayer.user` likewise is `@ManyToOne(optional=false)` with `@MapsId`.
- The `AdventureAuthor.adventureId` column is **not** a foreign key (the
  referenced row lives in MongoDB). Application code keeps the two stores in
  sync; there is no DB-level integrity.

### Connection settings

`src/main/resources/application.properties`:

```
spring.datasource.url=jdbc:mysql://localhost:3306/adventure_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
spring.datasource.username=adventure_user
spring.datasource.password=adventure_password
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect
```

The "create database" SQL is documented (commented) at the bottom of
`application.properties`:

```sql
CREATE DATABASE adventure_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'adventure_user'@'%' IDENTIFIED BY 'adventure_password';
GRANT ALL PRIVILEGES ON adventure_db.* TO 'adventure_user'@'%';
```

## MongoDB connection settings

```
spring.mongodb.authentication-database=admin
spring.mongodb.database=adventures
spring.mongodb.username=advAdmin
spring.mongodb.password=example
spring.mongodb.host=localhost
spring.mongodb.port=27017
```

A bootstrap `advAdmin` user exists on the dev MongoDB (the SCRAM credentials
are recorded as a comment at the bottom of `application.properties`); the
Docker compose file runs MongoDB with root `root/example` and Mongo Express
exposes a UI at `localhost:8081`.

## Repositories

All MongoDB repositories sit in `server.storage.repository` and extend
`MongoRepository<TData, String>` (id is a `String`):

| Repository | Document | Custom methods |
|------------|----------|----------------|
| `AdventureRepository` | `AdventureData` | `findSummaries()`, `findSummariesByIds(Collection<String>)` (aggregations, see [Listing adventures](#listing-adventures)) |
| `VocabularyRepository` | `VocabularyData` | (Spring Data defaults) |
| `PictureRepository`, `PictureContentRepository` | `PictureData`, `PictureContentData` | (Spring Data defaults) |
| `SoundRepository`, `SoundContentRepository` | `SoundData`, `SoundContentData` | (Spring Data defaults) |
| `SavedGameRepository` | `SavedGameData` | `findByUserIdAndAdventureId(...)`, `deleteByAdventureId(...)` |
| `WordRepository` | `Word` | (Spring Data defaults) |

Locations, containers and items have no repository: they are part of the adventure document.

All MySQL repositories sit in `server.security.repository` and extend
`JpaRepository<TEntity, TId>`:

| Repository | Entity | Custom methods |
|------------|--------|----------------|
| `UserRepository` | `UserData` (id `String`) | `findByUsername(String)`, `findByRolesContaining(Role)` |
| `AdventureAuthorRepository` | `AdventureAuthor` (id `String`) | `findByAdventureId`, `findByUser(UserData)`, `existsByAdventureId`, `deleteByAdventureId` |
| `AdventurePlayerRepository` | `AdventurePlayer` (id `AdventurePlayerId`) | `findByIdAdventureId`, `findByUser`, `existsByIdAdventureIdAndUser`, `deleteByIdAdventureId`, `deleteByIdAdventureIdAndUser` |

Repositories MUST return `Optional<T>` for single-id lookups — services rely
on this contract and never observe `null`.

## Services

### MongoDB-side

| Service | Responsibility |
|---------|---------------|
| `AdventureService` | Saves, finds, lists and deletes whole adventures (`saveAdventureData`, `findAdventureById`, `getAdventureSummaries`, `deleteAdventure`) and deletes a single word (`deleteWord`). |
| `PictureService`, `SoundService` | Save and delete a picture or sound together with its content document. |
| `SavedGameService` | A player's saved games per adventure. |

### MySQL-side

| Service | Responsibility |
|---------|---------------|
| `CustomUserDetailsService` | Implements `UserDetailsService.loadUserByUsername`; throws `UsernameNotFoundException` on miss. |
| `UserService` | User CRUD + role assignment; enforces username uniqueness; encodes passwords via `PasswordEncoder`. |
| `AdventureDuplicator` | Copies an adventure at raw-document level: follows every `@DBRef` from the `adventures` document, gives each reached document and each location, container and item embedded in the adventure a new ULID, and rewrites every string value and map key that equals an old id through one old→new map (so `destinationId`, `currentLocationId`, `adventureId`, the `locationData` keys and the DBRef `$id`s all point at the copy). Other embedded documents (commands, messages, …) keep their ids. Working on raw documents is deliberate: ids are fixed at construction and `save` upserts by id, so a copy that kept an id would overwrite the original. A DBRef to a document that no longer exists does not stop the copy: it is logged as a warning and copied as it is, still naming the old id (only an export refuses such an adventure). Inserts the copy collection by collection and removes the partial copy if an insert fails. The graph walking, id rewriting and rollback live in `AdventureDocumentGraph`, shared with export and import. |
| `AdventureDocumentGraph` | Not a bean; each of the three services below creates one around its `MongoTemplate`. The raw-document operations duplicate, export and import share: find the adventure document, collect every document reachable through a `$ref`/`$id` DBRef (transitively, adventure first), copy them (and the embedded locations, containers and items) under new ULIDs with the one old→new id map, list DBRefs that point at a document not in the set (`findDanglingReferences`), insert collection by collection with manual rollback, and delete a set of documents by their raw ids (no mapping, so it also works for content the builder cannot read). |
| `AdventureExporter` | `export(adventureId)` returns the UTF-8 bytes of an adventure file (format below): the adventure plus everything it reaches, written as canonical Extended JSON through the database's own codec registry (the default `Document` codec cannot write a DBRef). Throws `IllegalArgumentException` for an unknown adventure and `IllegalStateException` if the adventure already refers to a document that no longer exists, rather than write a file that could not be imported again, or if it is still stored in the old form because it could not be converted at startup. |
| `AdventureImporter` | `importAdventure(bytes)` turns an adventure file into a new, independent adventure and returns its id plus whether the file's `builderVersion` differs from this build. The file is untrusted: everything is validated before the first insert (below), every document then receives a new id like in a duplicate, `createdAt`/`updatedAt` are stamped with the import time, and the title is kept. After inserting it reads the adventure back through the mapping layer; if that fails (valid JSON the model cannot map, e.g. an unknown font) the new documents are deleted again by id. Failures raise `AdventureImportException`, whose message is written for the author. The size limit is `adventure.import.max-bytes` (default 50 MB). |
| `BuilderVersion` | The pom version from Spring Boot's `BuildProperties`; empty when the app runs without generated build info. Written into exports and compared on import. |
| `AdventureAccessService` | The cross-store coordinator. Read/write checks (`canRead`, `canWrite`); creates an adventure in MongoDB **then** writes the `AdventureAuthor` row in MySQL, all inside `@Transactional`. Lists the summaries of the adventures visible to a given user (ADMIN sees all; AUTHOR sees authored; PLAYER sees assigned). |

### Adventure files: export and import

An exported adventure is one UTF-8 JSON document: an envelope around the raw
MongoDB documents. It is deliberately **not** a serialisation of the `*Data`
classes, so it follows the model without per-type code.

```json
{
  "format": "adventurebuilder-adventure",
  "formatVersion": 4,
  "builderVersion": "1.2.3",
  "exportedAt": "2026-10-09T12:00:00Z",
  "documents": {
    "adventures":   [ { "...": "exactly one, with its locations, containers and items" } ],
    "vocabularies": [ ],
    "words":        [ ]
  }
}
```

- Each document is canonical Extended JSON (`$date`, `$binary`,
  `{"$ref": …, "$id": …}`), so dates, picture `byte[]` content (base64) and
  DBRefs keep their types.
- `documents` is keyed by collection name and holds only collections from the
  allowlist `AdventureImporter.ALLOWED_COLLECTIONS`: `adventures`, `pictures`,
  `picturecontent`, `sounds`, `soundcontent`, `vocabularies`, `words`. Files in
  format 1 or 2 may also hold `locations`, `containers` and `items`. `savedgames` is
  deliberately absent, and nothing from MySQL (users, author/player
  assignments) is exported. A test fails when a new `@Document` collection
  appears without a decision on it.
- `formatVersion` is bumped when the envelope or the stored form of the documents changes incompatibly.
  The importer brings an older file up to date with `ExportFormatUpgrades`, one step per version, so files in
  formats 1 to 3 still import:
  - 1 → 2: type aliases and renamed reference fields, via `ActionConditionDocumentUpgrade`;
  - 2 → 3: locations, containers and items moved into the adventure, via `OwnedDocuments.embed`. Documents are looked
    up in the file only, never in the database. One that the adventure does not refer to is left out and logged;
  - 3 → 4: nothing to change. The adventure may have `unplacedItems`; the new version makes an older builder refuse the
    file instead of losing them.
- Sub-workflows are embedded in the adventure document (`workflowData.subWorkflows`), so they travel with it.
  Import and duplication renumber document ids only: a Sub-workflow keeps its id and the Call actions that
  name it stay valid.

**Import validation.** Nothing is inserted unless the whole file passes; each
failure is an `AdventureImportException` with a message fit to show. The checks
run in this order:

| Check | Rejects |
|-------|---------|
| Size | an empty file, or one over `adventure.import.max-bytes` (50 MB default; a `long`, in bytes) |
| Syntax | text that does not parse as JSON (a leading byte-order mark is tolerated) |
| Envelope | `format` other than `adventurebuilder-adventure`, a missing or non-numeric `formatVersion` or one below 1, no `documents` object |
| Version | a `formatVersion` newer than `AdventureExporter.FORMAT_VERSION` |
| Collections | any collection name outside the allowlist for the file's format version, so a crafted file cannot write elsewhere; a value that is not a list |
| Documents | an element that is not a document, or lacks a string `_id`, or repeats an `_id` within its collection |
| Adventures | anything but exactly one document in `adventures` |
| Shape | a sub-document with a reference key (`$ref`, `$id`, `$db`) that does not have exactly two keys, a `$ref` naming an allowed collection and a string `$id` (MongoDB resolves other id types and a `$db` itself, which could reach documents the file does not contain), and any other field name starting with `$` |
| References | a DBRef that points at a document missing from the file |
| Upgrade | (formats 1 and 2) locations, containers or items that cannot be put together: one referenced twice, a container inside itself, more than 30 containers inside each other, or a reference in an unexpected place. The references are checked once more afterwards. |
| Embedded ids | a location, container or item without a string `_id` or with one used twice in the adventure; a `locationData` key that is not the location's id |
| Readability | (after inserting) content the mapping layer cannot read; the new documents are removed again |

A `builderVersion` that differs from the running build is **not** an error:
the caller gets `builderVersionDiffers` and warns the author.

`AdventureAccessService` adds the access rules and the MySQL half (see
[06](06-security-and-access-control.md)). The importing user becomes the
adventure's AUTHOR; assigned players, users and saved games are out of scope.

### Cross-store consistency

The application accepts a small inconsistency window: MongoDB writes happen
*before* the MySQL `@Transactional` block commits. If MySQL fails, the
adventure document remains orphaned. A rebuild MAY tighten this with a
saga-style compensation (delete the document on MySQL rollback) or accept the
current pattern; either way, document the trade-off.

## Mapper subsystem

The mapper subsystem translates `*Data` documents into runtime BOs — one way only. Nothing maps a BO back to a document: the authoring views edit and save `*Data` directly, saved games are built by `GameStateSnapshotter`, and export/import/duplicate copy the raw documents. `MapperTest` guards the interface.

### `Mapper<DO, BO>` interface

```java
public interface Mapper<DO, BO> {
    BO mapToBO(DO from, RunContext aRun);
    default List<BO> mapToBOs(List<DO> dataObjectList, RunContext aRun) { … }
}
```

(`server/mapper/Mapper.java`.) Every mapping call gets the run it builds for: the
`RunContext` (`server/engine/RunContext.java`) holds the run's `World`
(locations, items, containers by id), its `GameContext`, `Vocabulary`,
`VariableProvider`, `MessagesHolder` and the adventure's system-message
overrides. Mappers keep no state of their own; references between objects
(a direction's destination, a moved item) resolve through `aRun.world()`,
whose `requireLocation` / `requireItem` / `requireContainer` fail with the
referrer named when an id is unknown.

The structural mappers are plain Spring beans with constructor injection;
there is no registration step and no central mapper registry.

### Actions and conditions: mapping registries

Actions and conditions are mapped by two registries in `server/mapping/`
rather than by one mapper class per type:

- `ActionMapping` / `ConditionMapping` pair a `*Data` class with a
  function `(data, RunContext run) -> Action | PreCondition`. Always made
  with the static `map(Class<D>, BiFunction)`, which gives the function its
  data as `D`.
- **Catalogues** (`ActionMappingCatalogue` / `ConditionMappingCatalogue`
  beans) list the mappings: `ItemActionMappings`, `VariableActionMappings`,
  `MediaActionMappings`, `FlowActionMappings` (move, look, quit, break,
  exit, call, save, load, speak, time; it gets `GameStateSnapshotter` and
  `SavedGameService`) and `ConditionMappings`.
- `ActionMappingRegistry` / `ConditionMappingRegistry` collect every
  catalogue at start-up. A type mapped twice fails the start with
  `IllegalStateException("Action type mapped twice: …")`; an unmapped type
  fails at mapping time with `No mapping for action type: X` /
  `No mapping for condition type: X`. `toAction` / `toCondition` also copy
  the data's id onto the result. The condition registry maps `NOT` itself,
  by mapping the wrapped condition and negating it.

`CommandMapper` maps a command's actions and pre-conditions through the two
registries.

### Mapper inventory

`server/mapper/`:

| Mapper | Translates | Notes |
|--------|-----------|-------|
| `AdventureMapper` | `AdventureData` → `Adventure` | Top-level. Composes the vocabulary, location, container and variable mappers; registers every item and container in the run's world before any command is mapped. Items that are not placed are registered too, without a container; their list is not a container of the run. |
| `VocabularyMapper` | `VocabularyData` → `Vocabulary` | Wraps the data and exposes BO methods. |
| `LocationMapper` | `LocationData` → `Location` | Builds directions, item containers, command map. |
| `DirectionMapper` | `DirectionData` → `Direction` (BO `GenericDirection`) | |
| `ItemMapper` | `ItemData` → `Item` | |
| `ItemContainerMapper` | `ItemContainerData` → `GenericContainer` | |
| `ThingMapper` | `ThingData` → `Thing` | Description + command provider. |
| `CommandMapper` | `CommandData` → `Command` | Maps description + actions + preconditions (used by play and by `WorkflowMapper`). |
| `CommandChainMapper` | `CommandChainData` → `CommandChain` | |
| `CommandProviderMapper` | `CommandProviderData` → `GenericCommandProvider` | Chains whose words have the same roots are joined. |
| `CommandDescriptionMapper` | `CommandDescriptionData` → `GenericCommandDescription` | Holds the root words (`Word.root()`). |
| `DescriptionMapper` | `DescriptionData` → runtime description | Found by the root words, shown with the stored ones. |
| `WorkflowMapper` | `WorkflowData` → `Workflow` (populate-only) | **Not** a `Mapper<DO,BO>` — `Workflow` needs its owning `GameContext`. `populate(WorkflowData, Workflow, RunContext)` layers the author's `commands` (Workflow II) via `Workflow.addWorkflowTwoEntry`, `interceptorCommands` (Responses) via `Workflow.addResponse` and `workflowOne` (Workflow I, stored as `arrivalProcesses`) via `Workflow.addWorkflowOneEntry` and the Sub-workflows (`subWorkflows`) via `Workflow.addSubWorkflow` / `addSubWorkflowEntry`, in list order, onto an already-built runtime `Workflow`. |

Actions and conditions are mapped by the registries above (`server/mapping/`).

### When mapping happens

- **Play.** `RunLoader.load` (called by `AdventureRunSessionFactory` for
  each Test/Run start) calls `adventureMapper.mapToBO(adventureData, run)`
  with a fresh `RunContext`, then `workflowMapper.populate(…, run)`; see
  [04](04-runtime-engine.md).
- **Save in editor views.** The Vaadin views work mostly in DO-space (binding
  to `*Data` or `*ViewModel`); mapping to BO is reserved for runtime play.

### Mapper-style guidelines (canonical)

1. **One mapper per structural DO/BO pair**, a Spring bean with constructor
   injection; generic parameters are `<DO, BO>`.
2. **A new action or condition** is one `map(…)` line in the fitting
   catalogue, not a mapper class.
3. **No state in mappers.** Everything a mapping needs from the run comes
   from the `RunContext` argument; identity within a run is kept by the
   run's `World`.
4. **Immutability** — `mapToBO` returns a new object; no in-place mutation
   of the input.

## Saving and deleting an Adventure end-to-end

The intended write path:

```
AuthorEditorView.save()
   ↓
AdventureAccessService.createAdventure(data, currentUser)            ← @Transactional
   ↓
AdventureService.saveAdventureData(data)
   ↓ (Mongo lifecycle)
   • UuidIdGenerationMongoEventListener fills missing ids
   ↓
WordRepository.saveAll(words) → VocabularyRepository.save(vocabulary) → AdventureRepository.save(data)
   ↓
AdventureAccessService inserts AdventureAuthor(adventureId, currentUser)
```

Delete:

```
AdventuresMenuView.delete()
   ↓
AdventureAccessService.deleteAdventure(id, currentUser)              ← @Transactional
   ↓ canWrite check
   • deletes the AdventureAuthor + AdventurePlayer rows
   ↓
AdventureService.deleteAdventure(id)
   • pictures, sounds, words, vocabulary, saved games
   • the adventure document
```

## Source pointers

- `src/main/java/com/pdg/adventure/config/DatabaseConfig.java`
- `src/main/resources/application.properties`
- `src/main/java/com/pdg/adventure/server/storage/mongo/`:
  `MongoDbConfig.java`, `MongoTypeAliasConfig.java`,
  `UuidIdGenerationMongoEventListener.java`, `LazyReferences.java`.
- `src/main/java/com/pdg/adventure/server/storage/repository/` (Mongo repos).
- `src/main/java/com/pdg/adventure/server/storage/service/` —
  `AdventureService`, `PictureService`, `SoundService`, `SavedGameService`, the
  migrations, and duplicate / export / import with `AdventureDocumentGraph`,
  `OwnedDocuments` and `ExportFormatUpgrades`.
- `src/main/java/com/pdg/adventure/server/security/repository/` (JPA repos).
- `src/main/java/com/pdg/adventure/server/security/service/` —
  `CustomUserDetailsService`, `UserService`, `AdventureAccessService`.
- `src/main/java/com/pdg/adventure/server/mapping/` — the action and
  condition registries and their catalogues.
- `src/main/java/com/pdg/adventure/server/engine/RunContext.java`,
  `World.java`.
- `src/main/java/com/pdg/adventure/server/mapper/`; note `WorkflowMapper` is
  a populate-only helper, not a `Mapper<DO,BO>`.
- `src/main/java/com/pdg/adventure/model/SystemMessageData.java`,
  `src/main/java/com/pdg/adventure/server/storage/message/SystemMessageKey.java`
  — the sparse per-adventure engine-text override store.
- `src/main/java/com/pdg/adventure/server/mapper/Mapper.java`.

## Known gaps

- **`LocationMapper` destination resolution.** Following a direction by id at
  mapping time depends on the run's `World` (`aRun.world().locations()`);
  the intermediate code path is partial (see TODO in `LocationMapper`).
- **`ItemContainerMapper` contents mapping.** The `items` list translation is
  partial; some mappings lose item references.
- **No Flyway.** Schema is generated by Hibernate `update`. A rebuild SHOULD
  introduce Flyway with `V1__create_users_table.sql`,
  `V2__create_adventure_authors_table.sql`,
  `V3__create_adventure_players_table.sql`, then set
  `spring.jpa.hibernate.ddl-auto=validate`.
- **No DB-level enforcement of `UserData` ↔ `AdventureAuthor` / `AdventurePlayer`
  cascade.** Deleting a user that authors or plays an adventure throws today.
  Add explicit cascade or refusal logic in `UserService.delete`.
- **Cross-store atomicity.** `AdventureAccessService.createAdventure` writes
  Mongo before MySQL; on MySQL failure the document leaks. Either compensate
  on rollback or document the trade-off.
- **Stray `MongoTestConfiguration`** in
  `test/.../server/testhelper/` mocks `MongoTemplate` for some tests; it is
  not used by the production path.

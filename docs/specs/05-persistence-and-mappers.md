# 05 — Persistence and Mappers

## Purpose

This chapter documents the **two-database design** (MongoDB for game content,
MySQL for user identity and access), the **cascade-save / cascade-delete**
custom machinery for MongoDB `@DBRef`, the **mapper subsystem** that translates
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
| `adventures` | `AdventureData` | Root aggregate. References pocket, locations, vocabulary and pictures by `@DBRef`; cascade save covers all of them except pictures, cascade delete covers all of them. Messages and system messages are embedded in the document (no collection of their own). |
| `locations` | `LocationData` | Individual locations; references one `ItemContainerData`. |
| `containers` | `ItemContainerData` | Containers (incl. the player's pocket and per-location containers). References items by `@DBRef`. |
| `items` | `ItemData` | Items, scoped per `(adventureId, locationId)` via compound index. |
| `vocabularies` | `VocabularyData` | One per adventure. References `Word` documents and the special-word slots. |
| `words` | `Word` | Vocabulary entries. Synonyms link via `@DBRef`. |
| `pictures` | `PictureData` | Uploaded images (`name`, `contentType`, `adventureId`), one document per picture, referenced from `AdventureData.pictureData` by `@DBRef`. The bytes are not in it but behind a lazy `@DBRef` in `picturecontent`. |
| `picturecontent` | `PictureContentData` | The image bytes of one picture (`content`), so loading an adventure never loads images. Pictures stored before the split carried the bytes inline; `PictureContentMigration` moves them at startup. |

### Index conventions

| Index | Definition | Where defined |
|-------|------------|---------------|
| `adventure_location_item_idx` (`ItemData`) | `{adventureId: 1, locationId: 1}` | `ItemData.@CompoundIndex` |

Add additional indexes as queries demand; today the codebase relies on `@Id`
lookups and this one compound index.

### Startup migrations

They run at every start, change only what is still in the old form, and work on the raw documents.

| Class (`server/storage/service/`) | What it changes |
|-----------------------------------|-----------------|
| `ActionConditionAliasMigration` | Runs first (`@Order(HIGHEST_PRECEDENCE)`). Through `ActionConditionDocumentUpgrade`, rewrites every action and condition at any depth of the `adventures`, `locations`, `items` and `containers` documents: a full class name in `_class` becomes its type alias, and the renamed reference fields get their new keys (also on nodes that already carry an alias). An unknown class name is logged and left alone; `DBRef`s are not touched. |
| `PictureContentMigration` | Moves image bytes stored inline in a `pictures` document to `picturecontent`. |
| `OverlayActionSizeMigration` | Gives every stored Overlay action (`action.Overlay` or the old full class name) without a `width` or `height` the value 1, at any depth of the `adventures`, `locations`, `items` and `containers` documents. An action imported later without them (an older export file) reads as 1 × 1 through the field defaults. |

### Type aliases on a cold start

Actions and conditions are stored under `@TypeAlias` names (see 03-domain-model). Spring Data turns an
alias back into a class only for types its mapping context already knows, so a freshly started
application that reads before it writes would fail on `action.Drop`. `MongoTypeAliasConfig` therefore
replaces Boot's `MongoManagedTypes` bean (which is `@ConditionalOnMissingBean`) with the `@Document`
classes plus every `@TypeAlias` class under `com.pdg.adventure.model`. `TypeAliasColdReadTest` reads raw
aliased documents in a fresh context; `@DataMongoTest` classes import the config.

### Auditing

`com.pdg.adventure.server.storage.mongo.MongoDbConfig` enables
`@EnableMongoAuditing`. Every `DatedData` document therefore receives
`@CreatedDate` and `@LastModifiedDate` automatically.

### ID generation

`UuidIdGenerationMongoEventListener` (annotated `@Order(HIGHEST_PRECEDENCE)`)
intercepts `BeforeConvertEvent<Ided>` and assigns a fresh ULID if the document
has no id. This safety-net runs *before* the cascade listener so cascaded
children are saveable even if a caller forgot to populate their ids.

### Cascade save

`CascadeSaveMongoEventListener` (in `server/storage/mongo/`) walks every field
annotated with `@CascadeSave` (single object, `Map<?, ?>`, or `Collection<?>`)
on a `BeforeConvertEvent` and calls `mongoTemplate.save(child)` recursively
before saving the parent. This emulates `cascade=PERSIST` from JPA on top of
`@DBRef` (which Spring Data MongoDB does **not** cascade by default).

`@CascadeSave` is currently applied to:

| Parent → child field | Effect |
|----------------------|--------|
| `AdventureData.playerPocket` (`@DBRef(lazy=true)`) | Saves the pocket container before the adventure. |
| `AdventureData.locationData` (`@DBRef(lazy=false)`) — Map | Saves every location. |
| `AdventureData.vocabularyData` (`@DBRef(lazy=false), transient`) | Saves the vocabulary. |
| `LocationData.itemContainerData` (`@DBRef(lazy=false)`) | Saves the location's container. |
| `ItemContainerData.items` (`@DBRef(lazy=false)`) — List | Saves every contained item. |
| `VocabularyData.words` (`@DBRef(lazy=false)`) — Map | Saves every word. |

### Cascade delete

`CascadeDeleteHelper` (a `@Component`) walks `@CascadeDelete` fields
recursively and removes the referenced documents from their respective
collections. Unlike save, delete is invoked **explicitly** from service
methods (`AdventureService.deleteAdventure`) before the parent itself is
removed; it is not an event-driven listener. The helper uses
`MongoTemplate.remove(Query.query(Criteria.where("_id").is(id)), childClass)`.

`@CascadeDelete` applies to the same fields as `@CascadeSave` listed above,
plus `AdventureData.pictureData`, giving Adventure root-deletion these effects:

```
delete adventures/<id>
  ├── delete containers/<pocketId>          (and nested items)
  ├── delete locations/<each>                (and each location's container & items)
  ├── delete vocabularies/<id>               (and every word in it)
  └── delete pictures/<each>                 (and each picture's picturecontent)
```

Pictures are the one `@DBRef` collection with delete-only cascade: there is no
`@CascadeSave` on `AdventureData.pictureData`, so `PictureEditorView` saves each
`PictureData` explicitly (`PictureService.save`, which writes the `picturecontent` document first) before
saving the adventure, and `PictureMenuView` removes the picture (and, by cascade, its bytes) with
`PictureService.delete` when a picture is deleted.

`messages` and `systemMessages` are embedded in the adventure document, so they
go with it and need neither cascade annotation.

### Word lifecycle

Words are first-class documents because synonym chains and reuse across
commands require sharing. Deleting the adventure's vocabulary also deletes
the words via cascade; **author-driven word deletion** (via the editor) is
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
| `AdventureRepository` | `AdventureData` | (Spring Data defaults) |
| `LocationRepository` | `LocationData` | (Spring Data defaults) |
| `ItemRepository` | `ItemData` | `findByAdventureIdAndLocationId(...)`, `findByAdventureIdAndId(...)`, etc. (named-method derivations) |
| `VocabularyRepository` | `VocabularyData` | (Spring Data defaults) |
| `PictureRepository` | `PictureData` | (Spring Data defaults) |
| `WordRepository` | `Word` | (Spring Data defaults) |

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
| `AdventureService` | Top-level CRUD over adventures, locations, vocabulary, words and pictures (`savePictureData`, `deletePicture`). Calls `CascadeDeleteHelper` before deleting an adventure. Saves emit DEBUG / INFO logs. Pre/post-process hooks (`preProcess`, `postProcess`) are present but currently empty (the previous logic is commented out, awaiting redesign). |
| `ItemService` | Item CRUD scoped by `(adventureId, locationId)`. `@Transactional updateItem(...)` reads the existing item then saves. |

`DataManager` exists in `server.storage` but is a thin wrapper / transitional
class; new code should call the typed services above.

### MySQL-side

| Service | Responsibility |
|---------|---------------|
| `CustomUserDetailsService` | Implements `UserDetailsService.loadUserByUsername`; throws `UsernameNotFoundException` on miss. |
| `UserService` | User CRUD + role assignment; enforces username uniqueness; encodes passwords via `PasswordEncoder`. |
| `AdventureDuplicator` | Copies an adventure at raw-document level: follows every `@DBRef` from the `adventures` document, gives each reached document a new ULID, and rewrites every string value and map key that equals an old id through one old→new map (so `destinationId`, `currentLocationId`, `adventureId`, the `locationData` keys and the DBRef `$id`s all point at the copy). Embedded documents keep their ids. Working on raw documents is deliberate: ids are fixed at construction and `save` upserts by id, so a copy that kept an id would overwrite the original. Inserts the copy collection by collection and removes the partial copy if an insert fails. The graph walking, id rewriting and rollback live in `AdventureDocumentGraph`, shared with export and import. |
| `AdventureDocumentGraph` | Not a bean; each of the three services below creates one around its `MongoTemplate`. The raw-document operations duplicate, export and import share: find the adventure document, collect every document reachable through a `$ref`/`$id` DBRef (transitively, adventure first), copy them under new ULIDs with the one old→new id map, list DBRefs that point at a document not in the set (`findDanglingReferences`), insert collection by collection with manual rollback, and delete a set of documents by their raw ids (no mapping, so it also works for content the builder cannot read). |
| `AdventureExporter` | `export(adventureId)` returns the UTF-8 bytes of an adventure file (format below): the adventure plus everything it reaches, written as canonical Extended JSON through the database's own codec registry (the default `Document` codec cannot write a DBRef). Throws `IllegalArgumentException` for an unknown adventure and `IllegalStateException` if the adventure already refers to a document that no longer exists, rather than write a file that could not be imported again. |
| `AdventureImporter` | `importAdventure(bytes)` turns an adventure file into a new, independent adventure and returns its id plus whether the file's `builderVersion` differs from this build. The file is untrusted: everything is validated before the first insert (below), every document then receives a new id like in a duplicate, `createdAt`/`updatedAt` are stamped with the import time, and the title is kept. After inserting it reads the adventure back through the mapping layer; if that fails (valid JSON the model cannot map, e.g. an unknown font) the new documents are deleted again by id. Failures raise `AdventureImportException`, whose message is written for the author. The size limit is `adventure.import.max-bytes` (default 50 MB). |
| `BuilderVersion` | The pom version from Spring Boot's `BuildProperties`; empty when the app runs without generated build info. Written into exports and compared on import. |
| `AdventureAccessService` | The cross-store coordinator. Read/write checks (`canRead`, `canWrite`); creates an adventure in MongoDB **then** writes the `AdventureAuthor` row in MySQL, all inside `@Transactional`. Lists adventures visible to a given user (ADMIN sees all; AUTHOR sees authored; PLAYER sees assigned). |

### Adventure files: export and import

An exported adventure is one UTF-8 JSON document: an envelope around the raw
MongoDB documents. It is deliberately **not** a serialisation of the `*Data`
classes, so it follows the model without per-type code.

```json
{
  "format": "adventurebuilder-adventure",
  "formatVersion": 2,
  "builderVersion": "1.2.3",
  "exportedAt": "2026-10-09T12:00:00Z",
  "documents": {
    "adventures": [ { "...": "exactly one" } ],
    "locations":  [ ],
    "items":      [ ]
  }
}
```

- Each document is canonical Extended JSON (`$date`, `$binary`,
  `{"$ref": …, "$id": …}`), so dates, picture `byte[]` content (base64) and
  DBRefs keep their types.
- `documents` is keyed by collection name and holds only collections from the
  allowlist `AdventureImporter.ALLOWED_COLLECTIONS`: `adventures`, `locations`,
  `containers`, `items`, `pictures`, `vocabularies`, `words`. `savedgames` is
  deliberately absent, and nothing from MySQL (users, author/player
  assignments) is exported. A test fails when a new `@Document` collection
  appears without a decision on it.
- `formatVersion` is bumped when the envelope or the stored form of the documents changes incompatibly.
  The importer brings an older file up to date with `ExportFormatUpgrades`, one step per version
  (1 → 2: type aliases and renamed reference fields, via `ActionConditionDocumentUpgrade`), before any
  other check. Format 1 files therefore still import.
- Sub-workflows are embedded in the adventure document (`workflowData.subWorkflows`), so they travel with it.
  Import and duplication renumber document ids only: a Sub-workflow keeps its id and the Call actions that
  name it stay valid.

**Import validation.** Nothing is inserted unless the whole file passes; each
failure is an `AdventureImportException` with a message fit to show:

| Check | Rejects |
|-------|---------|
| Size | an empty file, or one over `adventure.import.max-bytes` (50 MB default; a `long`, in bytes) |
| Syntax | text that does not parse as JSON (a leading byte-order mark is tolerated) |
| Envelope | `format` other than `adventurebuilder-adventure`, a missing or non-numeric `formatVersion` or one below 1, no `documents` object |
| Version | a `formatVersion` newer than `AdventureExporter.FORMAT_VERSION` |
| Collections | any collection name outside the allowlist, so a crafted file cannot write elsewhere; a value that is not a list |
| Documents | an element that is not a document, or lacks a string `_id`, or repeats an `_id` within its collection |
| Adventures | anything but exactly one document in `adventures` |
| Shape | a sub-document with a reference key (`$ref`, `$id`, `$db`) that does not have exactly two keys, a `$ref` naming an allowed collection and a string `$id` (MongoDB resolves other id types and a `$db` itself, which could reach documents the file does not contain), and any other field name starting with `$` |
| References | a DBRef that points at a document missing from the file |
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
    BO mapToBO(DO from);
    default List<BO> mapToBOs(List<DO> dataObjectList) { … }
}
```

(`api/Mapper.java`.)

### `@AutoRegisterMapper`

```java
@Target(TYPE)
@Retention(RUNTIME)
public @interface AutoRegisterMapper {
    int priority() default 100;     // lower = earlier
    String description() default "";
}
```

(`server/annotation/AutoRegisterMapper.java`.) The `@RegisterMapper`
annotation that some older docs reference has been **deleted** and MUST NOT be
re-introduced.

### Registration: a single BeanPostProcessor

Contrary to one or two stale notes in `AGENTS-architecture.md`, the
registration is performed by **one** `BeanPostProcessor`:

`AutoMapperRegistrationProcessor` (`@Component @Order(1001)`) implements
`BeanPostProcessor` with both pre- and post-init callbacks:

1. `postProcessAfterInitialization(bean, name)` — when a bean carrying
   `@AutoRegisterMapper` is initialised, queue a `PendingAutoRegistration`
   record (DO class, BO class, mapper instance, priority, name, description).
   Generic types are resolved with Spring's `GenericTypeResolver`, falling
   back to a manual `ParameterizedType` walk.
2. `postProcessBeforeInitialization(bean, name)` — when the
   `MapperSupporter` bean is about to be initialised, sort the queue by
   priority and call `mapperSupporter.registerMapper(do, bo, mapper)` for
   each. The queue is then cleared.

`MapperSupporter` itself is a plain `@Service`. It exposes:

- `vocabulary`, `variableProvider`, `messagesHolder`,
  `mappedItems`, `mappedLocations`, `mappedContainers` — runtime caches
  populated during mapping.
- `registerMapper(DO, BO, Mapper)` — stores the mapper under both keys.
- `getMapper(Class<?>)` — typed lookup.
- `addMappedLocation / Item / Container`, `getMappedLocation / Item / Container`
  — registries used by mappers to share already-translated runtime objects
  (so `LocationData.directions[i].destinationId` can be resolved into a real
  `Location` BO already in flight).

### Mapper inventory

`server/mapper/`:

| Mapper | Translates | Notes |
|--------|-----------|-------|
| `AdventureMapper` | `AdventureData` → `Adventure` | Top-level. Priority 100. Composes the vocabulary, location, container mappers. Manually registers itself in its constructor (a belt-and-braces alongside the auto-registration). |
| `VocabularyMapper` | `VocabularyData` → `Vocabulary` | Wraps the data and exposes BO methods. |
| `LocationMapper` | `LocationData` → `Location` | Builds directions, item containers, command map. |
| `DirectionMapper` | `DirectionData` → `Direction` (BO `GenericDirection`) | |
| `ItemMapper` | `ItemData` → `Item` | |
| `ItemContainerMapper` | `ItemContainerData` → `GenericContainer` | |
| `ThingMapper` | `ThingData` → `Thing` | Description + command provider. |
| `CommandMapper` | `CommandData` → `Command` | Maps description + actions + preconditions (used by play and by `WorkflowMapper`). |
| `CommandChainMapper` | `CommandChainData` → `CommandChain` | |
| `CommandProviderMapper` | `CommandProviderData` → `GenericCommandProvider` | |
| `CommandDescriptionMapper` | `CommandDescriptionData` → `GenericCommandDescription` | |
| `DescriptionMapper` | `DescriptionData` → runtime description |  |
| `WorkflowMapper` | `WorkflowData` → `Workflow` (populate-only) | **Not** a `Mapper<DO,BO>` — `Workflow` needs its owning `GameContext`. `populate(WorkflowData, Workflow)` layers the author's `commands` (Workflow II) via `Workflow.addWorkflowTwoEntry`, `interceptorCommands` (Responses) via `Workflow.addResponse` and `workflowOne` (Workflow I, stored as `arrivalProcesses`) via `Workflow.addWorkflowOneEntry` and the Sub-workflows (`subWorkflows`) via `Workflow.addSubWorkflow` / `addSubWorkflowEntry`, in list order, onto an already-built runtime `Workflow`. |

Plus `server/mapper/action/` and `server/mapper/condition/` with one mapper
per concrete `*ActionData` / `*ConditionData` (incl. `BreakActionMapper`).

### When mapping happens

- **Boot / play.** `AdventureMapper.mapToBO` is the entry point.
  `AdventureRunSessionFactory` (via `LoadAdventureAction`) calls
  `adventureMapper.mapToBO(adventureService.findAdventureById(id).get())`
  when starting a Test/Run session.
- **Save in editor views.** The Vaadin views work mostly in DO-space (binding
  to `*Data` or `*ViewModel`); mapping to BO is reserved for runtime play.

### Mapper-style guidelines (canonical)

1. **One mapper per DO/BO pair.** Annotate with
   `@Component` (or `@Service`) and `@AutoRegisterMapper(priority, description)`.
2. **Generic parameters** are `<DO, BO>`, in that order — the auto-registration
   relies on this.
3. **Priority** defaults to 100; lower numbers run earlier. Adjust only when
   ordering matters (e.g., `AdventureMapper` is 100; child mappers can use
   100 too because they are looked up by class, not by index).
4. **Immutability** — `mapToBO` returns a new object; no in-place mutation
   of the input. The `MapperSupporter` mapped-* registries cache outputs to
   preserve identity within a single mapping pass.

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
   • CascadeSaveMongoEventListener saves children: pocket, locations, vocabulary
   ↓
AdventureRepository.save(data)
   ↓
AdventureAccessService inserts AdventureAuthor(adventureId, currentUser)
```

Delete:

```
AdventuresMenuView.delete()
   ↓
AdventureAccessService.deleteAdventure(id, currentUser)              ← @Transactional
   ↓ canWrite check
AdventureService.deleteAdventure(id)
   ↓
   • findAdventureById → CascadeDeleteHelper.cascadeDelete(data)
       (deletes children before parent)
   • adventureRepository.deleteById(id)
   ↓
AdventureAccessService deletes AdventureAuthor + AdventurePlayer rows
```

## Source pointers

- `src/main/java/com/pdg/adventure/config/DatabaseConfig.java`
- `src/main/resources/application.properties`
- `src/main/java/com/pdg/adventure/server/storage/mongo/`:
  `MongoDbConfig.java`, `UuidIdGenerationMongoEventListener.java`,
  `CascadeSave.java`, `CascadeSaveMongoEventListener.java`,
  `CascadeDelete.java`, `CascadeDeleteHelper.java`.
- `src/main/java/com/pdg/adventure/server/storage/repository/` (Mongo repos).
- `src/main/java/com/pdg/adventure/server/storage/service/` —
  `AdventureService`, `ItemService`, `DataManager`.
- `src/main/java/com/pdg/adventure/server/security/repository/` (JPA repos).
- `src/main/java/com/pdg/adventure/server/security/service/` —
  `CustomUserDetailsService`, `UserService`, `AdventureAccessService`.
- `src/main/java/com/pdg/adventure/server/annotation/` —
  `AutoRegisterMapper`, `AutoMapperRegistrationProcessor`.
- `src/main/java/com/pdg/adventure/server/support/MapperSupporter.java`.
- `src/main/java/com/pdg/adventure/server/mapper/` (and the `action/`,
  `condition/` sub-folders); note `WorkflowMapper` is a populate-only helper,
  not a `Mapper<DO,BO>`.
- `src/main/java/com/pdg/adventure/model/SystemMessageData.java`,
  `src/main/java/com/pdg/adventure/server/storage/message/SystemMessageKey.java`
  — the sparse per-adventure engine-text override store.
- `src/main/java/com/pdg/adventure/api/Mapper.java`.

## Known gaps

- **`LocationMapper` destination resolution.** Following a direction by id at
  mapping time depends on a shared `MapperSupporter.mappedLocations` cache;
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
- **Pre-/post-process hooks empty.** `AdventureService.preProcess` and
  `postProcess` have their bodies commented out. They are placeholders for
  vocabulary normalisation that needs re-implementing once `CommandMapper`
  is finished.
- **Stray `MongoTestConfiguration`** in
  `test/.../server/testhelper/` mocks `MongoTemplate` for some tests; it is
  not used by the production path.

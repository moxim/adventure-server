# Open minors

Small findings from reviews that were not fixed when they were found. Each line: what, where, why it matters,
and the review it came from. Remove a line when it is fixed (mention it in that commit); add new ones at the end
of their section.

## From the review of `refactor/action-condition-registries` (2026-12-15)

- **Picture and Overlay usages are no longer grouped by type.** `PictureUsageTracker` lists them in the order the
  commands are found (via `ActionScanner.scanReferences`), mixed. Spec 07 documents it; the spec of the registries
  asked for "same output as today". The user checked on 2026-12-15: it still works; may come back to it later.
- **Message counts in the messages grid scan the whole adventure once per message.** `MessagesMenuView.refreshGrid`
  calls `MessageUsageTracker.countMessageUsages` per row, and each call runs `scanReferences` over all references
  of all types. Fine at today's sizes; if it gets slow, scan once and group by key.
- **`ActionScanner.ScannedReference.is` throws on a null key.** It calls `reference.key().equals(...)`; every
  `references()` today goes through `Reference.of`, which drops null keys, but `Reference` is a public record. Flip
  the comparison or reject a null key in the record.
- **`view.support` depends on `view.command`.** `ActionScanner` uses `ActionEditorRegistry` /
  `ConditionEditorRegistry` for the usage labels, which loads every editor class. Layering only; nothing is built.

## Found while checking the MongoDB collections (2026-12-15)

- **Two saved games of an already deleted adventure are still in the dev database** (slots 1 and 2, saved on
  2026-10-07). Deleting an adventure removes its saved games since 2026-12-16; these two are older. Nothing reads
  them. Remove them by hand once.

## Found during the run-context work (2026-12-15)

- **Authored variable start values never reach the run.** `AdventureMapper` puts them into the `Adventure`'s own
  `VariableProvider` (via `VariableMapper`), which nothing reads; the run's variables start empty apart from what
  the engine sets. Kept as it was (TODO in `AdventureMapper`). Check against PAW and the author handbook whether start
  values should apply, then put them into the run's variables.

## From the review of `refactor/adventure-persistence` (2026-12-17)

- **Spec 05 says an unconverted adventure with a missing document "still opens".** `docs/specs/05-persistence-and-mappers.md`
  (startup-conversion table, row "An adventure refers to a missing document …") and the TODO in
  `OwnedDocumentsMigration.convert` say so, but an unconverted adventure whose location map has a missing location
  among several does not open: Spring Data throws on a `@DBRef` map of 2+ entries with one missing target. Correct
  the text, or make the reading tolerate it.
- **An old adventure that refers to one item twice stores it twice after its next save.** Its export is then refused
  by the importer (duplicate id). Only adventures converted from before the embedding can have it; deduplicate on
  save or let the importer accept it.
- **Spec 05 says auditing stamps only the adventure document.** The player's pocket gets an `updatedAt` too
  (line 67). Documentation only.

## From the review of `refactor/views` (2026-12-19)

- **`EditingCopy` is guarded only by a comment.** `view/command/EditingCopy.java` copies fields shallowly and skips
  `final` fields: a future `final` field would be null in the copy, a collection field would be shared with the
  stored command. No action or condition has either today. Add a test that walks every registered action and
  condition data class and fails on such a field (except `NotConditionData.preCondition`).
- **After a failed save, Reset does not bring back a later action argument.** The failed save has put the rows' own
  objects into the stored command, so later edits write into it. Reloading the precondition/action editor after a
  failed save would fix it (`AbstractCommandEditorView.store`).
- **Two dialog listeners capture a plain `Runnable`.** `EditorLifecycle.PreSaveCheck.check(Runnable)` (used by the
  direction editor's loop question) and `WordEditorDialogue`'s `applyEdit`. Only matters if sessions are ever
  serialized; `SerializableRunnable` would fix it.
- **Reset is offered after moving or deleting a command in a chain, but does not undo it.** The new order stays in the
  in-memory adventure for the rest of the visit, and a later Save stores it; leaving the editor reloads it. Turn Reset
  off after a structural change, or reload the chain on Reset.
- **Escape does nothing in the "Update Synonym References" dialog**, which now has a Cancel button (handbook 07 says
  so). The word dialog's Cancel owns Escape; giving the nested dialog its own needs a check that one key press does
  not trigger both.
- **On a never-saved adventure, the adventure editor's menu buttons open sub-editors for an adventure that does not
  exist yet** ("not found"). Older than this branch. Disable the menu buttons until the adventure is saved once.

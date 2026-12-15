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
- **`CreateActionMapper` still says `containerProviderId`** in a parameter name and an error text
  ("Cannot resolve containerProviderId"); the field is `containerId` since the rename.

## Found while checking the MongoDB collections (2026-12-15)

- **Deleting an adventure leaves its saved games behind.** `AdventureService.deleteAdventure` does not touch the
  `savedgames` collection. The dev database holds two such saved games (slots 1 and 2 of a deleted adventure, saved
  on 2026-10-07); nothing reads them, but they stay forever. Delete them with the adventure
  (a new `SavedGameRepository.deleteByAdventureId`), and remove the two leftovers by hand once.

## Found during the run-context work (2026-12-15)

- **Authored variable start values never reach the run.** `AdventureMapper` puts them into the `Adventure`'s own
  `VariableProvider` (via `VariableMapper`), which nothing reads; the run's variables start empty apart from what
  the engine sets. Kept as it was (TODO in `AdventureMapper`). Check against PAW and the author handbook whether start
  values should apply, then put them into the run's variables.

# OVERLAY Area (x, y, width, height) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the OVERLAY documentation gaps, then let an Overlay action cover an area of the picture grid instead of one cell, and give every existing Overlay action a width and height of 1.

**Architecture:** `OverlayActionData`, `OverlayAction`, `GameContext` and `PictureOverlayData` carry `width` and `height` next to `x`, `y` and the picture. The editor keeps width and height inside the grid, and the engine checks again because imported data bypasses the editor. Stored actions are fixed by an idempotent startup migration, backed by a field default of 1 for data that arrives later (old export files).

**Tech Stack:** Java 25, Spring Boot, Spring Data MongoDB, Vaadin Flow, JUnit 5, AssertJ, embedded MongoDB (flapdoodle) for tests.

**Spec:** the *Design* section below.

## Design

**Request (the user's words):** "change how the OVERLAY command works: it must now use 4 parameters: x, y, width and height (all integers) to allow it spanning more than just one cell. the allowed arguments are all positive numbers including the numebr 0 and must not allow to reach above 20; so if the author has input 16 for x, the maximum width he may choose is 4. then please fix all commands that already use OVERLAY to add a width and height of 1." Before that: fix the documentation gaps.

The picture stays as the action's fifth argument: the four numbers say where it goes.

**Proposed decisions, to confirm before implementation** (not stated in the request):

1. `x` and `y` stay 0 to 19, the cells that exist. `width` is 0 to `20 - x`, `height` 0 to `20 - y`.
2. A width or height of 0 is accepted, draws nothing and leaves earlier overlays as they are.
3. A new overlay replaces an earlier one only if all four numbers are equal; otherwise it is drawn on top. For 1 × 1 overlays this is today's rule.
4. A new Overlay action starts with width 1 and height 1.
5. The picture is stretched to the area, as it is now stretched to the cell.

**Approaches for existing actions**

| Approach | Trade-off |
|----------|-----------|
| **A. Startup migration + field default (chosen, to confirm)** | Rewrites stored actions in every database on the next start, and covers old export files imported later. One more class to keep. |
| B. Field default only | Smallest. Behaves as 1 × 1, but a stored action is rewritten only when its adventure is next saved. |
| C. One-off `mongosh` script | No code to keep. Fixes only the database it is run on, and does nothing for old export files. |

**Not checked yet:** how many stored commands use OVERLAY. MongoDB and Docker were not running.

## Global Constraints

- Grid size is `PictureGrid.SIZE` = 20 (`GameContext.GRID_SIZE`); never hard-code 20 in production code.
- All four numbers are whole numbers, 0 or more; an area never reaches past 20.
- Existing Overlay actions get `width` = 1 and `height` = 1; a size already stored is kept.
- Add `// TODO: Review needed — [reason]` wherever ambiguity was met (AGENTS.md).
- **No commits.** The user commits. Each task ends with a green test run and a short report.
- Run git and Maven from `server/`. Before any `mvn`: `export JAVA_HOME=/opt/homebrew/opt/openjdk@25`, and wait until `ps aux | grep "[m]vn-compile.sh"` prints nothing (the post-edit hook races with test runs).
- Line numbers and uncommitted code seen while planning may have changed by the time of implementation. Locate code by name.

## Review Focus

1. The author moves `x` after entering a width that then no longer fits: the width is marked invalid and Save refuses; it is not silently cut (Task 3).
2. Imported data with an area past the grid, negative or huge (`Integer.MAX_VALUE`): ignored, no overflow, no error in the game (Task 2).
3. An old export file imported after the change: its overlays behave as 1 × 1 (Task 4).
4. A width or height of 0 on an area that already has an overlay: the overlay stays (Task 2).
5. The migration rewrites a document holding references and other actions: everything else is unchanged, and a second start changes nothing (Task 4).

---

### Task 0: Gate — clean branch

- [ ] **Step 1:** Wait for the user to say the branch is clean and to confirm the proposed decisions. Do nothing in the repository before that.
- [ ] **Step 2:** Run `git branch --show-current && git status --short` in `server/`. Expected: the branch the user named; no output, or only this plan file. Anything else: stop and ask.

---

### Task 1: Fix the documentation gaps (current one-cell behaviour)

**Files:** `CHANGELOG.md`, `src/main/java/com/pdg/adventure/model/PictureOverlayData.java`, `docs/handbooks/author/{09-workflow,11-pictures,appendix-a-action-and-condition-reference}.md`, `docs/specs/{02-functional-requirements,03-domain-model,04-runtime-engine,07-ui-and-navigation}.md`

Facts to document: `OVERLAY x y <picture>`; x = column, y = row, each 0 to 19; the picture is stretched to the cell; same cell replaces, otherwise latest on top; clicks pass through; no text, always succeeds; nothing happens without a picture on show or with a missing or out-of-range value; overlays go when another picture is shown, a Look keeps them, they are not saved (a loaded game shows none); a picture used by an overlay cannot be deleted.

- [ ] **Step 1: Stale grid size.** In `CHANGELOG.md`, change "0 to 9" to "0 to 19" in the Overlay and Clicked entries, and "10 × 10" to "20 × 20" in the picture-editor and Clicked entries. Change "0 to 9" to "0 to 19" in the Javadoc of `PictureOverlayData`.
- [ ] **Step 2: Handbook.**
  - `11-pictures.md`: add a section "Laying a picture over another (the Overlay action)" before "What players see"; in the delete-refusal paragraph add Overlay actions and the world map to what counts as used; in "What players see" add that an Overlay action changes what the panel shows.
  - Appendix A: add an **Overlay** row between **Move Player** and **Picture**, linking to that section.
  - `09-workflow.md`, "Clicking the picture": after the door example, one sentence linking to the section (an open door over the closed one).
- [ ] **Step 3: Specs.**
  - `02`: the picture-delete bullet also names the Overlay action and the world map; add an Overlay action bullet after the Picture action bullet; the picture-panel paragraph mentions overlays.
  - `03`: add `OverlayActionData` to the ActionData table; the "referenced by its `id`" paragraph also lists `OverlayActionData.pictureId` and `worldMapPictureId`.
  - `04` § Pictures: describe the overlay state in `GameContext` (`showOverlay`, `getOverlays`, `clearOverlays`, cleared on picture change and on load); add an `OverlayAction` row to the action table.
  - `07`: `PictureUsageTracker` row gains `OverlayAction`s and the world map; add an `OverlayActionEditor` row; change "38 authorable" to "41 authorable" (twice; recount `new ActionTypeDescriptor(` first); add the `OVERLAY` formatter text and the run view's overlay layer.
- [ ] **Step 4: Verify.**
  Run: `grep -rnE '10 × 10|0 to 9, as|each 0 to 9' CHANGELOG.md src/main/java docs/specs docs/handbooks` → no output.
  Run: `grep -ci overlay docs/handbooks/author/{09-workflow,11-pictures,appendix-a-action-and-condition-reference}.md docs/specs/0{2,3,4,7}-*.md` → every file above 0.
- [ ] **Step 5:** Report, and offer the user a commit point before the behaviour change.

---

### Task 2: Engine and play screen take an area

**Files:**
- Modify: `model/action/OverlayActionData.java`, `model/PictureOverlayData.java`, `server/action/OverlayAction.java`, `server/mapper/action/OverlayActionMapper.java`, `server/engine/GameContext.java`, `view/adventure/AdventureRunView.java` (all under `src/main/java/com/pdg/adventure/`)
- Test: `GameContextOverlayTest`, `OverlayActionTest`, `OverlayActionMapperTest`, `GameStateSnapshotterTest`, `AdventureRunViewTest`

**Interfaces — Produces:**
- `OverlayActionData`: new fields `private Integer width = 1; private Integer height = 1;`
- `PictureOverlayData(int column, int row, int width, int height, String pictureId)`
- `OverlayAction(Integer aX, Integer aY, Integer aWidth, Integer aHeight, String aPictureId, GameContext aGameContext)` with getters `getWidth()`, `getHeight()`
- `void GameContext.showOverlay(Integer aColumn, Integer aRow, Integer aWidth, Integer aHeight, String aPictureId)`

- [ ] **Step 1: Write the failing tests.** Move existing calls to the new signatures with width and height 1. In `GameContextOverlayTest`, replace `aCellOutsideTheGrid_isIgnored` and `anOverlayOnTheSameCell_replacesTheOldOneAndGoesOnTop` with:

```java
@Test
void anOverlayOnTheSameArea_replacesTheOldOneAndGoesOnTop() {
    gameContext.showOverlay(1, 1, 2, 3, "a");
    gameContext.showOverlay(5, 5, 1, 1, "b");
    gameContext.showOverlay(1, 1, 2, 3, "c");

    assertThat(gameContext.getOverlays())
            .containsExactly(new PictureOverlayData(5, 5, 1, 1, "b"), new PictureOverlayData(1, 1, 2, 3, "c"));
}

@Test
void overlaysOfDifferentSizeFromTheSameCorner_stack() {
    gameContext.showOverlay(1, 1, 4, 4, "a");
    gameContext.showOverlay(1, 1, 1, 1, "b");

    assertThat(gameContext.getOverlays()).hasSize(2);
}

@Test
void anOverlayReachingTheEdgeOfTheGrid_isKept() {
    gameContext.showOverlay(16, 15, 4, 5, "a");
    gameContext.showOverlay(0, 0, 20, 20, "b");

    assertThat(gameContext.getOverlays()).hasSize(2);
}

@ParameterizedTest
@CsvSource({"20,0,1,1", "0,20,1,1", "-1,0,1,1", "0,-1,1,1", "16,0,5,1", "0,16,1,5", "0,0,21,1", "0,0,1,21",
            "0,0,-1,1", "0,0,1,-1", "20,0,0,1", "1,1,2147483647,1", "1,1,1,2147483647"})
void anAreaOutsideTheGrid_isIgnored(int x, int y, int width, int height) {
    gameContext.showOverlay(x, y, width, height, "a");

    assertThat(gameContext.getOverlays()).isEmpty();
}

@Test
void anOverlayWithoutAnArea_changesNothing() {
    gameContext.showOverlay(1, 1, 1, 1, "a");

    gameContext.showOverlay(1, 1, 0, 1, "b");
    gameContext.showOverlay(1, 1, 1, 0, "b");
    gameContext.showOverlay(1, 1, null, 1, "b");
    gameContext.showOverlay(1, 1, 1, null, "b");

    assertThat(gameContext.getOverlays()).containsExactly(new PictureOverlayData(1, 1, 1, 1, "a"));
}
```

  Also: `OverlayActionMapperTest` sets width 2 and height 5 and asserts both survive `mapToBO` and `mapToDO`; add `assertThat(new OverlayActionData()).extracting(OverlayActionData::getWidth, OverlayActionData::getHeight).containsExactly(1, 1)`. `AdventureRunViewTest.anOverlayOnThePicture_...` uses `(3, 4, 2, 5, "pic-2")` and expects width `2 * CELL_PERCENT + "%"`, height `5 * CELL_PERCENT + "%"`. `OverlayActionTest` expects `execute()` to lay `(3, 4, 2, 5)`.

- [ ] **Step 2: Run to verify they fail.**
  Run: `mvn test -Dvaadin.skip.frontend.build=true -Dtest='GameContextOverlayTest,OverlayActionTest,OverlayActionMapperTest,GameStateSnapshotterTest,AdventureRunViewTest'`
  Expected: compilation failure on the new signatures.
- [ ] **Step 3: Implement** the interfaces above. In `GameContext`, key `overlays` by a private record `OverlayArea(int column, int row, int width, int height)`. Ignore a call unless a picture is on show, the picture id is set, `0 <= column, row < GRID_SIZE`, `width, height >= 1`, `width <= GRID_SIZE - column` and `height <= GRID_SIZE - row` (this form cannot overflow). Add TODOs for decisions 2 and 3. In `AdventureRunView.showOverlays`, CSS width and height become `overlay.getWidth() * cell + "%"` and `overlay.getHeight() * cell + "%"`; reword its existing "stretched to its cell" TODO to the area. Update the Javadoc on the changed classes.
- [ ] **Step 4: Run the same command.** Expected: PASS, 0 failures.

---

### Task 3: Editor and command text

**Files:**
- Modify: `view/command/action/OverlayActionEditor.java`, `view/command/PreconditionActionFormatter.java`, `view/command/action/ActionSelector.java`
- Test: `OverlayActionEditorTest`, `PreconditionActionFormatterActionsTest`

**Interfaces — Consumes:** `OverlayActionData.getWidth()/getHeight()` (default 1).

**Exact texts**
- Fields, in this order: `X (column, 0–19)`, `Y (row, 0–19)`, `Width (cells)`, `Height (cells)` (the numbers built from `PictureGrid.SIZE`).
- Helper text: `At most N from column X` and `At most N from row Y`.
- Errors: `Please enter a width between 0 and N`, `Please enter a height between 0 and N`.
- Description: `Lay a picture over an area of the picture on show, e.g. an open door over the closed one. The picture is stretched to the area and stays until the picture changes. Does nothing if no picture is showing, or if the width or height is 0.`
- Selector description: `Lay a picture over an area of the picture on show`
- Summary: `3, 4, 2 x 5 Open door`. Command list: `OVERLAY 3 4 2 5 Open door`; for a new action `OVERLAY ? ? 1 1 ?`.

- [ ] **Step 1: Write the failing tests.** Update the existing summary and formatter assertions to the texts above, and add:

```java
@Test
void theLargestWidthAndHeight_followTheStartCell() {
    List<IntegerField> fields = cellFields(editorFor(new OverlayActionData()));

    fields.get(0).setValue(16);
    fields.get(1).setValue(5);

    assertThat(fields.get(2).getMax()).isEqualTo(4);
    assertThat(fields.get(3).getMax()).isEqualTo(15);
}

@Test
void movingTheStartCell_flagsAWidthThatNoLongerFits_withoutChangingIt() {
    OverlayActionData data = overlay(0, 0, 10, 1);
    OverlayActionEditor editor = editorFor(data);

    cellFields(editor).get(0).setValue(16);

    assertThat(cellFields(editor).get(2).isInvalid()).isTrue();
    assertThat(data.getWidth()).isEqualTo(10);
    assertThat(editor.validate()).isFalse();
}

@ParameterizedTest
@CsvSource({"16,0,4,1,true", "16,0,5,1,false", "0,15,1,5,true", "0,15,1,6,false", "0,0,20,20,true",
            "0,0,0,0,true", "0,0,-1,1,false", "0,0,1,-1,false", "20,0,0,1,false"})
void validate_keepsTheAreaOnTheGrid(int x, int y, int width, int height, boolean valid) {
    assertThat(editorFor(overlay(x, y, width, height)).validate()).isEqualTo(valid);
}

@Test
void validate_withAnEmptyWidth_returnsFalse() {
    OverlayActionEditor editor = editorFor(overlay(0, 0, 1, 1));

    cellFields(editor).get(2).clear();

    assertThat(editor.validate()).isFalse();
}

private static OverlayActionData overlay(int x, int y, int width, int height) {
    OverlayActionData data = new OverlayActionData();
    data.setX(x);
    data.setY(y);
    data.setWidth(width);
    data.setHeight(height);
    data.setPictureId("door-open");
    return data;
}
```

  `editingTheFields_writesThemToTheData` also sets fields 2 and 3 and asserts width and height.

- [ ] **Step 2: Run to verify they fail.**
  Run: `mvn test -Dvaadin.skip.frontend.build=true -Dtest='OverlayActionEditorTest,PreconditionActionFormatterActionsTest,ActionEditorFactoryTest'`
  Expected: assertion failures.
- [ ] **Step 3: Implement.** A change of x (y) sets the width (height) field's max to `SIZE - x` (`SIZE - y`), or `SIZE` while x (y) is empty or off the grid, updates the helper text and re-checks that field. `validate()` checks the limits itself; a field's max does not block Save. Reword the existing "fills exactly one cell" TODO in `OverlayActionEditor` to the area.
- [ ] **Step 4: Run the same command.** Expected: PASS, 0 failures.

---

### Task 4: Give existing Overlay actions a size

**Files:**
- Create: `src/main/java/com/pdg/adventure/server/storage/service/OverlayActionSizeMigration.java`
- Test: `src/test/java/com/pdg/adventure/server/storage/service/OverlayActionSizeMigrationTest.java`

**Interfaces — Produces:** `@Component OverlayActionSizeMigration implements ApplicationRunner`, constructor `(MongoTemplate aMongoTemplate)`, `public int migrate()` returning the number of actions changed; `run` calls it.

- [ ] **Step 1: Write the failing test.** `@DataMongoTest` with the same `@Import` as the other storage tests (id and cascade listeners, `EmbeddedMongoAutoConfiguration`); drop the database in `@BeforeEach`. Insert raw `Document`s:

```java
private static Document overlay(String anId) {
    return new Document("_id", anId).append("_class", OverlayActionData.class.getName())
                                    .append("x", 3).append("y", 4).append("pictureId", "p");
}

// holder(id, actions...) nests the actions two lists deep, next to a reference that must survive
private static Document holder(String anId, Document... someActions) {
    return new Document("_id", anId)
            .append("pictureRef", new Document("$ref", "pictures").append("$id", "p"))
            .append("workflow", new Document("commands",
                    List.of(new Document("actions", List.of(someActions)))));
}
```

  Tests and assertions:
  - `migrate_addsASizeOfOne_inEveryCollectionThatHoldsCommands`: one holder in each of `adventures`, `locations`, `items`, `containers`; `migrate()` returns 4; each stored document equals the same holder built with `overlay(id).append("width", 1).append("height", 1)`.
  - `migrate_keepsAStoredSize`: width 3 without height gives width 3, height 1; an action with both is not counted.
  - `migrate_isRepeatable`: second call returns 0.
  - `migrate_leavesOtherActionsAlone`: a `PictureActionData` document is unchanged and the result is 0.
  - `anOverlayStoredWithoutSize_readsAsOneByOne`: `mongoTemplate.getConverter().read(OverlayActionData.class, overlay("a"))` has width 1 and height 1.

- [ ] **Step 2: Run to verify it fails.**
  Run: `mvn test -Dvaadin.skip.frontend.build=true -Dtest=OverlayActionSizeMigrationTest`
  Expected: compilation failure, class missing.
- [ ] **Step 3: Implement.** For each of the four collections, walk every raw document recursively (sub-documents and lists); on a sub-document whose `_class` is `OverlayActionData`'s name, add the missing `width` / `height` as `Integer` 1; `replaceOne` only documents that changed. Log `Added a width and height to {} overlay actions` when above 0.
- [ ] **Step 4: Run the same command.** Expected: PASS. If only the converter test fails, Spring Data does not keep the field default: apply "null means 1" in `OverlayActionMapper.mapToBO` and in the editor instead, and test it there.

---

### Task 5: Document the new behaviour and verify

**Files:** the documentation files of Task 1.

- [ ] **Step 1: Docs.** Replace the one-cell description everywhere Task 1 wrote it: arguments `x y width height picture`, ranges and the "from column 16 at most 4 wide" example, 0 draws nothing, the replacement rule, `OVERLAY 3 4 2 5 <name>`, the editor texts, `OverlayActionSizeMigration` in `05-persistence-and-mappers.md`. Rewrite the unreleased Overlay entry in `CHANGELOG.md` in place and say that existing Overlay actions get width 1 and height 1.
- [ ] **Step 2: Full test run.** `mvn test -Dvaadin.skip.frontend.build=true` → BUILD SUCCESS, 0 failures, 0 errors. Report the counts.
- [ ] **Step 3: Check the real data** (needs the user's MongoDB running; ask them, do not start Docker unasked). Start the app, expect the migration log line if there were old actions, then confirm with a read-only `mongosh` query that no Overlay action lacks `width` or `height`.
- [ ] **Step 4: Check the play screen** with a throwaway adventure as in `AGENTS-verification.md`: an overlay of width 4 and height 2 covers exactly that block, and a click on it still triggers a `Clicked` Process. The user tests in Safari.
- [ ] **Step 5:** Report results, the TODO comments added, and what is left for the user to commit.

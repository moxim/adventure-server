# One-way Mappers Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Remove the unused runtime → data direction (`mapToDO` / `mapToDOs`) from every mapper and from the `Mapper` interface, without losing test coverage of `mapToBO`.

**Architecture:** `com.pdg.adventure.api.Mapper<DO, BO>` keeps `mapToBO` and the default `mapToBOs`. Every implementation loses its `mapToDO` override and any private helper only it reaches. Tests that used a `mapToBO` → `mapToDO` round trip to prove a field survives mapping are rewritten to assert on the runtime object first, while `mapToDO` still exists, so coverage is never lost.

**Tech Stack:** Java 25, Spring Boot 4.1.1, JUnit 6 / AssertJ / Mockito, IntelliJ MCP (`idea` server) for usages, call analysis, inspections and builds.

**Spec:** `server/docs/superpowers/specs/2026-12-14-adventure-persistence-simplification-design.md` — §4 "One-way mappers", delivery step 1.

## Global Constraints

- Work on a branch created from `sub-processes` (the specs were written against it; `CallActionData` exists only there): `git checkout -b refactor/one-way-mappers sub-processes`.
- Maven: `cd server && JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn test` (JDK 25 only). Wait for the editor's `mvn compile` hook to finish before running tests.
- The user commits. Each task ends at a **checkpoint**: stop, report, propose the commit message; do not run `git commit`.
- Use the IntelliJ MCP (project path `/Users/mafw/workroom/projects/adventurebuilder/server`): `analyze_calls` / `search_symbol` for usages (not grep), `build_project` and `get_file_problems` after edits.
- No production behaviour changes. Checked 2026-12-14 with `analyze_calls`: no production code outside `server/mapper` and `api/Mapper.java` calls any `mapToDO`.

## Review Focus

1. A round-trip test that is the **only** check that `mapToBO` copies a field (e.g. `CallActionRealDispatchTest.mapToDO_givesTheTableIdBack` — the sub-workflow id) is deleted instead of rewritten → Task 1 rewrites every such test against the runtime object before Task 2 deletes `mapToDO`.
2. A private mapper helper used by both directions is deleted together with `mapToDO` → Task 2 deletes only what `analyze_calls` shows is reached from `mapToDO` alone; `build_project` must stay green.
3. `NotConditionMapper.mapToDO` resolves the wrapped condition's mapper dynamically; its `mapToBO` must still map nested conditions → Task 2 keeps `NotConditionMapperTest`'s `mapToBO` cases green.
4. Documentation still tells authors of a new action to write a "round trip data ↔ BO" mapper test → Task 2 updates `AGENTS-testing.md`.
5. Test helpers in `TestSupporter` that build data via `mapToDO` → Task 2's build of the test sources catches them.

---

### Task 1: Rewrite round-trip mapper tests to assert on the runtime object

**Files:**
- Modify: the test classes that call `mapToDO` / `mapToDOs` (55 on 2026-12-14; get the current list with `search_text` q=`mapToDO` paths=`["server/src/test/**"]`), e.g. `server/src/test/java/com/pdg/adventure/server/mapper/CallActionRealDispatchTest.java`, `.../mapper/action/*ActionMapperTest.java`, `.../mapper/condition/*ConditionMapperTest.java`, `.../server/engine/TypedItemTest.java`, `.../server/action/MoveTypedItemTest.java`

**Interfaces:**
- Consumes: nothing new.
- Produces: no test in `src/test` calls `mapToDO` or `mapToDOs`.

- [ ] **Step 1: Classify each test method that calls `mapToDO` / `mapToDOs`**

For each hit, decide one of:
- **(R) round trip proving `mapToBO`** — it maps data → BO → data and asserts a field of the result. Rewrite: assert the same value on the BO through its getter (add a `@Getter` / accessor on the BO class only if none exists and the test needs it).
- **(D) tests only `mapToDO`** — it builds a BO by hand and checks the produced data. Delete the method.

Record the classification as a comment list in the task report (class → method → R/D).

- [ ] **Step 2: Rewrite every (R) test**

Example, `CallActionRealDispatchTest`:

```java
@Test
void mapToBO_keepsTheTableId() {
    CallAction action = (CallAction) mapped("t");
    assertThat(action.getSubWorkflowId()).isEqualTo("t");
}
```

The asserted values stay exactly those of the old round-trip assertion.

- [ ] **Step 3: Delete every (D) test method; delete a test class that becomes empty**

- [ ] **Step 4: Confirm no test calls the reverse direction**

Run `search_text` q=`mapToDO` paths=`["server/src/test/**"]`. Expected: no results.

- [ ] **Step 5: Run the mapper and engine tests**

Run: `cd server && JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn -q test -Dtest='*Mapper*Test,*RealDispatchTest,TypedItemTest,MoveTypedItemTest'`
Expected: BUILD SUCCESS, 0 failures.

- [ ] **Step 6: Checkpoint**

Report the R/D list and the test count. Proposed commit: `test: assert mapper results on the runtime object instead of round trips`.

---

### Task 2: Remove `mapToDO` / `mapToDOs` from the interface and every mapper

**Files:**
- Modify: `server/src/main/java/com/pdg/adventure/api/Mapper.java`
- Modify: every class implementing `Mapper` (78 on 2026-12-14; list them with `search_symbol` q=`Mapper` paths=`["server/src/main/java/com/pdg/adventure/server/mapper/**"]`), including `server/mapper/action/ActionMapper.java` and `server/mapper/condition/PreConditionMapper.java` subclasses, `AdventureMapper`, `LocationMapper`, `ItemMapper`, `ItemContainerMapper`, `ThingMapper`, `CommandMapper`, `CommandChainMapper`, `CommandProviderMapper`, `DirectionMapper`, `DescriptionMapper`, `CommandDescriptionMapper`, `VocabularyMapper`, `VariableMapper`, `WorkflowMapper`, `NotConditionMapper`
- Modify: `AGENTS-testing.md` (project root, outside git), `server/docs/specs/05-persistence-and-mappers.md`, `AGENTS-architecture.md` (project root) where they describe two-way mapping
- Test: `server/src/test/java/com/pdg/adventure/api/MapperTest.java` (create)

**Interfaces:**
- Consumes: Task 1 (no test calls `mapToDO`).
- Produces: `public interface Mapper<DO, BO> { BO mapToBO(DO from); default List<BO> mapToBOs(List<DO> aDataObjectList) }` — nothing else.

- [ ] **Step 1: Write the failing guard test**

```java
class MapperTest {
    @Test
    void mapsOnlyFromDataToRuntimeObjects() {
        assertThat(Arrays.stream(Mapper.class.getMethods()).map(Method::getName))
                .containsExactlyInAnyOrder("mapToBO", "mapToBOs");
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd server && JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn -q test -Dtest=MapperTest`
Expected: FAIL — the actual names also contain `mapToDO`, `mapToDOs`.

- [ ] **Step 3: Remove `mapToDO` and `mapToDOs` from `Mapper.java`**

- [ ] **Step 4: Remove every `mapToDO` / `mapToDOs` implementation**

`build_project` now reports each `@Override` without a super method; remove those methods. For each private method or field of a mapper that becomes unused, confirm with `analyze_calls` (INCOMING_CALLS) that nothing else reaches it, then delete it. Also delete commented-out `mapToDO` code (e.g. `ItemMapper.java:110`, `AdventureMapper.java:80`, `LocationMapper.java:73`). Do not touch `mapToBO` paths.

- [ ] **Step 5: Build and inspect**

Run `build_project` (projectPath as above). Expected: no errors. Run `get_file_problems` (errorsOnly=false) on `Mapper.java`, `AdventureMapper.java`, `LocationMapper.java`, `CommandMapper.java`, `NotConditionMapper.java`. Expected: no "unused" warnings introduced by this task.

- [ ] **Step 6: Update the docs**

- `AGENTS-testing.md`, "Tests for the pieces of a new action": `<Name>ActionMapperTest (round trip data ↔ BO)` → `<Name>ActionMapperTest (data → BO: assert on the runtime object)`.
- `server/docs/specs/05-persistence-and-mappers.md` and `AGENTS-architecture.md`: mappers map data → runtime objects only; authoring saves `*Data` directly, saved games are built by `GameStateSnapshotter`, export/import/duplicate copy raw documents.

- [ ] **Step 7: Run the full suite**

Run: `cd server && JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn test`
Expected: BUILD SUCCESS; report the pass count.

- [ ] **Step 8: Checkpoint**

Proposed commit: `refactor: make mappers one-way (data to runtime objects)`.

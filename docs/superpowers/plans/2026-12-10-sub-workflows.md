# Sub-workflows, CALL and EXIT Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Authors create named tables of entries, run them with a CALL action and leave a table early with EXIT.

**Architecture:** Sub-workflows are an embedded list in `WorkflowData`. The runtime `Workflow` keeps each one as an
ordered list and knows whether the table that is running matches typed words or runs every entry. EXIT and "an action
failed" travel as flags on `ExecutionResult`. The screens subclass the two shared workflow editors.

**Tech Stack:** Java 25, Spring Boot, Spring Data MongoDB, Vaadin Flow, JUnit 5, AssertJ, Mockito, Vaadin browserless
tests.

**Spec:** `docs/superpowers/specs/2026-12-10-sub-workflows-design.md`

Paths are relative to `server/`. `P` stands for `src/main/java/com/pdg/adventure`, `T` for
`src/test/java/com/pdg/adventure`.

## Global Constraints

- Branch `sub-processes`. Run git and Maven from `server/`.
- Test command: `JAVA_HOME=/opt/homebrew/opt/openjdk@25 mvn test -Dvaadin.skip.frontend.build=true` (add
  `-Dtest=<Class>` for one class). Wait while a `mvn-compile.sh` hook process is running.
- Names on screen, exactly: **Sub-workflows**, a **Sub-workflow entry**, `CALL <table name>`, `EXIT`.
- Calls nest at most 10 deep. New message `SM83`: "Sub-workflows call each other too deeply."
- Responses, orders, location and item commands pick their entries as they do today. Workflow I and II keep their
  alphabetical order, and a failing action there stops its own entry only.
- BREAK keeps its meaning.
- Where something is ambiguous, add `// TODO: Review needed — [reason]`.
- Use IntelliJ's `get_file_problems` on changed files when the `idea` MCP server is available.
- Every commit message ends with `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

## Review Focus

1. A table that calls itself, directly or through another: the game stops at 10, says `SM83` and goes on (Task 3).
2. QUIT inside a called table: the next turn starts with matching mode and call depth as before (Task 3).
3. A CALL whose table is missing or never chosen: nothing happens, a warning is logged, no exception (Tasks 3, 4).
4. A table name that differs from another only in case or surrounding blanks is refused (Task 6).
5. An imported copy of an adventure still reaches its tables (Task 3).

---

### Task 1: An entry without a verb can be saved

Today the verb of a Workflow I or II entry is marked optional, but Save refuses without it.

**Files:**
- Modify: `P/view/workflow/SingleCommandEditorView.java` (`setUpBinding`, constructor)
- Test: `T/view/workflow/WorkflowTwoEntryEditorViewTest.java`, `T/view/workflow/ResponseCommandEditorViewTest.java`

**Interfaces:**
- Produces: `persistCommand()` returns `true` for a verb-less entry unless the list type is `RESPONSE`.

**Decision:** a missing verb is stored as `null`, as a missing adjective or noun is today. `getCommandSpecification`,
`CommandDescriptionMapper.mapToBO` (gives `""`), `CommandGrid`, `ViewSupporter.formatDescription` and
`WordUsageTracker` already handle `null`; the tests below pin that, because no verb-less entry has been saved so far.

- Test: also `T/view/workflow/WorkflowTwoEditorViewRoutingTest.java`, `T/view/vocabulary/` (new
  `VerblessEntryUsageTest.java`), `T/server/mapper/WorkflowMapperRealDispatchTest.java`

- [ ] **Step 1: Write the failing test** (in `WorkflowTwoEntryEditorViewTest`)

```java
@Test
void saveCommand_withoutVerb_savesTheEntry() {
    AdventureData adventure = adventureWithOneWorkflowCommand();
    when(accessService.findAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
    view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));

    assertThat(view.persistCommand()).isTrue();
    assertThat(adventure.getWorkflowData().getCommands()).hasSize(2);
}
```

In `ResponseCommandEditorViewTest` add `saveCommand_withoutVerb_isRefused`: same setup, `persistCommand()` is `false`.

Also add, each with a `CommandData` built from `new CommandDescriptionData("||")`:
- the Workflow II grid shows it together with `shiver||` (size 2);
- `ActionScanner.scanCommands` returns it, and `WordUsageTracker`'s search for another word does not throw;
- `WorkflowMapper.populate` followed by `runWorkflowTwo` tells its message.

- [ ] **Step 2: Run** `-Dtest='WorkflowTwoEntryEditorViewTest,ResponseCommandEditorViewTest'`. Expected: the new
  Workflow II test fails (`Expecting value to be true`), the Response test passes.
- [ ] **Step 3: Implement.** `setUpBinding(boolean aVerbIsRequired)`: add `asRequired` and the non-empty validator
  only when true; call it with `aCommandListType == CommandListType.RESPONSE`. Drop the later
  `verbSelector.setRequired(false)` block.
- [ ] **Step 4: Run** the same command plus `WorkflowTwoEditorViewRoutingTest,VerblessEntryUsageTest,
  WorkflowMapperRealDispatchTest`. Expected: PASS. A `NullPointerException` on the verb means a reader this plan
  missed: make it treat `null` as `""`.
- [ ] **Step 5: Commit** `fix: allow saving a workflow entry without a verb`

---

### Task 2: EXIT

**Files:**
- Create: `P/model/action/ExitActionData.java`, `P/server/action/ExitAction.java`,
  `P/server/mapper/action/ExitActionMapper.java`, `P/view/command/action/ExitActionEditor.java`
- Modify: `P/api/Action.java`, `P/api/ExecutionResult.java`, `P/server/parser/CommandExecutionResult.java`,
  `P/server/parser/GenericCommand.java`, `P/server/parser/GenericCommandChain.java`, `P/server/engine/Workflow.java`,
  `P/view/command/action/ActionSelector.java`, `P/view/command/PreconditionActionFormatter.java`
- Test: `T/server/engine/ExitActionWorkflowTest.java`, `T/server/mapper/ExitActionRealDispatchTest.java`

**Interfaces:**
- Produces: `default boolean Action.isExit()`; on `ExecutionResult`: `boolean isExit()`, `void setExit()`,
  `boolean isActionFailed()`, `void setActionFailed()`; `ExitAction extends AbstractAction`; `ExitActionData`.

- [ ] **Step 1: Write the failing tests**

```java
class ExitActionWorkflowTest {
    private final Workflow workflow = new Workflow();

    private static GenericCommand entry(GenericCommandDescription someWords, Action... someActions) {
        GenericCommand command = new GenericCommand(someWords);
        for (Action action : someActions) {
            command.addAction(action);
        }
        return command;
    }

    private void workflowTwo(String aVerb, Action... someActions) {
        GenericCommandDescription words = new GenericCommandDescription(aVerb);
        workflow.addWorkflowTwoEntry(words, entry(words, someActions));
    }

    private static Action failing(String aMessage) {
        Action action = mock(Action.class);
        when(action.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, aMessage));
        return action;
    }

    @Test
    void exit_skipsLaterActionsAndLaterEntries() {
        workflowTwo("alpha", new MessageAction("one"), new ExitAction(), new MessageAction("never"));
        workflowTwo("beta", new MessageAction("two"));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("one");
    }

    @Test
    void exit_inAResponse_skipsTheLaterRowsWithTheSameWords() {
        GenericCommandDescription words = new GenericCommandDescription("wait");
        workflow.addResponse(words, entry(words, new MessageAction("one"), new ExitAction()));
        workflow.addResponse(words, entry(words, new MessageAction("two")));

        assertThat(workflow.respondTo(words).getResultMessage()).isEqualTo("one");
    }

    @Test
    void aFailingAction_inWorkflowTwo_stillRunsTheLaterEntries() {
        workflowTwo("alpha", failing("no"));
        workflowTwo("beta", new MessageAction("two"));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("no two");
    }
}
```

`ExitActionRealDispatchTest` copies `BreakActionRealDispatchTest` with `ExitActionData` and `ExitActionMapper`, and
asserts `isExit()` is true, `isBreak()` false, and `PreconditionActionFormatter` shows `EXIT`.

- [ ] **Step 2: Run** `-Dtest='ExitAction*Test'`. Expected: compile failure, `ExitAction` does not exist.
- [ ] **Step 3: Implement.**
  - `GenericCommand.execute`: on an action's `FAILURE` also call `result.setActionFailed()`; after a successful
    action with `isExit()`, call `result.setExit()` and stop the loop, as for `isBreak()`.
  - `GenericCommandChain.execute`: if a command's result `isExit()`, stop and set the flag on the chain's result.
  - `Workflow.getExecutionResult`: turn `forEach` into a loop that stops after a result with `isExit()`.
  - Data, mapper (`@AutoRegisterMapper(priority = 30, ...)`) and editor mirror Break. Editor text: "Leave this table
    here: no further entries run. In a Response or a location or item command it does what Break does."
  - `ActionSelector`: `new ActionTypeDescriptor("Exit", "Leave this table; no further entries run", ExitActionData::new)`.
  - Formatter: `case ExitActionData _ -> "EXIT";`
- [ ] **Step 4: Run** `-Dtest='ExitAction*Test,BreakAction*Test,Workflow*Test,GenericCommand*Test'`. Expected: PASS.
- [ ] **Step 5: Commit** `feat: add the EXIT action`

---

### Task 3: Sub-workflow data and engine

**Files:**
- Create: `P/model/SubWorkflowData.java`, `T/server/engine/SubWorkflowTest.java`,
  `T/server/storage/service/SubWorkflowImportCopyTest.java`
- Modify: `P/model/WorkflowData.java`, `P/server/parser/CommandLookup.java`, `P/server/engine/Workflow.java`,
  `P/server/engine/GameContext.java`, `P/server/mapper/WorkflowMapper.java`,
  `P/server/storage/message/SystemMessageKey.java`
- Test: also `T/model/WorkflowDataStorageTest.java`, `T/server/mapper/WorkflowMapperRealDispatchTest.java`

**Interfaces:**
- Consumes: `isExit()`, `isActionFailed()` (Task 2).
- Produces:
  - `SubWorkflowData extends BasicData { String name; List<CommandData> commands }`
  - `WorkflowData.getSubWorkflows()`, `Optional<SubWorkflowData> findSubWorkflow(String anId)`
  - `static boolean CommandLookup.matches(CommandDescription anEntry, CommandDescription aTyped)`
  - `Workflow.MAX_CALL_DEPTH = 10`, `addSubWorkflow(String anId)`,
    `addSubWorkflowEntry(String anId, GenericCommandDescription, Command)`,
    `ExecutionResult call(String anId, CommandDescription aTypedWords)`,
    `ExecutionResult whileMatchingWords(Supplier<ExecutionResult>)`
  - `ExecutionResult GameContext.callSubWorkflow(String anId)`,
    `ExecutionResult GameContext.whileMatchingWords(Supplier<ExecutionResult>)` (just runs the supplier when there is
    no workflow)
  - `SystemMessageKey.SM83`

- [ ] **Step 1: Write the failing engine tests.** `SubWorkflowTest` uses the helpers `entry` and `failing` of
  `ExitActionWorkflowTest` plus:

```java
private static GenericCommandDescription words(String aVerb, String aNoun) {
    return new GenericCommandDescription(aVerb, "", aNoun);
}

private void table(String aVerb, String aNoun, Action... someActions) {
    workflow.addSubWorkflowEntry("t", words(aVerb, aNoun), entry(words(aVerb, aNoun), someActions));
}

private Action callingTable(String aVerb, String aNoun) {
    Action action = mock(Action.class);
    when(action.execute()).thenAnswer(_ -> workflow.call("t", words(aVerb, aNoun)));
    return action;
}

private String called(String aVerb, String aNoun) {
    return workflow.call("t", words(aVerb, aNoun)).getResultMessage();
}

private static final String NL = System.lineSeparator();
```

| Test | Table `t`, in this order (words: actions) | Act | Expected |
|------|-------------------------------------------|-----|----------|
| `matching_runsExactAndWildcardEntries_inListOrder` | `turn ~`: first; `turn dial`: second; `push dial`: no | `called("turn","dial")` | `"first" + NL + "second"` |
| `matching_ignoresAnEntryWithoutVerb` | `"" ""`: no | `called("turn","dial")` | `""` |
| `fromWorkflowTwo_everyEntryRuns` | `turn dial`: first; `"" ""`: second | Workflow II entry `callingTable("go","north")`, `runWorkflowTwo()` | `"first" + NL + "second"` |
| `exit_leavesTheTable` | `a ""`: one, EXIT; `a ""`: two | `called("a","")` | `"one"` |
| `aFailingAction_endsTheTable_butTheCallSucceeds` | `a ""`: failing("no"); `a ~`: two | `called("a","")` | `"no"`, state `SUCCESS` |
| `anUnmetPrecondition_skipsOnlyItsEntry` | `a ""` with a failing precondition mock; `a ""`: two | `called("a","")` | `"two"` |
| `break_skipsLaterEntriesWithTheSameWords_only` | `a x`: one, BREAK; `a x`: no; `a ~`: two | `called("a","x")` | `"one" + NL + "two"` |
| `aSelfCall_stopsAtTheDepthLimit` | `"" ""`: `callingTable("a","")` | Workflow II calls it | message is `SystemMessageKey.SM83.defaultText()` |
| `anException_restoresModeAndDepth` | `a ""`: action throwing `QuitException`; `b ""`: no | call from Workflow II 11 times, catching; then `called("c","")` after adding `c ""`: ok | `"ok"` |
| `whileMatchingWords_insideWorkflowTwo_matchesAgain` | `a ""`: yes; `b ""`: no | Workflow II entry calling `whileMatchingWords(() -> workflow.call("t", words("a","")))` | `"yes"` |
| `afterWorkflowOne_wordsMatchAgain` | `a ""`: yes; `b ""`: no | Workflow I entry `callingTable("a","")`, `runWorkflowOne()`, then `called("a","")` | `"yes" + NL + "no"` from Workflow I, then `"yes"` |
| `anUnknownTable_doesNothing` | none | `workflow.call("nope", words("a",""))` | `""`, state `SUCCESS` |

Also:
- `WorkflowDataStorageTest`: the stored document has the key `subWorkflows`.
- `WorkflowMapperRealDispatchTest`: a `WorkflowData` with one `SubWorkflowData` (id `t`, one verb-less message entry)
  is populated, and `gameContext.callSubWorkflow("t")` inside `runWorkflowTwo` returns the message; called directly
  (matching) it returns `""`.
- `SubWorkflowImportCopyTest` (pins behaviour; passes without a code change): `copyWithNewIds` on an adventure
  `Document` with a nested table `_id: "table-1"` and an action with `subWorkflowId: "table-1"` leaves both values
  unchanged while the adventure's own `_id` changes.

- [ ] **Step 2: Run** `-Dtest='SubWorkflow*Test,WorkflowDataStorageTest,WorkflowMapperRealDispatchTest'`. Expected:
  compile failure, `SubWorkflowData` and `Workflow.call` do not exist.
- [ ] **Step 3: Implement.**
  - `WorkflowData`: `List<SubWorkflowData> subWorkflows = new ArrayList<>()`; set `serialVersionUID` to
    `20261210200000L`.
  - `CommandLookup.matches`: same verb, and (same adjective and noun) or (entry noun is `WILDCARD_NOUN` and entry
    adjective is the same or empty).
  - `Workflow`: a field "runs every entry", false by default. `runWorkflowOne`/`Two` set it true,
    `whileMatchingWords` sets it false; each restores the previous value in `finally`. `call` leaves it alone.
  - `brokenWords` is a `HashSet<CommandDescription>` of the entries' descriptions (`GenericCommandDescription.equals`
    compares verb, adjective and noun).
  - `call`:

```java
if (callDepth >= MAX_CALL_DEPTH) { warn; return FAILURE with SM83; }
callDepth++; try {
    for each entry of the table (none for an unknown id: warn):
        if (!runsEveryEntry && !CommandLookup.matches(entry.words(), aTypedWords)) continue;
        if (brokenWords.contains(entry.words())) continue;
        result = entry.command().execute();
        keep result's message if not blank;
        if (result.isExit() || result.isActionFailed()) break;
        if (result succeeded && the command has an isBreak() action) brokenWords.add(entry.words());
} finally { callDepth--; }
return SUCCESS with the kept messages joined by System.lineSeparator();
```

  - `GameContext.callSubWorkflow` builds the typed words from `currentVerb`, `currentAdjective`, `currentNoun`.
  - `WorkflowMapper.populate`: `addSubWorkflow` for every table, then its commands in list order.
- [ ] **Step 4: Run** the same command plus `Workflow*Test,SystemMessage*Test`. Expected: PASS.
- [ ] **Step 5: Commit** `feat: run sub-workflows`

---

### Task 4: CALL

**Files:**
- Create: `P/model/action/CallActionData.java`, `P/server/action/CallAction.java`,
  `P/server/mapper/action/CallActionMapper.java`, `P/view/command/action/CallActionEditor.java`
- Modify: `P/view/command/action/ActionSelector.java`, `P/view/command/PreconditionActionFormatter.java`,
  `P/server/action/SpeakAction.java`
- Test: `T/server/mapper/CallActionRealDispatchTest.java`, `T/view/command/action/CallActionEditorTest.java`,
  `T/server/engine/SpeakGameLoopTest.java`

**Interfaces:**
- Consumes: `GameContext.callSubWorkflow`, `whileMatchingWords`, `WorkflowData.getSubWorkflows`, `findSubWorkflow`.
- Produces: `CallActionData { String subWorkflowId }`; `new CallAction(String aSubWorkflowId, GameContext)`;
  `CallActionEditor(CallActionData, AdventureData)`.

- [ ] **Step 1: Write the failing tests.**
  - Dispatch: a `CallActionData` with id `t` maps to a `CallAction` that, with `t` holding a message entry and run
    from `runWorkflowTwo`, returns that message; `mapToDO` gives the id back.
  - `CallActionEditorTest`: the drop-down lists the adventure's table names; `validate()` is false and the field
    invalid with no id in the data, true with a table's id preset; summary is the name, else `(none)`. ComboBox
    selection is unreliable under `BrowserlessTest` (`../AGENTS-testing.md`): assert items through
    `getListDataView()` and preset ids instead of choosing.
  - Formatter: `CALL wizard moves`; `CALL ?` for a null or unknown id.
  - `SpeakGameLoopTest.anOrderMatchesItsWords_alsoWhenSpeakRunsFromWorkflowTwo`: a Workflow II entry does Speak; the
    addressee's order `wave` calls a table with entries `wave` (message "waves") and `jump` (message "jumps"); the
    told text contains "waves" and not "jumps".
- [ ] **Step 2: Run** `-Dtest='CallAction*Test,SpeakGameLoopTest'`. Expected: compile failure; after stubbing, the
  Speak test fails because "jumps" is told.
- [ ] **Step 3: Implement.** `CallAction.execute()` returns `gameContext.callSubWorkflow(subWorkflowId)`. The mapper
  follows `SpeakActionMapper` (priority 30). The editor has a required `ComboBox<SubWorkflowData>` labelled
  "Sub-workflow". `ActionSelector`:
  `new ActionTypeDescriptor("Call", "Run a sub-workflow, then carry on", CallActionData::new)`. In `SpeakAction.give`
  run `carryOut` inside `context.whileMatchingWords`. The `PreconditionActionFormatter` constructor indexes the table
  names by id, as it does for pictures and sounds.
- [ ] **Step 4: Run** `-Dtest='CallAction*Test,Speak*Test,*FormatterTest,Action*Test'`. Expected: PASS.
- [ ] **Step 5: Commit** `feat: add the CALL action`

---

### Task 5: Delete and usage checks

**Files:**
- Create: `P/view/workflow/SubWorkflowUsageTracker.java`, `T/view/workflow/SubWorkflowUsageTrackerTest.java`
- Modify: `P/view/support/ActionScanner.java`, `P/view/vocabulary/WordUsageTracker.java`

**Interfaces:**
- Consumes: `SubWorkflowData`, `CallActionData`.
- Produces: `ActionScanner.Origin` gets a fifth component `String subWorkflowId` (existing constructors stay);
  `SubWorkflowUsageTracker.findCallers(AdventureData, String aSubWorkflowId)` returning
  `List<SubWorkflowUsage>`, with `record SubWorkflowUsage(String source, String locationDescription,
  String commandSpecification) implements TrackedUsage`.

- [ ] **Step 1: Write the failing tests.** With an adventure whose table `wizard` holds one entry (verb `wave`, a
  `MessageActionData`, a Carried condition on an item):
  - `MessageUsageTracker.countMessageUsages` is 1 and the usage names `Sub-workflow 'wizard' entry`.
  - `ItemUsageTracker` reports the item as used there.
  - `WordUsageTracker` reports `wave` with type `Sub-workflow 'wizard' entry`.
  - `findCallers("wizard")` lists a Workflow II entry and a location command that CALL it, and not the table's call
    of itself.
- [ ] **Step 2: Run** `-Dtest='SubWorkflowUsageTrackerTest'`. Expected: compile failure, tracker missing.
- [ ] **Step 3: Implement.** `ActionScanner.scanWorkflow` walks every table with the source
  `"Sub-workflow '" + name + "' entry"` and its id. `WordUsageTracker.typeOf` returns the source for these origins
  (today its default would call them an exit). A caller without a source is shown as `Location '<description>'`.
- [ ] **Step 4: Run** `-Dtest='*UsageTracker*Test,ActionScanner*Test'`. Expected: PASS.
- [ ] **Step 5: Commit** `feat: include sub-workflows in the usage checks`

---

### Task 6: The Sub-workflows screen

**Files:**
- Create: `P/view/workflow/SubWorkflowsMenuView.java`, `T/view/workflow/SubWorkflowsMenuViewTest.java`
- Modify: `P/view/adventure/AdventureEditorView.java`
- Test: also the adventure editor's existing view test

**Interfaces:**
- Consumes: `SubWorkflowUsageTracker.findCallers`.
- Produces: route `author/adventures/:adventureId/subworkflows` (`WorkflowMainLayout`, `ROLE_AUTHOR`);
  package-private `boolean create(String aName)`, `boolean rename(SubWorkflowData, String aName)`,
  `ConfirmDialog buildDeleteConfirmDialog(SubWorkflowData)`, `void confirmDelete(SubWorkflowData)`.

- [ ] **Step 1: Write the failing tests** (set up as `WorkflowTwoEditorViewRoutingTest`):
  - title `Sub-workflows for The Demo`; columns Name, Entries, Used by.
  - `create(" Wizard ")` stores `Wizard` and saves; then `create("wizard")` and `create("  ")` return false and
    store nothing.
  - `rename` keeps the id; renaming to its own name in other case is allowed.
  - `confirmDelete` of a called table opens no delete dialog and shows a notification naming the callers; of an
    uncalled one, confirming removes it and saves.
  - the adventure editor has a button `Sub-workflows` after `Responses`.
- [ ] **Step 2: Run** `-Dtest='SubWorkflowsMenuViewTest,AdventureEditorView*Test'`. Expected: compile failure.
- [ ] **Step 3: Implement.** Model the screen on `VariablesMenuView`: buttons Create and Back, context menu Rename,
  Find Usage (`ViewSupporter.showUsages("Sub-workflow Usage", "sub-workflow", name, callers)`), Delete. Create and
  Rename use a dialog with one text field. Back goes to the adventure editor through `HistoryNavigation`. The new
  adventure-editor button copies the Responses button. Empty text: "No sub-workflows yet. Create one to get started."
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `feat: add the Sub-workflows screen`

---

### Task 7: The entries of one table

**Files:**
- Create: `P/view/workflow/SubWorkflowEditorView.java`, `P/view/workflow/SubWorkflowEntryEditorView.java`,
  `T/view/workflow/SubWorkflowEditorViewTest.java`, `T/view/workflow/SubWorkflowEntryEditorViewTest.java`
- Modify: `P/view/workflow/CommandListEditorView.java`, `SingleCommandEditorView.java`, `CommandListType.java`,
  `SubWorkflowsMenuView.java`, `P/view/command/CommandGrid.java`, `P/view/support/RouteIds.java`

**Interfaces:**
- Consumes: `WorkflowData.findSubWorkflow`, `SubWorkflowsMenuView`.
- Produces:
  - `RouteIds.SUB_WORKFLOW_ID("subWorkflowId")`, `CommandListType.SUB_WORKFLOW`
  - `CommandGrid.showInGivenOrder(Collection<CommandData>)`
  - in both base editors, overridable: `protected List<CommandData> commands()`,
    `protected RouteParameters routeParameters(String aCommandIdOrNull)`, and a hook run in `beforeEnter` that reads
    further route parameters and may forward
  - routes `.../subworkflows/:subWorkflowId`, `.../:subWorkflowId/new`, `.../:subWorkflowId/:commandId/edit`
  - package-private `void move(CommandData anEntry, int aDelta)` on `SubWorkflowEditorView`

- [ ] **Step 1: Write the failing tests.**
  - List: title `Sub-workflow wizard for The Demo`; entries `b`, `a` show in that order; `move(a, -1)` stores `a`,
    `b` and saves; moving the first up or the last down changes and saves nothing; an unknown table id forwards to
    `SubWorkflowsMenuView`; buttons `Move up` and `Move down` are disabled with no row selected.
  - Entry: a new entry without a verb is appended at the end; saving an existing first entry keeps it first; the noun
    list offers `~`; the verb is not required; Clicked is offered; titles are `New Sub-workflow entry` and
    `Edit Sub-workflow entry: …`.
- [ ] **Step 2: Run** `-Dtest='SubWorkflowE*Test'`. Expected: compile failure.
- [ ] **Step 3: Implement.** The new views subclass the two unrouted base classes, `CommandListEditorView` and
  `SingleCommandEditorView`, never a `WorkflowTwo…` view (`@RouteAlias` is inherited and the routes would collide).
  The base classes gain a constructor without the list accessor. `SUB_WORKFLOW` behaves as `RESPONSE` for the wildcard noun, as
  `WORKFLOW_TWO` for Clicked and Timeout, and needs no verb. The entry editor's help text now depends on the list
  type, because its current text ("They are not evaluated against the player's input") is wrong here. For
  `SUB_WORKFLOW`: "The words are matched when the table is called from a typed command, and ignored when it is called
  from Workflow I or II. All three are optional." Help text of the list: "Entries run from top to bottom
  until an Exit. Called from a typed command, only entries whose words match run; called from Workflow I or II, all
  do." Item label `Sub-workflow entry`. Empty text: "No entries yet. Create one to get started." In
  `SubWorkflowsMenuView` add Open to the context menu and on double-click. Decode `:subWorkflowId` with
  `AdventureRouteResolver.decodeRouteParam`.
- [ ] **Step 4: Run** `-Dtest='com.pdg.adventure.view.workflow.*Test'`. Expected: PASS.
- [ ] **Step 5: Start the app once**, as in `../AGENTS-verification.md` (throwaway database, port 8080 free): route
  errors only show at startup. Expected: "Started AdventureBuilderServer". Stop it and drop the database.
- [ ] **Step 6: Commit** `feat: edit the entries of a sub-workflow`

---

### Task 8: Documentation

**Files:**
- Modify: `docs/handbooks/author/09-workflow.md`, `docs/handbooks/author/appendix-a-action-and-condition-reference.md`,
  `docs/specs/02-functional-requirements.md`, `03-domain-model.md`, `04-runtime-engine.md`,
  `05-persistence-and-mappers.md`, `07-ui-and-navigation.md`, `CHANGELOG.md`, `../AGENTS-engine.md`

- [ ] **Step 1: Write the texts** from the design's Behaviour and "What the author sees" sections. Handbook: a
  section "Sub-workflows" with the `turn dial` / `turn ~` example and why it needs EXIT. Appendix: CALL and EXIT,
  noting they are PAW's `PROCESS` and `DONE`. System message 83 where messages are listed. CHANGELOG under
  Unreleased: Added (Sub-workflows, CALL, EXIT) and Fixed (Task 1).
- [ ] **Step 2: Check** `grep -rn "Sub-workflow" docs/handbooks docs/specs CHANGELOG.md ../AGENTS-engine.md` lists
  every file above, and every new `#anchor` link points at an existing heading.
- [ ] **Step 3: Commit** `docs: describe sub-workflows, CALL and EXIT` (`../AGENTS-engine.md` is outside git).

---

### Task 9: Verify

- [ ] **Step 1:** Run the full test command. Expected: BUILD SUCCESS, no failures.
- [ ] **Step 2:** Follow `../AGENTS-verification.md`: own instance on the throwaway database `adventures_e2e`, only
  with port 8080 free. Create a table, add two entries, move one, call it from a Response, play it, then try to
  delete it. Drop the database and stop the instance afterwards.
- [ ] **Step 3:** Report what was checked in the browser and what was not (Safari at least).

# TIME Action and TIMEOUT Condition Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Authors can make the game run its Processes when the player does nothing for some seconds (`Time`), and tell such a run apart (`Timeout`).

**Architecture:** `TimeAction` writes two game variables. `AdventureRunSession` reads them after each turn, `AdventureRunView` hands them to a browser timer on the message input, and the timer sends a DOM event that runs `GameLoop.processTimeout()`.

**Tech Stack:** Java 25, Spring Boot, Vaadin 25.3 (Flow), JUnit 5, AssertJ, Mockito, browserless-test-junit6.

**Spec:** `docs/superpowers/specs/2026-11-29-time-action-design.md`

Paths below are relative to `server/`. `main/` = `src/main/java/com/pdg/adventure/`, `test/` = `src/test/java/com/pdg/adventure/`.

## Global Constraints

- This plan and its spec start out uncommitted: commit them before creating a worktree.
- Start from a branch that contains commit `64c16534` (`main` lacks two fix commits that touch `CHANGELOG.md` and `PreconditionActionFormatter.java`). Run `git status` before each commit and add only the task's files. The owner may be editing the same checkout: prefer a worktree.
- Duration: whole seconds, 0 to 999; 0 is off.
- Variable names: `TIMEOUT_SECONDS`, `TIMEOUT_START_ONLY`.
- Checkbox label: `Only while nothing has been typed`.
- Engine texts come from `SystemMessageKey` (`SM35`), read with `defaultText()` when the turn runs.
- Write each test first and watch it fail. Do not run `mvn` while the editor's compile hook is running.
- Add `// TODO: Review needed — [reason]` where a task says so (`AGENTS.md`).
- New action: mapper `@Service` + `@AutoRegisterMapper(priority = 30, ...)`; condition mapper priority 20; editors `@AutoRegisterActionEditor` / `@AutoRegisterConditionEditor`.
- End every commit message with `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

## Review Focus

1. A timeout crosses with a submitted line: the stale timeout must be ignored (Task 5).
2. A duration that is null, negative or huge (imported data, Set Variable): off or capped, never an immediately repeating timer (Tasks 1, 3).
3. A turn that throws: a typed turn must not leave the timer dead; a failing timeout must not repeat the error every few seconds (Task 5).
4. Loading a saved game: the timer follows the saved values; a save without them leaves the current ones (Task 3).
5. A timeout run must not see the last typed words, and `NOT Timeout` must hold on typed turns only (Task 2).

---

### Task 1: Time action (engine and data)

**Files:**
- Create: `main/server/engine/InputTimeout.java`, `main/model/action/TimeActionData.java`, `main/server/action/TimeAction.java`, `main/server/mapper/action/TimeActionMapper.java`
- Modify: `main/server/support/VariableProvider.java`, `main/server/engine/AdventureRunSessionFactory.java` (next to the `PROMPT` reset), `main/view/support/VariableChoices.java`
- Test: `test/server/action/TimeActionTest.java`, `test/server/mapper/action/TimeActionMapperTest.java`, `test/server/engine/AdventureRunSessionFactoryTest.java`, `test/view/support/VariableChoicesTest.java`

**Interfaces — Produces:**
- `public record InputTimeout(int seconds, boolean onlyWhileNothingTyped)` with `public static final int MAX_SECONDS = 999`
- `VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME = "TIMEOUT_SECONDS"`, `VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME = "TIMEOUT_START_ONLY"`
- `TimeActionData extends ActionData`: `Integer seconds`, `boolean onlyWhileNothingTyped`
- `new TimeAction(Integer aSeconds, boolean anOnlyWhileNothingTyped, VariableProvider aVariableProvider)` with getters `getSeconds()`, `isOnlyWhileNothingTyped()`
- `TimeActionMapper(MapperSupporter)`, maps both directions

- [ ] **Step 1: Write the failing tests**

```java
// TimeActionTest; variables is a new VariableProvider, value(name) reads it
@Test void execute_setsBothVariables_andTellsNothing() {
    ExecutionResult result = new TimeAction(10, true, variables).execute();
    assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    assertThat(result.getResultMessage()).isEmpty();
    assertThat(value("TIMEOUT_SECONDS")).isEqualTo(10);
    assertThat(value("TIMEOUT_START_ONLY")).isEqualTo(1);
}
@Test void execute_withTheCheckboxOff_clearsStartOnly()   // preset 1, run (10, false) -> 0
@Test void execute_withZero_switchesTheTimeoutOff()       // preset 10, run (0, false) -> seconds 0

@ParameterizedTest @NullSource @ValueSource(ints = {-1, 1000})
void execute_withAMissingOrOutOfRangeDuration_changesNothing(Integer seconds)
    // preset seconds 5, startOnly 0; run (seconds, true); both unchanged, SUCCESS

// TimeActionMapperTest
@Test void mapsBothFieldsToTheActionAndBack()             // 10/true -> BO -> DO: 10/true

// AdventureRunSessionFactoryTest
@Test void start_switchesTheTimeoutOff_whateverTheLastRunLeft()
    // preset both variables to 7, start as the other start tests do, both are 0

// VariableChoicesTest: update all three assertions to include, in this order,
//   "PROMPT", "TIMEOUT_SECONDS", "TIMEOUT_START_ONLY", "TURNS", "VISITED"
```

- [ ] **Step 2: Run** `mvn test -Dtest='TimeAction*Test,AdventureRunSessionFactoryTest,VariableChoicesTest'`. Expected: compile failure, `TimeAction` unknown.
- [ ] **Step 3: Implement** the interfaces above. `TimeAction.execute()` writes the variables only for `0 <= seconds <= InputTimeout.MAX_SECONDS`; it returns SUCCESS with no text and does not override `isInformationalOnly`. Add `TODO: Review needed` on `MAX_SECONDS` (range is the builder's call; PAW's options 2 and 4 are not offered) and on the factory reset (an authored variable of the same name is overwritten).
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `feat: add the Time action`

---

### Task 2: Timeout condition and the timeout run

**Files:**
- Create: `main/model/condition/TimeoutConditionData.java`, `main/server/condition/TimeoutCondition.java`, `main/server/mapper/condition/TimeoutConditionMapper.java`
- Modify: `main/server/engine/GameContext.java`, `main/server/engine/GameLoop.java`
- Test: `test/server/condition/TimeoutConditionTest.java`, `test/server/mapper/condition/TimeoutConditionMapperTest.java`, `test/server/engine/TimeoutGameLoopTest.java`

**Interfaces — Produces:**
- `GameContext`: `void beginTimeout()`, `void endTimeout()`, `boolean isTimeout()`
- `new TimeoutCondition(GameContext aGameContext)`; SUCCESS only while `isTimeout()`, no failure message
- `TimeoutConditionData extends PreConditionData` (no fields); mapper `(MapperSupporter, GameContext)`, keeps the id both ways
- `GameLoop.CommandOutcome processTimeout()`

- [ ] **Step 1: Write the failing tests.** `TimeoutGameLoopTest` copies the setup and `process(...)` helpers of `ClickGameLoopTest`, with the verb `wait` added to the vocabulary; `timeout()` is `new TimeoutCondition(gameContext)`.

```java
@Test void timeout_tellsSm35_thenWhatTheProcessesSay() {
    process("The candle flickers.", timeout());
    assertThat(gameLoop.processTimeout()).isEqualTo(GameLoop.CommandOutcome.CONTINUE);
    assertThat(told).containsExactly(SystemMessageKey.SM35.defaultText(), "The candle flickers.");
}
@Test void timeout_countsNoTurn()                       // turns() == 0 afterwards
@Test void timeout_doesNotSeeTheLastTypedCommand() {
    gameContext.setCurrentPreposition("on");
    process("Switched on.", new PrepositionCondition("on", gameContext));
    gameLoop.processTimeout();
    assertThat(told).containsExactly(SystemMessageKey.SM35.defaultText());
}
@Test void notTimeout_keepsAProcessToTypedTurns() {
    process("Tick.", new NotCondition(timeout()));
    gameLoop.processTimeout();
    assertThat(told).doesNotContain("Tick.");
    gameLoop.processCommand("wait");
    assertThat(told).contains("Tick.");
}
@Test void timeout_isOverAfterTheRun()                  // !gameContext.isTimeout()
@Test void timeout_whenAProcessQuits_returnsQuitAndEndsTheTimeout()
@Test void timeout_whenAProcessThrowsUnresolvedReference_tellsItAndContinues()
// the last two mirror the click_ tests of the same names

// TimeoutConditionTest: FAILURE with empty message outside a run; SUCCESS between beginTimeout and endTimeout
// TimeoutConditionMapperTest: id survives data -> BO -> data
```

- [ ] **Step 2: Run** `mvn test -Dtest='Timeout*Test'`. Expected: compile failure.
- [ ] **Step 3: Implement.** Move the seven `setCurrent…(null)` calls of `beginClick` into a private `clearTypedWords()` used by `beginClick` and `beginTimeout`. `processTimeout()` has the shape of `processClick`: `beginTimeout()`, tell `SM35`, tell the result of `runProcesses()`, same exception handling, `endTimeout()` in `finally`; no `TURNS` increment, with `TODO: Review needed` (follows PAW's flowchart).
- [ ] **Step 4: Run** `mvn test -Dtest='Timeout*Test,Click*Test,GameContextClickTest'`. Expected: PASS.
- [ ] **Step 5: Commit** `feat: add the Timeout condition and the timeout run`

---

### Task 3: Run session

**Files:**
- Modify: `main/server/engine/AdventureRunSession.java`
- Test: `test/server/engine/AdventureRunSessionTest.java`, `test/server/engine/GameStateSnapshotterTest.java`

**Interfaces:**
- Consumes: `InputTimeout`, the two variable names, `GameLoop.processTimeout()`
- Produces: `public RunResult submitTimeout()`, `public Optional<InputTimeout> inputTimeout()`

- [ ] **Step 1: Write the failing tests** (sessions built with a `VariableProvider`, as the `PROMPT` test does)

```java
inputTimeout_isEmptyByDefault()
@CsvSource({"5,0,5,false", "5,1,5,true", "5,7,5,true", "5000,0,999,false"})
inputTimeout_readsTheVariables(int seconds, int startOnly, int expectedSeconds, boolean expectedStartOnly)
@ValueSource(ints = {0, -3}) inputTimeout_isEmptyForZeroOrLess(int seconds)
inputTimeout_isEmptyOnceTheGameIsOver()                  // seconds 5, supersede()
submitTimeout_returnsSm35AndTheProcessText_withAPrompt() // not game over, prompt not blank
submitTimeout_usesTheAdventuresWordingForSm35()          // Map.of(SystemMessageKey.SM35.id(), "The clock ticks.")
submitTimeout_afterSupersede_reportsEndedElsewhere()     // lines == ENDED_ELSEWHERE_TEXT, gameOver
submitTimeout_afterGameOver_runsNoProcess()              // empty lines, gameOver

// GameStateSnapshotterTest
restore_bringsBackTheSavedTimeout()                      // capture with 5/1, set 0/0, restore -> 5/1
restore_ofASaveWithoutTimeoutVariables_leavesThemAlone() // remove both from the snapshot map, preset 9 -> stays 9
```

- [ ] **Step 2: Run** `mvn test -Dtest='AdventureRunSessionTest,GameStateSnapshotterTest'`. Expected: compile failure. The two snapshot tests are expected to pass once it compiles: they pin behaviour that exists.
- [ ] **Step 3: Implement.** `submitTimeout` has the guards of `submitClick` and runs `play(gameLoop::processTimeout)` inside `runBound`. `inputTimeout()` is empty when game over or seconds <= 0, caps at `MAX_SECONDS`, and treats any non-zero start-only value as true.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `feat: let a run session time out`

---

### Task 4: Authoring UI

**Files:**
- Create: `main/view/command/action/TimeActionEditor.java`, `main/view/command/condition/TimeoutConditionEditor.java`
- Modify: `main/view/command/action/ActionSelector.java`, `main/view/command/condition/ConditionSelector.java`, `main/view/command/condition/ConditionListEditor.java`, `main/view/command/PreconditionActionEditor.java`, `main/view/workflow/SingleCommandEditorView.java`, `main/view/command/PreconditionActionFormatter.java`
- Test: `test/view/command/action/{TimeActionEditorTest,ActionSelectorTest,ActionEditorFactoryTest}.java`, `test/view/command/condition/{TimeoutConditionEditorTest,ConditionSelectorTest,ConditionEditorFactoryTest}.java`, `test/view/command/{PreconditionActionFormatterActionsTest,PreconditionActionFormatterConditionsTest}.java`

**Interfaces — Consumes:** `TimeActionData`, `TimeoutConditionData`, `InputTimeout.MAX_SECONDS`

- [ ] **Step 1: Write the failing tests**

```java
// TimeActionEditorTest (find the IntegerField and Checkbox as PlayActionEditorTest finds its field)
newAction_hasNoSecondsAndTheCheckboxOff_andDoesNotValidate()
showsTheStoredValues()                       // 20 / true
editingWritesIntoTheData()                   // set 30 and checked -> data 30 / true
validate_acceptsZeroAnd999_rejectsMinus1And1000AndEmpty()  // message "Please enter a whole number from 0 to 999"
summary()                                    // null -> "(none)"; 20/false -> "20 s"; 20/true -> "20 s, only while nothing typed"

// TimeoutConditionEditorTest: validate() true, getConditionSummary() "timeout"
// ActionSelectorTest: choosing "Time" and pressing Add hands out TimeActionData
// both factory tests: createEditor returns the new editor class
// formatter: TIME 20/false -> "TIME 20"; 20/true -> "TIME 20 (nothing typed)"; null -> "TIME ?";
//            TimeoutConditionData -> "TIMEOUT"; negated -> "NOT_TIMEOUT"
// ConditionSelectorTest:
timeout_isOfferedForProcessesOnly()          // new ConditionSelector(true) has TIMEOUT_LABEL, (false) has not
// and change offeringClicked_addsExactlyThatOneEntry to
offeringTheProcessConditions_addsExactlyTwoEntries()       // size(true) == size(false) + 2
```

`TIMEOUT_LABEL = "Timeout (the player did nothing in time)"`.

- [ ] **Step 2: Run** `mvn test -Dtest='Time*EditorTest,*SelectorTest,*EditorFactoryTest,PreconditionActionFormatter*Test'`. Expected: compile failure.
- [ ] **Step 3: Implement.**
  - `TimeActionEditor(TimeActionData)`: title "Time Action"; description "When the player does nothing for this many seconds, the game says "Time passes..." and runs the Processes again."; `IntegerField` "Seconds" (min 0, max 999, helper "0 switches the timeout off"); the checkbox; below it "Unchecked: every key press starts the countdown again, also in the middle of a line."
  - `TimeoutConditionEditor(TimeoutConditionData)`: one `Span`, "Succeeds only while the Processes run because the player did nothing in time (see the Time action)."
  - `ActionSelector`: `("Time", "Run the Processes again when the player does nothing for some seconds; 0 switches it off", TimeActionData::new)`.
  - Rename the parameter and field `offersClicked` to `forProcesses` in the four files that pass it on, update the javadocs, and offer both conditions when it is true.
  - Formatter: a `case` for `TimeActionData`; the condition's default branch already yields `TIMEOUT`.
- [ ] **Step 4: Run** `mvn test -Dtest='Time*EditorTest,*SelectorTest,*EditorFactoryTest,PreconditionActionFormatter*Test,*CommandEditorViewTest'`. Expected: PASS.
- [ ] **Step 5: Commit** `feat: author the Time action and Timeout condition`

---

### Task 5: Timer on the play screen

**Files:**
- Create: `main/view/adventure/InputTimer.java`
- Modify: `main/view/adventure/AdventureRunView.java`
- Test: `test/view/adventure/InputTimerTest.java`, `test/view/adventure/AdventureRunViewTest.java`

**Interfaces:**
- Consumes: `session.submitTimeout()`, `session.inputTimeout()`
- Produces:
  - `InputTimer`: `static final String EVENT = "ab-timeout"`; `interface Browser { void execute(String aScript, Serializable... someParameters); }` (runs on the message input element); `InputTimer(Browser)`; `void arm(InputTimeout aTimeout, int aToken)` with parameters `seconds, onlyWhileNothingTyped, token`; `void disarm(int aToken)` with parameters `0, false, token`
  - `AdventureRunView`: package-private `void handleTimeout(int aToken)`, `void setInputTimerBrowser(InputTimer.Browser)`

- [ ] **Step 1: Write the failing tests**

```java
// InputTimerTest, recording calls as SoundPlayerTest does
arm_passesSecondsCheckboxAndToken()          // params containsExactly(5, true, 3)
disarm_passesZero()                          // containsExactly(0, false, 4)
script_listensForActivityAndSendsTheEvent()  // contains "keydown", "input", "submit", "visibilitychange", "ab-timeout"

// AdventureRunViewTest; "token" = third parameter of the last recorded timer call.
// Mockito returns Optional.empty() for inputTimeout() unless stubbed, so existing tests need no change.
theOpeningRoom_armsTheTimer()                            // stub Optional.of(new InputTimeout(5, true)) -> (5, true, token)
aTimeoutWithTheCurrentToken_isPlayed_andRearms()         // submitTimeout called, line rendered, new token greater
aTimeoutCrossingASubmittedLine_isIgnored()               // take token, submit a line, handleTimeout(old) -> never()
aTimeout_isIgnored_whileTheInputIsDisabledOrWithoutASession()
gameOver_disarmsTheTimer()                               // last call seconds 0
aTypedTurnThatThrows_rearmsTheTimer()
aTimeoutThatThrows_disarmsTheTimer_andShowsTheError()
detachingTheView_makesAPendingTimeoutStale()
enteringAgain_makesThePreviousRunsTimeoutStale()
aTimeoutEvent_asTheBrowserReportsIt_reachesTheSession()  // ComponentTester<MessageInput> like PictureTester:
                                                         // fireDomEvent("ab-timeout", {"event.detail": token})
```

- [ ] **Step 2: Run** `mvn test -Dtest='InputTimerTest,AdventureRunViewTest'`. Expected: compile failure.
- [ ] **Step 3: Implement `InputTimer`** with this script (`this` is the message input):

```js
const input = this;
let timer = input._abTimer;
if (!timer) {
  timer = input._abTimer = { handle: null, waiting: false };
  timer.stop = () => { clearTimeout(timer.handle); timer.handle = null; };
  timer.restart = () => {
    timer.stop();
    if (timer.waiting || timer.seconds <= 0 || !input.isConnected || document.hidden) return;
    if (timer.startOnly && input.value) return;
    const token = timer.token;
    timer.handle = setTimeout(() => {
      if (!input.isConnected || input.disabled) return;
      timer.waiting = true;
      input.dispatchEvent(new CustomEvent('ab-timeout', { detail: token }));
    }, timer.seconds * 1000);
  };
  // deferred, so that value already holds the key just typed
  const activity = () => setTimeout(timer.restart);
  input.addEventListener('input', activity);
  input.addEventListener('keydown', activity);
  input.addEventListener('submit', () => { timer.waiting = true; timer.stop(); });
  const visibility = () => {
    if (!input.isConnected) { timer.stop(); document.removeEventListener('visibilitychange', visibility); return; }
    timer.restart();
  };
  document.addEventListener('visibilitychange', visibility);
}
timer.seconds = $0; timer.startOnly = $1; timer.token = $2;
timer.waiting = false;
timer.restart();
```

- [ ] **Step 4: Wire the view.**
  - Browser: `(script, params) -> messageInput.getElement().executeJs(script, params)`; DOM listener for `InputTimer.EVENT` with event data `event.detail`, calling `handleTimeout`.
  - A field `int timeoutToken`, raised on every arm, disarm and detach.
  - Arm from `session.inputTimeout()` (empty means disarm) after `renderOpeningRoom` (also when it failed), at the end of `render` unless game over (then disarm), and when a typed turn or a click throws.
  - Disarm when `beforeEnter` drops an earlier session. `onDetach` only raises the token (the script checks `isConnected`).
  - `handleTimeout` returns unless `session != null`, the input is enabled and the token is current; renders `session.submitTimeout()`; on a `RuntimeException` shows `GAMEPLAY_ERROR_TXT` correctly formatted and disarms.
  - `TODO: Review needed` on: hidden-tab pause, cleared box restarting the countdown, disarm after a failed timeout.
- [ ] **Step 5: Run** the same command. Expected: PASS.
- [ ] **Step 6: Commit** `feat: time out the input on the play screen`

---

### Task 6: Documentation and verification

**Files:**
- Modify: `CHANGELOG.md` (new `### Added` under `[Unreleased]`), `docs/handbooks/author/appendix-a-action-and-condition-reference.md` (action row **Time**, condition row **Timeout**, the two variables beside `PROMPT`), `docs/handbooks/author/09-workflow.md` (subsection after "Clicking the picture"), `docs/specs/04-runtime-engine.md` (timeout run next to the clicks section, both catalogs, GameContext list, run session), `docs/specs/02-functional-requirements.md` (new entry B15), `docs/specs/07-ui-and-navigation.md` (play screen: when the countdown starts and stops, key presses restarting it, the hidden-tab pause)
- Modify, outside this repository: `/Users/mafw/workroom/projects/adventurebuilder/AGENTS-engine.md` (turn pipeline: a third entry point, `processTimeout`)

- [ ] **Step 1: Write the documentation** from the spec. The handbook must also say: Processes run only after input, so start the first countdown with an **Arrival Process** (guard it, it fires on every arrival and `look`) or a Response; every Process runs on a timeout, so use `NOT Timeout` to keep one to real turns; a precondition with a failure message shows it on each timeout too.
- [ ] **Step 2: Run** `mvn test`. Expected: BUILD SUCCESS; report the test count.
- [ ] **Step 3: Check in a real browser** as `AGENTS-verification.md` describes: throwaway database `adventures_e2e`, never the owner's instance on 8080, `playwright-core` in the scratchpad driving Brave. Build an adventure with an Arrival Process `Time 2` and a Process `Timeout` → message "Tick". Expected:
  1. Idle: "Time passes..." and "Tick" after about 2 s, repeating.
  2. Checkbox off: nothing while a key is pressed every second; after stopping it fires and the typed text is still there.
  3. Checkbox on: nothing while text is in the box; after clearing it, it fires.
  4. Submitting a line starts a new full countdown.
  5. With `document.hidden` overridden to true and a `visibilitychange` event dispatched: nothing; shown again: it fires after 2 s.
  6. After quitting, and after Back, no further timeout; no console errors.

  Steps 2 and 3 are the only proof that `keydown` and a current `value` reach the script through `vaadin-message-input`. Drop the database afterwards. Report that Safari was not checked.
- [ ] **Step 4: Commit** `docs: describe the Time action and Timeout condition`

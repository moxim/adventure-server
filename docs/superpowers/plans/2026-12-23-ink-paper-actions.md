# Ink and Paper Actions Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Authors can set the colour of the game's text (Ink) and of the play area's background (Paper) with two actions.

**Architecture:** Both actions set a nullable colour in `GameContext`, which the snapshot saves. `InkAction` also returns a marker inside the turn's text; `FontMarkup` splits the text by font and ink, and `AdventureRunView` shows each run as a message with a CSS class. Paper is read after each turn, like the picture, and set on the section that holds picture and text.

**Tech Stack:** Java 25, Spring Boot 4.2.1, Spring Data MongoDB, Vaadin 25.4.0 (Flow), JUnit 5 + AssertJ + Mockito, Vaadin browserless tests, Maven.

**Spec:** `docs/superpowers/specs/2026-12-23-ink-paper-actions-design.md`

Paths are relative to `server/`. `main/…` means `src/main/java/com/pdg/adventure/…`, `test/…` means `src/test/java/com/pdg/adventure/…`.

## Global Constraints

- Branch `feature/ink-paper`, from `main`. Once this plan is approved, commit locally after each task when its tests pass. Add files by name and check the staged list; `docs/handbooks/images/playful/first-adventure-in-six-steps.svg` is the owner's and stays out. Commit messages end with the `Co-Authored-By` line and have no `Claude-Session` line. Ask before pushing.
- `export JAVA_HOME=/opt/homebrew/opt/openjdk@25`. One test class: `mvn -q test -Dtest=Name`. Wait for the `mvn compile` hook to finish after an edit.
- **Full suite:** `mvn test`. Run it once before Task 1 and write down the number of tests; explain every difference afterwards.
- Stored colours are `DEFAULT` or `#RRGGBB` in upper case. In `GameContext` and in the snapshot, `null` is Default.
- Names: Black `#000000`, Blue `#0000FF`, Red `#FF0000`, Magenta `#FF00FF`, Green `#00FF00`, Cyan `#00FFFF`, Yellow `#FFFF00`, White `#FFFFFF`.
- Only a `GameColour` (always valid) may reach CSS, never a raw string.
- An adventure without Ink and Paper produces exactly the output it does today.
- No new system messages. Use AssertJ. Add `// TODO: Review needed — [reason]` where ambiguity is met.
- Never touch the owner's dev databases or processes.

## Review Focus

1. **An order that only holds an Ink** (Speak): the character's name must not appear with nothing behind it → Task 3 `anOrderThatOnlySetsTheInk_isNotFramed`.
2. **An Ink before texts of separate Workflow II entries**, which are joined with a space: the new bubble must not start with one → Task 2 `aNewInk_dropsTheSeparatorAroundIt`.
3. **A file or save with a broken colour** (`red; background:url(x)`): the import is refused, the save loads with Default, and nothing reaches the CSS → Task 1 `parse_refusesEverythingElse`, Task 3 `restore_withABrokenColour_usesDefault`, Task 4 `ink_withABrokenColour_isRefused`.
4. **An editor whose valid colour is overtyped with nonsense:** it must not save the old colour silently → Task 4 `aWrongEntry_replacesNothingSilently`.
5. **A second game in the same view:** the last game's paper must be gone → Task 5 `aNewGameInTheSameView_startsWithoutPaper`.

## File Structure

| File | Responsibility |
|------|----------------|
| `main/model/GameColour.java` (new) | A valid colour: names, parsing, black-or-white choice, CSS class |
| `main/model/action/InkActionData.java`, `PaperActionData.java` (new) | The stored colour |
| `main/server/action/InkAction.java`, `PaperAction.java` (new) | Set the state; Ink also returns the marker |
| `main/server/engine/FontMarkup.java` | Font and ink markers |
| `main/server/engine/GameContext.java`, `GameStateSnapshotter.java`, `main/model/GameSnapshotData.java` | State and saving |
| `main/server/action/LoadGameAction.java`, `SpeakAction.java` | Marker on load; no empty reply |
| `main/view/adventure/RunColours.java` (new) | Turns colours into CSS for the run view |
| `main/view/adventure/AdventureRunView.java` | Uses the above |
| `main/view/command/action/AbstractColourActionEditor.java` + `InkActionEditor`, `PaperActionEditor` (new) | The Colour field, swatch and preview |

---

### Task 1: GameColour

**Files:** Create `main/model/GameColour.java`; test `test/model/GameColourTest.java`.

**Interfaces — produces:**
- `record GameColour(String hex) implements Serializable`; the constructor throws `IllegalArgumentException` unless `hex` matches `#[0-9A-F]{6}`
- `static final String DEFAULT = "DEFAULT"`; `static final GameColour BLACK, WHITE`
- `static List<GameColour> named()` in the order of the constraints
- `static Optional<GameColour> parse(String aText)`: a name or six hex digits, `#` optional, any case, trimmed; empty for everything else, also for `DEFAULT` and `null`
- `String label()`: `Red`, or `#1A2B3C` without a name
- `GameColour readableInk()`: black or white, whichever has the higher WCAG contrast ratio
- `String inkClass()`: `run-ink-ff0000`
- `static String describe(String aStored)`, for command lists: `?` for `null`, `DEFAULT`, `RED`, `#1A2B3C`

- [ ] **Step 1: Write the failing tests**

```java
parse_acceptsNamesAndHex:      "red", " Red ", "#ff0000", "FF0000" -> hex "#FF0000"
parse_refusesEverythingElse:   null, "", "DEFAULT", "#FFF", "#GG0000", "16711680", "red; background:url(x)" -> empty
label_isTheNameIfThereIsOne:   "#FF0000" -> "Red"; "#1A2B3C" -> "#1A2B3C"
readableInk:                   Black, Blue -> WHITE; Red, Magenta, Green, Cyan, Yellow, White -> BLACK
inkClass_isLowerCase:          "#FF0000" -> "run-ink-ff0000"
describe:                      null -> "?"; "DEFAULT" -> "DEFAULT"; "#FF0000" -> "RED"; "#1A2B3C" -> "#1A2B3C"
constructor_refusesAnInvalidHex: "red", "#ff0000" -> IllegalArgumentException
```

- [ ] **Step 2:** `mvn -q test -Dtest=GameColourTest` → fails to compile.
- [ ] **Step 3:** Implement `GameColour`.
- [ ] **Step 4:** Run again → PASS.
- [ ] **Step 5:** Commit `feat: add GameColour, the colours of a running game`.

### Task 2: Ink markers in FontMarkup

**Files:** Modify `main/server/engine/FontMarkup.java`; test `test/server/engine/FontMarkupTest.java`.

**Interfaces**
- Consumes: `GameColour`
- Produces:
  - `static String inkMarker(GameColour anInk)`: `U+E003 <#RRGGBB or DEFAULT> U+E001`; `null` is Default
  - `static List<Segment> split(String aText, GameColour aStartInk)`; `split(String)` stays and means a `null` start ink
  - `static GameColour inkAfter(String aText, GameColour aStartInk)`: the ink of the last marker, or the start ink
  - `record Segment(String text, AdventureFont font, GameColour ink)`, plus the constructor `(text, font)` with a `null` ink, so existing tests stay as they are
  - `strip` removes ink markers with their colour

Rules: a marker for the ink already in force is dropped without ending the segment. A changed ink ends the segment, and white space on both sides of the change goes. A marker with an unknown colour or without its end never throws and leaves no marker character behind; an unknown colour is Default.

- [ ] **Step 1: Write the failing tests** (`RED`, `BLUE` are `GameColour`s; `D` is `AdventureFont.DEFAULT`)

```java
aNewInk_startsASegment:            "a\n" + ink(RED) + "b"               -> (a,D,null)(b,D,RED)
theStartInk_countsUntilAMarker:    split("a", RED)                       -> (a,D,RED)
theSameInkAgain_startsNoSegment:   split("a\n" + ink(RED) + "b", RED)    -> ("a\nb",D,RED)
backToDefault:                     split(ink(null) + "a", RED)           -> (a,D,null)
fontAndInk_together:               ink(RED) + wrap("a", CINZEL) + "\nb"  -> (a,CINZEL,RED)(b,D,RED)
aNewInk_dropsTheSeparatorAroundIt: "a " + ink(RED) + " b"                -> (a,D,null)(b,D,RED)
aMarkerAlone_hasNoSegments:        ink(RED)                              -> empty; inkAfter -> RED
inkAfter_isTheLastMarker:          ink(RED) + "a" + ink(BLUE)            -> BLUE; inkAfter("a", RED) -> RED
strip_removesInkMarkers:           "a" + ink(RED) + "b"                  -> "ab"
aBrokenMarker_leavesNoTrace:       "a\uE003nonsense\uE001b", "a\uE003b"  -> no text contains U+E000..U+E003
```

- [ ] **Step 2:** `mvn -q test -Dtest=FontMarkupTest` → fails to compile.
- [ ] **Step 3:** Implement; extend the class comment with the ink marker.
- [ ] **Step 4:** Run again → PASS, all earlier tests of the class included and unchanged.
- [ ] **Step 5:** Commit `feat: carry ink changes inside a turn's text`.

### Task 3: The actions in the engine, saving and loading

**Files:**
- Create: `main/server/action/InkAction.java`, `PaperAction.java`
- Modify: `GameContext`, `GameSnapshotData`, `GameStateSnapshotter`, `LoadGameAction`, `SpeakAction`
- Test: create `test/server/action/InkActionTest.java`, `PaperActionTest.java`, `test/server/engine/InkGameLoopTest.java` (set up like `TurnsGameLoopTest`); extend `GameStateSnapshotterTest`, `SavedGamePersistenceTest`, `SaveLoadGameLoopTest`, `SpeakGameLoopTest`

**Interfaces**
- Consumes: `GameColour`, `FontMarkup.inkMarker`, `split`, `inkAfter`, `strip`
- Produces:
  - `InkAction(GameColour anInk, GameContext aContext)`, `PaperAction(GameColour aPaper, GameContext aContext)`; `null` is Default
  - `GameContext.getInk()/setInk(GameColour)`, `getPaper()/setPaper(GameColour)`, `null` at the start
  - `GameSnapshotData.ink`, `.paper`: nullable `String`, `#RRGGBB`

Both actions always succeed and, like `PictureModeAction`, are `isInformationalOnly()`. `InkAction` returns its marker and has `continuesLine() == true`; `PaperAction` returns no text. `restore()` uses `parse`, so a broken value is Default.

`LoadGameAction` puts `inkMarker(restored ink)` in front of its text only if the ink differs from the one before the load. `SpeakAction` adds a reply unframed when `FontMarkup.strip(reply)` is blank, in the quit branch too.

- [ ] **Step 1: Write the failing tests**

```java
// InkActionTest / PaperActionTest
execute_setsTheInk_andReturnsItsMarker;  execute_setsThePaper_withoutAnyText;  withNull_goesBackToDefault
// GameStateSnapshotterTest
restore_putsInkAndPaperBack;  restore_ofAnOlderSave_usesDefault (both null, colours set before)
restore_withABrokenColour_usesDefault
// SavedGamePersistenceTest: ink and paper round-trip; a document without the two fields loads with null
// InkGameLoopTest: the told text goes through split(text, null)
messageInkMessage_changesTheColourInBetween:      (before,null)(after,RED)
inkInWorkflowOne_coloursWhatFollowsTheDescription (through a Look)
inkInWorkflowTwo_andInASubWorkflow_coloursTheTextAfterIt
inkAlone_tellsNoVisibleText:                      split is empty, context.getInk() is RED
inkBeforeAFailingAction_isKeptInTheContext:       only the failure text, ink null in the text, RED in the context
// SaveLoadGameLoopTest
load_tellsItsTextInTheRestoredInk: save with RED, set BLUE, load 1 -> every segment of split(text, BLUE) is RED
load_withoutAColourChange_tellsTheSameTextAsBefore: no marker in the text
// SpeakGameLoopTest
anOrderThatOnlySetsTheInk_isNotFramed: strip(told) does not contain the character's name; context ink is RED
```

- [ ] **Step 2:** Run these classes → fail to compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run them again → PASS.
- [ ] **Step 5:** Commit `feat: let the engine change ink and paper`.

### Task 4: Stored actions and their editors

The registry tests want a mapping and an editor for every stored action, so these belong together.

**Files:**
- Create: `main/model/action/InkActionData.java`, `PaperActionData.java`, `main/view/command/action/AbstractColourActionEditor.java`, `InkActionEditor.java`, `PaperActionEditor.java`
- Modify: `main/server/mapping/MediaActionMappings.java`, `MediaActionEditors`, and the picker orders in the other `*ActionEditors` catalogues
- Test: create `InkActionEditorTest`, `PaperActionEditorTest`; extend `MediaActionMappingsTest`, `ActionEditorFactoryTest`, `ActionSelectorTest`, `PreconditionActionFormatterActionsTest`

**Interfaces**
- Consumes: `GameColour`, `InkAction`, `PaperAction`
- Produces: `InkActionData`, `PaperActionData` with `String colour`, aliases `action.Ink`, `action.Paper`; `InkActionEditor(InkActionData, AdventureData)`, `PaperActionEditor(PaperActionData, AdventureData)`; package-private `void enterColour(String aText)`, called by the combo box's custom-value listener and by the swatch

The mapping turns `null` and `DEFAULT` into Default and throws `ConfigurationException` for anything else `GameColour.parse` refuses.

The base class takes the data's getter and setter for the colour. It holds:
- a required `ComboBox<String>` **Colour** with `Default` and the eight names, custom values allowed; a colour without a name shows as its hex value
- an `Input` with `setType("color")`, titled `Choose a colour`; its change calls `enterColour`, and it follows the field
- a preview. Ink: the sample `You are in the great hall.` on white and on `#1A1A1A`. Paper: the same sample on the colour, in `readableInk()`. With Default the samples have no colour of their own.

Texts:
- Error: `Pick a colour or enter one like #1A2B3C`
- Picker descriptions: `Write everything from now on in this colour` and `Give the play area a background in this colour`
- Ink hint: `Players can switch between light and dark mode. Set Paper as well, so that your colour is always easy to read.`

Picker labels are `Ink` and `Paper`, usage labels `Ink Action` and `Paper Action`. The picker is alphabetical: Ink gets 20 (after Increment Variable), Paper 32 (after Overlay). So today's orders 20–30 go up by one and 31–46 by two. List form: `"INK " + GameColour.describe(d.getColour())`, and the same for `PAPER`.

- [ ] **Step 1: Write the failing tests** (the first six for both editors)

```java
withoutAColour_isInvalid:              validate() false, summary "(none)"
aSavedColour_isShown:                  "#FF0000" -> field "Red"; "#1A2B3C" -> field "#1A2B3C"; "DEFAULT" -> "Default"
choosingAName_storesTheHexValue:       "Red" -> "#FF0000"; "Default" -> "DEFAULT"
enteringHex_isNormalised:              enterColour("1a2b3c") -> "#1A2B3C", valid
aWrongEntry_replacesNothingSilently:   "#FF0000" stored, enterColour("rainbow") -> validate() false, error text shown
theSwatch_fillsTheField:               swatch value "#c84b31" -> stored "#C84B31", field "#C84B31"
theInkHint_isShown
// MediaActionMappingsTest (same three for paper)
ink_isMapped: "#FF0000" -> getInk().hex() "#FF0000";  ink_withoutAColour_isDefault: null and "DEFAULT" -> null
ink_withABrokenColour_isRefused: "red; x" -> ConfigurationException
// ActionSelectorTest: "Ink" after "Increment Variable", "Paper" after "Overlay"
// PreconditionActionFormatterActionsTest: "INK RED", "INK DEFAULT", "INK ?", "PAPER #1A2B3C"
```

- [ ] **Step 2:** Run them → fail to compile.
- [ ] **Step 3:** Implement. After a wrong entry the stored colour is `null`, so the dialog cannot save.
- [ ] **Step 4:** Run them, `ActionEditorRegistryTest`, `ActionMappingRegistryTest` and `TypeAliasTest` → PASS.
- [ ] **Step 5:** Commit `feat: add the Ink and Paper actions for authors`.

### Task 5: The play screen

**Files:** Create `main/view/adventure/RunColours.java`; modify `AdventureRunView.java`; test `AdventureRunViewTest.java`, new `test/view/adventure/RunColoursTest.java`.

**Interfaces**
- Consumes: `FontMarkup.split`, `inkAfter`, `inkMarker`, `GameContext.getInk/getPaper`, `GameColour.readableInk/inkClass`
- Produces: `RunColours(Component aPlaySection, Component aMessageList)` with
  - `Element styleElement()`: a `<style>` element that the view appends to itself
  - `void colour(MessageListItem anItem, GameColour anInk)`: adds the class and, once per ink, the rule `vaadin-message.run-ink-ff0000 { color: #FF0000; --lumo-body-text-color: #FF0000; }`; nothing for `null`
  - `void showPaper(GameColour aPaper)`: `background-color` on the play section and `--lumo-body-text-color` with `readableInk()` on the message list; `null` removes both

Changes to the view:
- `playSection` gets the id `play-section`.
- The ink in force is read from the context **before** a turn runs, for typed lines, clicks, timeouts and the opening room, and is the start ink for `split`.
- The echoed player line gets that ink.
- If `inkAfter(lines)` differs from the context's ink after the turn, its marker goes in front of the question. This covers the known limit of a failing action.
- `showPaper` is called wherever `refreshPictureDisplay` is.

- [ ] **Step 1: Write the failing tests**

```java
// AdventureRunViewTest; the mocked GameContext answers getInk/getPaper
anInkInsideATurn_startsANewMessage_withItsClass;  thePromptUsesTheInkInForce
thePlayersLine_usesTheInkBeforeTheTurn
aLostMarker_stillColoursThePrompt:                context ink RED, lines without a marker -> only the prompt is red
thePaper_isBehindPictureAndText:                  play-section background "#0000FF", with and without a picture
defaultInkOnPaper_isReadable:                     paper "#0000FF" -> message list "--lumo-body-text-color" "#FFFFFF"
aNewGameInTheSameView_startsWithoutPaper;         withoutColours_nothingChanges: no class, no style, one message
// RunColoursTest
theSameInkTwice_hasOneRule;  aSecondInk_keepsTheFirstRule
```

- [ ] **Step 2:** `mvn -q test -Dtest='AdventureRunViewTest,RunColoursTest'` → fails to compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run again → PASS, earlier tests unchanged.
- [ ] **Step 5:** Commit `feat: show ink and paper on the play screen`.

### Task 6: Documentation

- [ ] **Step 1:** `CHANGELOG.md`, `[Unreleased]`, new section `### Added` above `### Fixed`: one entry each for Ink and Paper, in the author's words.
- [ ] **Step 2:** Specs: `03-domain-model.md` (both data classes, snapshot fields, ink marker in "Message fonts at run time"), `04-runtime-engine.md` (action table, state, load, the known limit), `07-ui-and-navigation.md` (list forms, editors, run view).
- [ ] **Step 3:** Handbook: a row each in Appendix A; a passage in Chapter 12, "The play screen": Paper lies behind text and picture, Default ink on a paper is black or white, how to set colours for the opening room (Workflow I), and the known limit.
- [ ] **Step 4:** `AGENTS-engine.md`, "GameContext, Scope & Lifecycle": one line saying that an Ink travels as a marker in the text, so code that asks "did it say anything?" must use `FontMarkup.strip`.
- [ ] **Step 5:** Commit `docs: describe the Ink and Paper actions`.

### Task 7: Check the whole

- [ ] **Step 1:** Full suite. Expected: 0 failures, and the baseline plus exactly the tests added here.
- [ ] **Step 2:** Run the app on a throwaway database as in `AGENTS-verification.md`, never the dev database, and only if no other instance is running. Build a small adventure with Ink and Paper in the opening room, a message–Ink–message command, and one that goes back to Default.
- [ ] **Step 3:** Look at it in light and dark mode: with a narrow picture, a transparent one and none. Check that no message, hover effect or list background covers the paper, and that the swatch opens the chooser. Save, change colours, load.
- [ ] **Step 4:** Fix what this shows, each with a test where one is possible, and run the full suite again.
- [ ] **Step 5:** Stop the app by its own process id, and tell the owner what is left to try in Safari.

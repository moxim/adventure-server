package com.pdg.adventure.server.engine;


import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.Describable;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.PictureMode;
import com.pdg.adventure.model.PictureOverlayData;
import com.pdg.adventure.model.SoundInstruction;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.location.Location;

public class GameContext {

    // The picture grid is 20 x 20 (see PictureGrid.SIZE, in the view package, which the engine must not depend on:
    // keep the two in step).
    private static final int GRID_SIZE = 20;

    /**
     * The most times one PLAY action plays a sound in a row.
     */
    static final int MAX_SOUND_REPEATS = 99;

    private Workflow workflow;
    private Location currentLocation;
    private Item actor;
    private Item itemInTurn;
    private boolean runningDoAll;
    private boolean refusedInSubWorkflow;
    private Container pocket;
    private WorkflowData workflowData = new WorkflowData();
    // The console has no fonts: strip the markers a message with its own font carries (see FontMarkup).
    private static final Consumer<String> CONSOLE = line -> IO.println(FontMarkup.strip(line));

    private Consumer<String> outputSink = CONSOLE;
    private String currentPreposition = VocabularyData.EMPTY_STRING;
    private String currentAdverb = VocabularyData.EMPTY_STRING;
    private String currentNoun2 = VocabularyData.EMPTY_STRING;
    private String currentAdjective2 = VocabularyData.EMPTY_STRING;
    private String currentVerb = VocabularyData.EMPTY_STRING;
    private String currentNoun = VocabularyData.EMPTY_STRING;
    private String currentAdjective = VocabularyData.EMPTY_STRING;
    private List<GenericCommandDescription> quotedSentences = List.of();
    // The verb that listed the saved games, while the next line may answer with just a slot number
    private String slotVerb = VocabularyData.EMPTY_STRING;
    private String currentPictureId;
    private PictureMode pictureMode = PictureMode.DEFAULT;
    private ClickMode clickMode = ClickMode.OFF;
    private GameColour ink;
    private GameColour paper;
    // Pictures laid over areas of the picture on show, keyed by their area, oldest first.
    private final Map<OverlayArea, PictureOverlayData> overlays = new LinkedHashMap<>();
    // What PLAY actions asked of the browser since it was last told, oldest first (see drainSoundInstructions).
    private final List<SoundInstruction> soundInstructions = new ArrayList<>();
    // The grid cell of the click GameLoop is running Workflow II for; null outside such a run.
    private Integer clickedColumn;
    private Integer clickedRow;
    private boolean clickHandled;
    // Set while GameLoop runs Workflow II because the player did nothing in time.
    private boolean timeout;

    /** Who is playing which adventure, and the builder version the adventure carried; set when a run starts. */
    public record RunIdentity(String playerId, String adventureId, String adventureTitle, String builderVersion) {
    }

    private RunIdentity runIdentity;

    /** The cells an overlay covers: it starts at (column, row) and spans width by height cells. */
    private record OverlayArea(int column, int row, int width, int height) {
    }

    public void show(Describable aThing) {
        tell(aThing.getLongDescription());
    }

    public void tell(String aMessage) {
        outputSink.accept(aMessage);
    }

    /**
     * Redirects tell() output, e.g. so a browser Test session can capture gameplay text
     * instead of it going to the console. GameContext is scoped to the browser session, so callers
     * must install the sink immediately before driving the engine and clear it (pass null)
     * right after — never leave a non-default sink installed between calls.
     */
    public void setOutputSink(Consumer<String> aSink) {
        outputSink = aSink != null ? aSink : CONSOLE;
    }

    public void setCurrentLocation(Location aDestination) {
        currentLocation = aDestination;
    }

    public Location getCurrentLocation() {
        return currentLocation;
    }

    public void setPocket(Container aContainer) {
        pocket = aContainer;
    }

    public Container getPocket() {
        return pocket;
    }

    /** Who the actions act for while a character is carrying out an order; {@code null} means the player. */
    public void setActor(Item anActor) {
        actor = anActor;
    }

    public Item getActor() {
        return actor;
    }

    /**
     * While a command is repeated for several items, the one it is run for now: the typed words mean this very item,
     * not another of the same name. Null otherwise.
     */
    public Item getItemInTurn() {
        return itemInTurn;
    }

    /** @param anItem the item the typed words mean from now on; null for whichever items they name */
    public void setItemInTurn(Item anItem) {
        itemInTurn = anItem;
        refusedInSubWorkflow = false;
    }

    /**
     * Whether an action failed in a sub-workflow called since the item in turn was set. The call itself succeeds, so
     * its result does not tell.
     */
    public boolean isRefusedInSubWorkflow() {
        return refusedInSubWorkflow;
    }

    /** Whether a Do All action is repeating a command; a second one inside it does nothing. */
    public boolean isRunningDoAll() {
        return runningDoAll;
    }

    public void setRunningDoAll(boolean isRunning) {
        runningDoAll = isRunning;
    }

    /** See {@link Workflow#isMatchingWords}; without a workflow nothing runs every entry. */
    public boolean isMatchingWords() {
        return workflow == null || workflow.isMatchingWords();
    }

    /** What the actor carries things in: the pocket, or the character itself. Null if the actor holds nothing. */
    public Container getActorContainer() {
        if (actor == null) {
            return pocket;
        }
        return actor instanceof Container holder ? holder : null;
    }

    /** The container of the place the actor is in; null for an actor that is nowhere. */
    public Container getActorPlace() {
        if (actor == null) {
            return currentLocation.getItemContainer();
        }
        Container place = actor.getParentContainer();
        while (place != null) {
            if (place == pocket) {
                return currentLocation.getItemContainer(); // carried by the player
            }
            if (!(place instanceof Item holder) || holder.getParentContainer() == null) {
                return place;
            }
            place = holder.getParentContainer();
        }
        return null;
    }

    /**
     * Whether the player would notice a thing being added to or removed from the container, so that actions like
     * Create and Destroy show their message only to a player who is there to see it. That is the case for the player's
     * pocket (it is felt even in the dark) and for the item container of the current location, unless that is too dark
     * to see anything. What happens inside any other container, a chest in the room included, goes unnoticed.
     * <p>
     * The location and the pocket are looked at on every call: the player moves during a game.
     *
     * @param aContainer where a thing is added or removed; null (a thing without a container) is not noticed
     */
    public boolean playerNoticesChangeIn(Container aContainer) {
        if (aContainer == null) {
            return false;
        }
        if (aContainer.equals(pocket)) {
            return true;
        }
        return currentLocation != null && !currentLocation.isTooDarkToSee()
               && aContainer.equals(currentLocation.getItemContainer());
    }

    /**
     * The preposition word (e.g. "on", "off") parsed out of the sub-command currently being
     * dispatched, if any - set fresh by GameLoop before each sub-command so PrepositionCondition
     * can check against it. Never null; VocabularyData.EMPTY_STRING when the input had none.
     */
    public void setCurrentPreposition(String aPreposition) {
        currentPreposition = aPreposition == null ? VocabularyData.EMPTY_STRING : aPreposition;
    }

    public String getCurrentPreposition() {
        return currentPreposition;
    }

    /**
     * The adverb word (e.g. "slowly") parsed out of the sub-command currently being dispatched, if
     * any - set fresh by GameLoop before each sub-command so AdverbCondition can check against it.
     * Never null; VocabularyData.EMPTY_STRING when the input had none.
     */
    public void setCurrentAdverb(String anAdverb) {
        currentAdverb = anAdverb == null ? VocabularyData.EMPTY_STRING : anAdverb;
    }

    public String getCurrentAdverb() {
        return currentAdverb;
    }

    /**
     * The second noun (e.g. "machine" in "use spanner on ancient machine") parsed out of the
     * sub-command currently being dispatched, if any - set fresh by GameLoop before each
     * sub-command so Noun2Condition can check against it. Never null; VocabularyData.EMPTY_STRING
     * when the input had only one noun.
     */
    public void setCurrentNoun2(String aNoun2) {
        currentNoun2 = aNoun2 == null ? VocabularyData.EMPTY_STRING : aNoun2;
    }

    public String getCurrentNoun2() {
        return currentNoun2;
    }

    /**
     * The adjective (e.g. "ancient") describing the second noun of the sub-command currently
     * being dispatched, if any - set fresh by GameLoop before each sub-command so
     * Adjective2Condition can check against it. Never null; VocabularyData.EMPTY_STRING when the
     * input had no second adjective.
     */
    public void setCurrentAdjective2(String anAdjective2) {
        currentAdjective2 = anAdjective2 == null ? VocabularyData.EMPTY_STRING : anAdjective2;
    }

    public String getCurrentAdjective2() {
        return currentAdjective2;
    }

    /**
     * The verb of the sub-command currently being dispatched (the word the vocabulary resolves the typed one to) - set
     * fresh by GameLoop before each sub-command so an action can name it in a message ("Which suit should I take?").
     * Never null; VocabularyData.EMPTY_STRING when there is none.
     */
    public void setCurrentVerb(String aVerb) {
        currentVerb = aVerb == null ? VocabularyData.EMPTY_STRING : aVerb;
    }

    public String getCurrentVerb() {
        return currentVerb;
    }

    /** The player was asked for a saved game: the next line may be just its slot number, without the verb. */
    public void expectSlotNumber() {
        slotVerb = currentVerb;
    }

    /** The verb for a line that is just a slot number, empty if none is expected. Valid for one line, so it is gone now. */
    public String takeSlotVerb() {
        String result = slotVerb;
        slotVerb = VocabularyData.EMPTY_STRING;
        return result;
    }

    /**
     * The primary noun of the sub-command currently being dispatched - set fresh by GameLoop
     * before each sub-command so noun-driven actions (AutoTakeAction/AutoDropAction) can see what
     * the player typed. Never null; VocabularyData.EMPTY_STRING when the input had no noun.
     */
    public void setCurrentNoun(String aNoun) {
        currentNoun = aNoun == null ? VocabularyData.EMPTY_STRING : aNoun;
    }

    public String getCurrentNoun() {
        return currentNoun;
    }

    /** The adjective belonging to {@link #getCurrentNoun()}; EMPTY_STRING when none was typed. */
    public void setCurrentAdjective(String anAdjective) {
        currentAdjective = anAdjective == null ? VocabularyData.EMPTY_STRING : anAdjective;
    }

    public String getCurrentAdjective() {
        return currentAdjective;
    }

    /**
     * Starts a click: records the cell of the picture grid (column, row, counted from 0) and empties the typed
     * fields, so that what the player typed last cannot satisfy a condition during the click run. Ended by
     * {@link #endClick()}.
     */
    public void beginClick(int aColumn, int aRow) {
        clickedColumn = aColumn;
        clickedRow = aRow;
        clickHandled = false;
        clearTypedWords();
    }

    public void endClick() {
        clickedColumn = null;
        clickedRow = null;
        clickHandled = false;
    }

    /** Whether a click is being run and it is in this area, both corners included; false for a missing coordinate. */
    public boolean isClickWithin(Integer aFirstColumn, Integer aFirstRow, Integer aLastColumn, Integer aLastRow) {
        return isBetween(clickedColumn, aFirstColumn, aLastColumn) && isBetween(clickedRow, aFirstRow, aLastRow);
    }

    private static boolean isBetween(Integer aCell, Integer aFirst, Integer aLast) {
        return aCell != null && aFirst != null && aLast != null && aCell >= aFirst && aCell <= aLast;
    }

    /** Called when a command with a CLICKED condition for the click ran its actions: the click was understood. */
    public void markClickHandled() {
        clickHandled = true;
    }

    public boolean isClickHandled() {
        return clickHandled;
    }

    /**
     * Starts a timeout: the player did nothing in time. Empties the typed fields, as for a click, so that what the
     * player typed last cannot satisfy a condition during the run. Ended by {@link #endTimeout()}.
     */
    public void beginTimeout() {
        timeout = true;
        clearTypedWords();
    }

    public void endTimeout() {
        timeout = false;
    }

    /** Whether Workflow II is being run because of a timeout. */
    public boolean isTimeout() {
        return timeout;
    }

    /**
     * What the player said in quotation marks in the sub-command currently being dispatched, parsed into sentences of
     * their own - set fresh by GameLoop before each sub-command. Never null.
     */
    public void setQuotedSentences(List<GenericCommandDescription> someSentences) {
        quotedSentences = someSentences == null ? List.of() : someSentences;
    }

    public List<GenericCommandDescription> getQuotedSentences() {
        return quotedSentences;
    }

    private void clearTypedWords() {
        setQuotedSentences(null);
        setCurrentVerb(null);
        setCurrentAdjective(null);
        setCurrentNoun(null);
        setCurrentPreposition(null);
        setCurrentAdverb(null);
        setCurrentNoun2(null);
        setCurrentAdjective2(null);
    }

    /** Whether a location's picture is shown on arrival; DEFAULT until a PictureMode action says otherwise. */
    public PictureMode getPictureMode() {
        return pictureMode;
    }

    public void setPictureMode(PictureMode aPictureMode) {
        pictureMode = aPictureMode == null ? PictureMode.DEFAULT : aPictureMode;
    }

    /** Whether clicks on the picture are accepted; OFF until a ClickMode action says otherwise. */
    public ClickMode getClickMode() {
        return clickMode;
    }

    public void setClickMode(ClickMode aClickMode) {
        clickMode = aClickMode == null ? ClickMode.OFF : aClickMode;
    }

    /** The colour the game writes in; null (as at the start of a run) is the default ink. */
    public GameColour getInk() {
        return ink;
    }

    public void setInk(GameColour anInk) {
        ink = anInk;
    }

    /** The background of the play area; null (as at the start of a run) is the application's own. */
    public GameColour getPaper() {
        return paper;
    }

    public void setPaper(GameColour aPaper) {
        paper = aPaper;
    }

    /**
     * Shows another picture. The overlays belong to the picture on show, so they go when the picture changes; setting
     * the picture already on show (a Look, say) keeps them.
     */
    public void setCurrentPictureId(String aPictureId) {
        if (!Objects.equals(currentPictureId, aPictureId)) {
            clearOverlays();
        }
        currentPictureId = aPictureId;
    }

    /**
     * Lays a picture over an area of the picture on show: it starts at the column and row (each 0 to 19) and spans the
     * width and height in cells. An overlay already on exactly that area is replaced. Does nothing when no picture is
     * on show, the picture or a number is missing, the area has no width or height, or it reaches off the grid.
     * TODO: Review needed — only an overlay on exactly the same area is replaced; one that merely overlaps or covers an
     *  earlier overlay is drawn on top of it.
     */
    public void showOverlay(Integer aColumn, Integer aRow, Integer aWidth, Integer aHeight, String aPictureId) {
        if (currentPictureId == null || aPictureId == null || !isOnTheGrid(aColumn, aWidth)
            || !isOnTheGrid(aRow, aHeight)) {
            return;
        }
        OverlayArea area = new OverlayArea(aColumn, aRow, aWidth, aHeight);
        overlays.remove(area); // a replacement goes on top of the overlays stacked since
        overlays.put(area, new PictureOverlayData(aColumn, aRow, aWidth, aHeight, aPictureId));
    }

    /** Whether the cells from {@code aStart} on, {@code aLength} of them and at least one, are all on the grid. */
    private static boolean isOnTheGrid(Integer aStart, Integer aLength) {
        return aStart != null && aStart >= 0 && aStart < GRID_SIZE
               && aLength != null && aLength >= 1 && aLength <= GRID_SIZE - aStart;
    }

    /** The overlays on the picture on show, oldest first (the last is drawn on top). */
    public List<PictureOverlayData> getOverlays() {
        return new ArrayList<>(overlays.values());
    }

    public void clearOverlays() {
        overlays.clear();
    }

    /**
     * Queues a sound for the browser: play it {@code aTimes} times in a row, or stop every copy of it with 0. A blank
     * id or a count outside 0 to {@value #MAX_SOUND_REPEATS} (hand-edited or imported data) is ignored.
     */
    public void playSound(String aSoundId, int aTimes) {
        if (aSoundId == null || aSoundId.isBlank() || aTimes < 0 || aTimes > MAX_SOUND_REPEATS) {
            return;
        }
        soundInstructions.add(new SoundInstruction(aSoundId, aTimes));
    }

    /** The queued sound instructions, oldest first; the queue is empty afterwards. */
    public List<SoundInstruction> drainSoundInstructions() {
        List<SoundInstruction> drained = new ArrayList<>(soundInstructions);
        soundInstructions.clear();
        return drained;
    }

    public void clearSoundInstructions() {
        soundInstructions.clear();
    }

    public String getCurrentPictureId() {
        return currentPictureId;
    }

    public RunIdentity getRunIdentity() {
        return runIdentity;
    }

    public void setRunIdentity(RunIdentity aRunIdentity) {
        runIdentity = aRunIdentity;
    }

    public Workflow setUpWorkflows() {
        workflow = new Workflow();
        return workflow;
    }

    public void setWorkflowData(WorkflowData aWorkflowData) {
        workflowData = aWorkflowData;
    }

    public WorkflowData getWorkflowData() {
        return workflowData;
    }

    public Workflow getWorkflow() {
        return workflow;
    }

    public ExecutionResult runWorkflowTwo() {
        return workflow.runWorkflowTwo();
    }

    public ExecutionResult runWorkflowOne() {
        // Arriving and looking are the player's, even when a character's order brought them about.
        Item acting = actor;
        actor = null;
        try {
            return workflow.runWorkflowOne();
        } finally {
            actor = acting;
        }
    }

    public ExecutionResult respondTo(CommandDescription aCommand) {
        return workflow.respondTo(aCommand, itemInTurn != null);
    }

    /** Calls a sub-workflow with the words of the sub-command being dispatched (see {@link Workflow#call}). */
    public ExecutionResult callSubWorkflow(String anId) {
        ExecutionResult result = workflow.call(anId, new GenericCommandDescription(currentVerb, currentAdjective,
                                                                                   currentNoun), itemInTurn != null);
        refusedInSubWorkflow |= result.isActionFailed();
        return result;
    }

    /** See {@link Workflow#whileMatchingWords}; without a workflow there is nothing to tell, so it just runs. */
    public ExecutionResult whileMatchingWords(Supplier<ExecutionResult> aRun) {
        return workflow == null ? aRun.get() : workflow.whileMatchingWords(aRun);
    }
}

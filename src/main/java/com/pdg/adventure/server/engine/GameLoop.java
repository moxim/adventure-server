package com.pdg.adventure.server.engine;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.exception.QuitException;
import com.pdg.adventure.server.exception.UnresolvedReferenceException;
import com.pdg.adventure.server.parser.CommandSequence;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.storage.service.SavedGameService;
import com.pdg.adventure.server.support.VariableProvider;

public class GameLoop {
    public enum CommandOutcome { CONTINUE, QUIT, ERROR }

    private final Parser parser;
    private final GameContext gameContext;
    private final VariableProvider variableProvider;
    private final CommandDispatcher dispatcher;

    /** For a loop whose turn count nobody reads: it counts into a provider of its own. */
    public GameLoop(Parser aParser, GameContext aGameContext) {
        this(aParser, aGameContext, new VariableProvider());
    }

    /** @param aVariableProvider the one the game's actions and conditions read; the loop counts TURNS in it */
    public GameLoop(Parser aParser, GameContext aGameContext, VariableProvider aVariableProvider) {
        parser = aParser;
        gameContext = aGameContext;
        variableProvider = aVariableProvider;
        dispatcher = new CommandDispatcher(gameContext);
    }

    /**
     * Runs one already-obtained line of input through the engine: parses it into a sequence of
     * sub-commands and, for each in turn, dispatches the sub-command and then runs the author's
     * Workflow II (gameContext.runWorkflowTwo()) against the state that command left behind
     * - stopping at the first sub-command that fails. Workflow II runs after dispatch, not before,
     * so a location-gated entry (e.g. PlayerAtCondition) evaluates the location as it stands
     * after that turn's dispatch attempt, not before it. Workflow II runs once per sub-command
     * attempted regardless of whether that sub-command succeeded or failed, matching the
     * original per-turn cadence. This is the only entry point; the former run(BufferedReader)
     * console loop was removed with the CLI runner, and runWorkflowTwo() is now called here
     * rather than by the caller.
     */
    public CommandOutcome processCommand(String anInput) {
        try {
            String slotVerb = gameContext.takeSlotVerb();
            CommandSequence sequence = parser.handle(anInput);
            for (GenericCommandDescription typed : sequence.commands()) {
                GenericCommandDescription command = isJustASlotNumber(typed)
                        ? new GenericCommandDescription(slotVerb, typed.getNoun()) : typed;
                // Set fresh per sub-command, unconditionally, before dispatch AND before the
                // runWorkflowTwo() call below (which runs even when this sub-command fails) - the
                // same location-staleness trap documented on CommandDispatcher: a stale
                // preposition/adverb left over from an earlier sub-command (or turn) must never
                // leak into a PrepositionCondition/AdverbCondition check for this one.
                gameContext.setCurrentPreposition(command.getPreposition());
                gameContext.setCurrentAdverb(command.getAdverb());
                gameContext.setCurrentVerb(command.getVerb());
                gameContext.setCurrentNoun(command.getNoun());
                gameContext.setCurrentAdjective(command.getAdjective());
                gameContext.setCurrentNoun2(command.getNoun2());
                gameContext.setCurrentAdjective2(command.getAdjective2());
                gameContext.setQuotedSentences(command.getQuoted());
                boolean succeeded = runOneCommandSucceeded(command);
                ExecutionResult workflowTwoResult = gameContext.runWorkflowTwo();
                String workflowTwoMessage = workflowTwoResult.getResultMessage();
                gameContext.tell(workflowTwoMessage);
                if (!succeeded) {
                    break; // stop the sequence at the first sub-command that failed
                }
            }
            return CommandOutcome.CONTINUE;
        } catch (QuitException anException) {
            return quit(anException);
        } catch (UnresolvedReferenceException anException) {
            gameContext.tell(anException.getMessage());
            return CommandOutcome.CONTINUE;
        }
    }

    /**
     * Runs a click on the picture, the cell given as column and row of the picture grid (counted from 0): only the
     * Workflow II runs, with the click recorded in the game context for a CLICKED condition to read; nothing is
     * dispatched. The click is a hit when a command with a CLICKED condition applied (see
     * {@link GameContext#isClickHandled()}). Otherwise it was not understood and SM6 is told first, followed by
     * the messages of whatever other entries ran, as after typed input. Hit or miss, every click counts as a turn
     * (TURNS goes up before Workflow II runs), as every typed phrase with a verb does. The click is cleared
     * when the run ends, whatever happens.
     */
    public CommandOutcome processClick(int aColumn, int aRow) {
        gameContext.beginClick(aColumn, aRow);
        try {
            // Like a typed phrase with a verb, every click is a turn, counted before Workflow II runs so that a Turns
            // action and TURNS conditions see it - whether or not an entry answers it.
            variableProvider.increment(VariableProvider.TURNS_VARIABLE_NAME);
            String workflowTwoMessage = gameContext.runWorkflowTwo().getResultMessage();
            if (!gameContext.isClickHandled()) {
                gameContext.tell(SystemMessageKey.SM6.defaultText());
            }
            gameContext.tell(workflowTwoMessage);
            return CommandOutcome.CONTINUE;
        } catch (QuitException anException) {
            return quit(anException);
        } finally {
            gameContext.endClick();
        }
    }

    /**
     * Runs the turn the game takes by itself when the player did nothing in time: SM35 ("Time passes...") is told and
     * only Workflow II runs, with the timeout recorded in the game context for a TIMEOUT condition to read;
     * nothing is dispatched. Like a click, and unlike in PAW, it counts as a turn (TURNS goes up before Workflow II
     * runs). The timeout is over when the run ends, whatever happens.
     */
    public CommandOutcome processTimeout() {
        gameContext.beginTimeout();
        try {
            variableProvider.increment(VariableProvider.TURNS_VARIABLE_NAME);
            gameContext.tell(SystemMessageKey.SM35.defaultText());
            gameContext.tell(gameContext.runWorkflowTwo().getResultMessage());
            return CommandOutcome.CONTINUE;
        } catch (QuitException anException) {
            return quit(anException);
        } finally {
            gameContext.endTimeout();
        }
    }

    /** Whether the phrase can answer the list of saved games; without such a list its verb stays empty. */
    private static boolean isJustASlotNumber(GenericCommandDescription aCommand) {
        return aCommand.getVerb().isEmpty() && SavedGameService.parseSlot(aCommand.getNoun()).isPresent();
    }

    /** Tells what the turn had said before it quit, then the farewell. */
    private CommandOutcome quit(QuitException aQuit) {
        if (!aQuit.getTextSoFar().isBlank()) {
            gameContext.tell(aQuit.getTextSoFar());
        }
        gameContext.tell(aQuit.getMessage());
        return CommandOutcome.QUIT;
    }

    /**
     * Runs one already-parsed sub-command of a (possibly conjunction-joined) turn through the {@link
     * CommandDispatcher}, which reads the current location and pocket anew each time, and tells the result.
     *
     * @return true if this sub-command succeeded and the sequence should continue; false if it
     * failed (or couldn't be understood) and the remaining sub-commands must not be attempted.
     */
    private boolean runOneCommandSucceeded(GenericCommandDescription command) {
        // Continue if the user provided nothing that we understand. A command needs at
        // least a verb to be actionable - e.g. a bare noun like "suit" with no verb - so
        // that alone is unparseable, not merely a command with no matching handler.
        if (VocabularyData.EMPTY_STRING.equals(command.getVerb())) {
            gameContext.tell(SystemMessageKey.SM6.defaultText());
            return false;
        }

        // A turn is a valid phrase, as in PAW (its flags 31/32 count the phrases the parser extracted): counted
        // before dispatch so the TURNS action and Workflow II see this phrase too, and not for input that was
        // not understood (the SM6 case above).
        variableProvider.increment(VariableProvider.TURNS_VARIABLE_NAME);

        ExecutionResult result = dispatcher.dispatch(command);
        gameContext.tell(result.getResultMessage());
        return result.isSuccess();
    }
}

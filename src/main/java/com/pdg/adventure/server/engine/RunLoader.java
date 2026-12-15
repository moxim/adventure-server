package com.pdg.adventure.server.engine;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.SavedGameData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.Adventure;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.mapper.AdventureMapper;
import com.pdg.adventure.server.mapper.WorkflowMapper;
import com.pdg.adventure.server.storage.message.MessagesHolder;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/**
 * Builds the {@link RunContext} of one run from stored adventure data: a fresh world, game context, vocabulary,
 * variables and messages each time, so two runs never share state. Everything is done with the adventure's
 * system-message overrides bound, so whatever reads a system message while loading sees the adventure's wording.
 */
@Slf4j
@Component
public class RunLoader {

    private static final List<String> COUNTERS = List.of(VariableProvider.TURNS_VARIABLE_NAME,
                                                         VariableProvider.PROMPT_VARIABLE_NAME,
                                                         VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME,
                                                         VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME);

    private final AdventureMapper adventureMapper;
    private final WorkflowMapper workflowMapper;

    public RunLoader(AdventureMapper anAdventureMapper, WorkflowMapper aWorkflowMapper) {
        adventureMapper = anAdventureMapper;
        workflowMapper = aWorkflowMapper;
    }

    /** @throws AdventureNotRunnableException if the adventure has no location to start in */
    public RunContext load(AdventureData anAdventureData, GameContext.RunIdentity aRunIdentity,
                           Map<String, String> someOverrides) {
        if (anAdventureData.getLocationData().isEmpty()) {
            log.error("The adventure '{}' has no locations defined. Please add locations and try again.",
                      anAdventureData.getTitle());
            throw new AdventureNotRunnableException(anAdventureData.getId());
        }
        try (SystemMessageKey.Binding ignored = SystemMessageKey.bindOverrides(someOverrides)) {
            MessagesHolder messages = new MessagesHolder();
            for (MessageData messageData : anAdventureData.getMessages().values()) {
                messages.addMessage(messageData.getId(), messageData.getText(), messageData.getFont());
            }
            GameContext game = new GameContext();
            RunContext run = new RunContext(new World(new HashMap<>(), new HashMap<>(), new HashMap<>()), game,
                                            new Vocabulary(), new VariableProvider(), messages, someOverrides);

            Adventure adventure = adventureMapper.mapToBO(anAdventureData, run);
            List<Location> locations = adventure.getLocations();
            Location startLocation = run.world().location(adventure.getCurrentLocationId());
            if (startLocation == null) {
                log.error("Warning: Could not find location with ID: '{}'", adventure.getCurrentLocationId());
                log.error("Available location IDs: {}", run.world().locations().keySet());
                startLocation = locations.getFirst();
                log.error("Using fallback location: {}", startLocation.getId());
            }
            game.setCurrentLocation(startLocation);
            game.setPocket(adventure.getPocket());
            // Every location shares the same pocket instance, so a carried light source (a lit torch, say) counts
            // toward whichever location the player is currently in.
            locations.forEach(location -> location.setCarriedItems(adventure.getPocket()));
            game.setWorkflowData(anAdventureData.getWorkflowData());

            // Every run starts at turn 0, leaves the question that asks for input to chance until the adventure
            // steers it, and does not move on by itself until a Time action says so.
            // TODO: Review needed — like TURNS, an authored variable of one of these names is overwritten here.
            COUNTERS.forEach(name -> run.variables().set(name, 0));
            game.setRunIdentity(aRunIdentity);

            registerBaseWords(run.vocabulary());
            Workflow workflow = game.setUpWorkflows();
            workflowMapper.populate(game.getWorkflowData(), workflow, run);
            return run;
        }
    }

    // The parser drops unknown words, so the slot numbers of SAVE/LOAD must be words.
    private static void registerBaseWords(Vocabulary aVocabulary) {
        for (int slot = 1; slot <= SavedGameData.SAVED_GAME_SLOTS; slot++) {
            String digit = Integer.toString(slot);
            if (aVocabulary.findWord(digit).isEmpty()) {
                aVocabulary.createNewWord(digit, Word.Type.NOUN);
            }
        }
    }
}

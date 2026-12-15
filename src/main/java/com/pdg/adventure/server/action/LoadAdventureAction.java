package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;

import java.util.Optional;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.server.Adventure;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.exception.ReloadAdventureException;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.mapper.AdventureMapper;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.service.AdventureService;

@Slf4j
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LoadAdventureAction extends AbstractAction {

    private final transient AdventureService adventureService;
    private final transient AdventureMapper adventureMapper;
    private final transient AdventureConfig adventureConfig;
    private final transient GameContext gameContext;

    @Setter
    private String adventureId;

    public LoadAdventureAction(AdventureService anAdventureService, AdventureMapper anAdventureMapper,
                               @Lazy AdventureConfig anAdventureConfig,
                               GameContext aGameContext) {
        adventureService = anAdventureService;
        adventureMapper = anAdventureMapper;
        adventureConfig = anAdventureConfig;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult execute() {
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.SUCCESS);
        loadAdventure(adventureId);
        return result;
    }

    public void loadAdventure(final String anAdventureId) {
        if (anAdventureId == null || anAdventureId.isBlank()) {
            listAdventures();
            return;
        }
        final Optional<AdventureData> loadedAdventure = adventureService.findAdventureById(anAdventureId);
        if (loadedAdventure.isEmpty()) {
            listAdventures();
            return;
        }
        AdventureData adventureData = loadedAdventure.get();
        log.info("Loaded adventure: {}", adventureData.getTitle());

        if (adventureData.getLocationData().isEmpty()) {
            log.error("The adventure '{}' has no locations defined. Please add locations and try again.",
                      adventureData.getTitle());
            return;
        }

        adventureConfig.allMessages().clear();
        for (MessageData messageData : adventureData.getMessages().values()) {
            adventureConfig.allMessages().addMessage(messageData.getId(), messageData.getText(), messageData.getFont());
        }


        // Reset all registries before mapping. Mapping registers the new adventure's locations,
        // containers and items as it goes; anything left over from a previously loaded adventure
        // would let references resolve against stale objects.
        adventureConfig.allLocations().clear();
        adventureConfig.allItems().clear();
        adventureConfig.allContainers().clear();

        Adventure savedAdventure = adventureMapper.mapToBO(adventureData, adventureConfig.currentRun(gameContext));

        final var adventureLocations = savedAdventure.getLocations();

        String startLocationId = savedAdventure.getCurrentLocationId();
        Location startLocation = adventureConfig.allLocations().get(startLocationId);

        if (startLocation == null) {
            log.error("Warning: Could not find location with ID: '{}'", startLocationId);
            log.error("Available location IDs: {}", adventureConfig.allLocations().keySet());
            // Fallback to first available location
            startLocation = adventureLocations.getFirst();
            log.error("Using fallback location: {}", startLocation.getId());
        }

        gameContext.setCurrentLocation(startLocation);

        gameContext.setPocket(savedAdventure.getPocket());
        // Every location shares the same pocket instance, so a carried light source (a lit
        // torch, say) counts toward whichever location the player is currently in.
        adventureLocations.forEach(location -> location.setCarriedItems(savedAdventure.getPocket()));

        gameContext.setWorkflowData(adventureData.getWorkflowData());

        throw new ReloadAdventureException("Adventure reloaded, restarting game...");
    }

    private void listAdventures() {
        adventureService.getAdventures().forEach(
                adventure -> log.info("Available adventure - ID: {}, Title: {}", adventure.getId(),
                                      adventure.getTitle()));
    }
}

package com.pdg.adventure.server.mapping;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.pdg.adventure.server.mapping.ActionMapping.map;

import com.pdg.adventure.model.action.BreakActionData;
import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.model.action.ExitActionData;
import com.pdg.adventure.model.action.LoadGameActionData;
import com.pdg.adventure.model.action.LookActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.action.QuitActionData;
import com.pdg.adventure.model.action.SaveGameActionData;
import com.pdg.adventure.model.action.SpeakActionData;
import com.pdg.adventure.model.action.TimeActionData;
import com.pdg.adventure.server.action.BreakAction;
import com.pdg.adventure.server.action.CallAction;
import com.pdg.adventure.server.action.ExitAction;
import com.pdg.adventure.server.action.LoadGameAction;
import com.pdg.adventure.server.action.LookAction;
import com.pdg.adventure.server.action.MovePlayerAction;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.action.SaveGameAction;
import com.pdg.adventure.server.action.SpeakAction;
import com.pdg.adventure.server.action.TimeAction;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.storage.service.SavedGameService;

/** Mappings of the actions that move the player, steer the run or the turn, save and load. */
@Component
public class FlowActionMappings implements ActionMappingCatalogue {

    private final GameStateSnapshotter snapshotter;
    private final SavedGameService savedGameService;

    public FlowActionMappings(@Lazy GameStateSnapshotter aSnapshotter, SavedGameService aSavedGameService) {
        snapshotter = aSnapshotter;
        savedGameService = aSavedGameService;
    }

    @Override
    public List<ActionMapping<?>> mappings() {
        return List.of(
                map(MovePlayerActionData.class, (d, run) -> new MovePlayerAction(run.world().location(d.getLocationId()),
                                                                                  run.game(), run.variables())),
                map(LookActionData.class, (d, run) -> new LookAction(run.game())),
                map(QuitActionData.class, (d, run) -> new QuitAction()),
                map(BreakActionData.class, (d, run) -> new BreakAction()),
                map(ExitActionData.class, (d, run) -> new ExitAction()),
                map(CallActionData.class, (d, run) -> new CallAction(d.getSubWorkflowId(), run.game())),
                map(SaveGameActionData.class, (d, run) -> new SaveGameAction(run.game(), snapshotter,
                                                                             savedGameService)),
                map(LoadGameActionData.class, (d, run) -> new LoadGameAction(run.game(), snapshotter,
                                                                             savedGameService)),
                map(SpeakActionData.class, (d, run) -> new SpeakAction(run.game(), run.world().items())),
                map(TimeActionData.class, (d, run) -> new TimeAction(d.getSeconds(), d.isOnlyWhileNothingTyped(),
                                                                     run.variables())));
    }
}

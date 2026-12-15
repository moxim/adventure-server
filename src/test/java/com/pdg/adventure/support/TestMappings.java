package com.pdg.adventure.support;

import java.util.List;

import static org.mockito.Mockito.mock;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.basic.BasicData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.FlowActionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.mapping.MediaActionMappings;
import com.pdg.adventure.server.mapping.VariableActionMappings;
import com.pdg.adventure.server.storage.service.SavedGameService;

/** Maps single actions and conditions in tests, through registries holding every catalogue. */
public final class TestMappings {

    private TestMappings() {
    }

    public static ActionMappingRegistry actions() {
        return actions(mock(GameStateSnapshotter.class), mock(SavedGameService.class));
    }

    public static ActionMappingRegistry actions(GameStateSnapshotter aSnapshotter, SavedGameService aSavedGames) {
        return new ActionMappingRegistry(List.of(new ItemActionMappings(), new VariableActionMappings(),
                                                 new MediaActionMappings(),
                                                 new FlowActionMappings(aSnapshotter, aSavedGames)));
    }

    public static ConditionMappingRegistry conditions() {
        return new ConditionMappingRegistry(List.of(new ConditionMappings()));
    }

    public static Action action(ActionData aData, RunContext aRun) {
        return actions().toAction(aData, aRun);
    }

    public static PreCondition condition(PreConditionData aData, RunContext aRun) {
        return conditions().toCondition(aData, aRun);
    }

    /** The mapped action or condition, typed as the caller needs it. */
    @SuppressWarnings("unchecked")
    public static <T> T map(BasicData aData, RunContext aRun) {
        return aData instanceof ActionData action ? (T) action(action, aRun)
                                                  : (T) condition((PreConditionData) aData, aRun);
    }
}

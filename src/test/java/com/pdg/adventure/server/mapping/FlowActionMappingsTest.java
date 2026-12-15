package com.pdg.adventure.server.mapping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.BreakActionData;
import com.pdg.adventure.model.action.QuitActionData;
import com.pdg.adventure.model.action.TimeActionData;
import com.pdg.adventure.server.action.BreakAction;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.action.TimeAction;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.storage.service.SavedGameService;
import com.pdg.adventure.support.TestRuns;

/** The mappings of {@link FlowActionMappings}; carries over the assertions of the former per-type mapper tests. */
class FlowActionMappingsTest {

    private final ActionMappingRegistry registry = new ActionMappingRegistry(List.of(
            new FlowActionMappings(mock(GameStateSnapshotter.class), mock(SavedGameService.class))));
    private final RunContext run = TestRuns.empty();

    private Action map(ActionData aData) {
        return registry.toAction(aData, run);
    }

    @Test
    void break_returnsABreakAction() {
        assertThat(map(new BreakActionData())).isInstanceOf(BreakAction.class);
    }

    @Test
    void quit_returnsAQuitAction() {
        assertThat(map(new QuitActionData())).isInstanceOf(QuitAction.class);
    }

    @Test
    void time_mapsBothFields() {
        TimeActionData data = new TimeActionData();
        data.setSeconds(10);
        data.setOnlyWhileNothingTyped(true);

        TimeAction action = (TimeAction) map(data);

        assertThat(action.getSeconds()).isEqualTo(10);
        assertThat(action.isOnlyWhileNothingTyped()).isTrue();
    }
}

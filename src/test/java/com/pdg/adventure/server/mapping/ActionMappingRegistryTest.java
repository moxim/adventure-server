package com.pdg.adventure.server.mapping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.model.TypeAliasTest;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.QuitActionData;
import com.pdg.adventure.server.action.IdedAction;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.storage.service.SavedGameService;
import com.pdg.adventure.support.TestRuns;

class ActionMappingRegistryTest {

    static ActionMappingRegistry allMappings() {
        return new ActionMappingRegistry(List.of(
                new ItemActionMappings(), new VariableActionMappings(), new MediaActionMappings(),
                new FlowActionMappings(mock(GameStateSnapshotter.class), mock(SavedGameService.class))));
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyActionTypeHasAMapping() {
        ActionMappingRegistry registry = allMappings();

        for (Class<?> type : TypeAliasTest.concreteSubclassesOf(ActionData.class, "com.pdg.adventure.model.action")) {
            assertThat(registry.forType((Class<? extends ActionData>) type)).as(type.getSimpleName()).isPresent();
        }
    }

    @Test
    void setsTheIdFromTheData() {
        QuitActionData data = new QuitActionData();
        data.setId("q1");

        var action = allMappings().toAction(data, TestRuns.empty());

        assertThat(action).isInstanceOf(QuitAction.class);
        assertThat(((IdedAction) action).getId()).isEqualTo("q1");
    }

    @Test
    void anUnknownTypeIsRefused() {
        ActionData unknown = new ActionData() {};

        assertThatThrownBy(() -> allMappings().toAction(unknown, TestRuns.empty()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("No mapping for action type: ");
    }

    @Test
    void aDuplicateTypeIsRefused() {
        ActionMappingCatalogue quitOnly = () -> List.of(
                ActionMapping.map(QuitActionData.class, (d, run) -> new QuitAction()));

        assertThatThrownBy(() -> new ActionMappingRegistry(List.of(quitOnly, quitOnly)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("QuitActionData");
    }
}

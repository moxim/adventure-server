package com.pdg.adventure.view.command.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.TypeAliasTest;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** Every action type has exactly one editor entry, and each entry builds an editor for its own type. */
class ActionEditorRegistryTest {

    @Test
    @SuppressWarnings("unchecked")
    void everyActionTypeHasAnEntry() {
        assertThat(TypeAliasTest.concreteSubclassesOf(ActionData.class, "com.pdg.adventure.model.action"))
                .isNotEmpty()
                .allSatisfy(type -> assertThat(ActionEditorRegistry.find((Class<? extends ActionData>) type))
                        .as(type.getSimpleName()).isPresent());
    }

    @Test
    void entriesCreateAnEditorForTheirType() {
        AdventureData adventure = TestSupporter.createSampleAdventure("Registry");

        assertThat(ActionEditorRegistry.all()).hasSize(50).allSatisfy(entry -> {
            ActionEditorComponent<?> editor = entry.editor().apply(entry.newData().get(), adventure);
            assertThat(editor).as(entry.label()).isNotNull();
            assertThat(editor.getActionData()).isInstanceOf(entry.dataType());
        });
    }

    @Test
    void unknownTypeHasNoEntry() {
        ActionData unknown = new ActionData() {
        };

        assertThat(ActionEditorRegistry.find(unknown.getClass())).isEmpty();
    }
}

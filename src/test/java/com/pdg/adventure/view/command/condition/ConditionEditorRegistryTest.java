package com.pdg.adventure.view.command.condition;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.TypeAliasTest;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.command.NameResolver;

/** Every condition type but Not has one editor entry; Not is a wrapper the registry formats itself. */
class ConditionEditorRegistryTest {

    @Test
    @SuppressWarnings("unchecked")
    void everyConditionTypeButNotHasAnEntry() {
        assertThat(TypeAliasTest.concreteSubclassesOf(PreConditionData.class, "com.pdg.adventure.model.condition"))
                .isNotEmpty()
                .allSatisfy(type -> {
                    var found = ConditionEditorRegistry.find((Class<? extends PreConditionData>) type);
                    if (type == NotConditionData.class) {
                        assertThat(found).isEmpty();
                    } else {
                        assertThat(found).as(type.getSimpleName()).isPresent();
                    }
                });
    }

    @Test
    void entriesCreateAnEditorForTheirType() {
        AdventureData adventure = TestSupporter.createSampleAdventure("Registry");

        assertThat(ConditionEditorRegistry.all()).hasSize(16).allSatisfy(entry -> {
            ConditionEditorComponent<?> editor = create(entry, adventure);
            assertThat(editor).as(entry.label()).isNotNull();
        });
    }

    private static <D extends PreConditionData> ConditionEditorComponent<?> create(ConditionEditorEntry<D> anEntry,
                                                                                   AdventureData anAdventure) {
        return anEntry.editor().apply(anEntry.newData().get(), anAdventure);
    }

    @Test
    void clickedAndTimeoutAreOnlyForWorkflowTwo() {
        assertThat(ConditionEditorRegistry.available(true)).hasSize(16);
        assertThat(ConditionEditorRegistry.available(false)).hasSize(14)
                .noneMatch(ConditionEditorEntry::workflowTwoOnly);
    }

    @Test
    void notFormatsAsNotFollowedByTheWrappedCondition() {
        NameResolver names = new NameResolver(new AdventureData());
        CarriedConditionData carried = new CarriedConditionData();
        carried.setTypedItem(true);
        NotConditionData not = new NotConditionData();
        not.setPreCondition(carried);

        assertThat(ConditionEditorRegistry.format(not, names)).isEqualTo("NOT_CARRIED ~");
        assertThat(ConditionEditorRegistry.format(new NotConditionData(), names)).isEqualTo("NOT_?");
        assertThat(ConditionEditorRegistry.format(null, names)).isEqualTo("?");
    }
}

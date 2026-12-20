package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.select.Select;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.ThingData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.model.action.DoAllScope;

class DoAllActionEditorTest {

    private final AdventureData adventure = new AdventureData();
    private final DoAllActionData data = new DoAllActionData();
    private ItemContainerData pocket;
    private LocationData forest;
    private ItemContainerData chest;

    @BeforeEach
    void setUp() {
        pocket = new ItemContainerData("player-pocket");
        adventure.setPlayerPocket(pocket);
        forest = new LocationData();
        forest.setId("forest");
        forest.setItemContainerData(new ItemContainerData("forest"));
        chest = new ItemContainerData("chest");
        forest.getItemContainerData().getItems().add(chest);
        adventure.setLocationData(new HashMap<>());
        adventure.getLocationData().put(forest.getId(), forest);
    }

    @Test
    void offersTheFiveChoices_firstOneSelected() {
        Select<DoAllScope> choice = choiceOf(editor());

        assertThat(choice.getListDataView().getItems().map(choice.getItemLabelGenerator()::apply)).containsExactly(
                "Things here that can be picked up", "Carried things that can be dropped",
                "Carried things that can be worn", "Worn things",
                "Things in a certain place that can be picked up");
        assertThat(choice.getValue()).isEqualTo(DoAllScope.HERE);
    }

    @Test
    void thePlace_isAskedForOnlyWhenNeeded() {
        DoAllActionEditor editor = editor();
        for (DoAllScope scope : List.of(DoAllScope.HERE, DoAllScope.DROPPABLE, DoAllScope.WEARABLE, DoAllScope.WORN)) {
            choiceOf(editor).setValue(scope);
            assertThat(placeOf(editor).isVisible()).as(scope.name()).isFalse();
            assertThat(editor.validate()).as(scope.name()).isTrue();
            assertThat(data.getScope()).isEqualTo(scope);
        }

        choiceOf(editor).setValue(DoAllScope.INSIDE);

        assertThat(placeOf(editor).isVisible()).isTrue();
        assertThat(editor.validate()).isFalse();
        assertThat(placeOf(editor).isInvalid()).isTrue();

        placeOf(editor).setValue(chest);

        assertThat(editor.validate()).isTrue();
        assertThat(data.getContainerId()).isEqualTo(chest.getId());
    }

    @Test
    void offersTheSamePlacesAsCreate() {
        ComboBox<ThingData> place = placeOf(editor());

        assertThat(place.getListDataView().getItems()).containsExactly(pocket, forest, chest);
        assertThat(place.getItemLabelGenerator().apply(pocket)).isEqualTo("your pocket");
    }

    @Test
    void leavingTheLastChoice_forgetsThePlace() {
        DoAllActionEditor editor = editor();
        choiceOf(editor).setValue(DoAllScope.INSIDE);
        placeOf(editor).setValue(forest);

        choiceOf(editor).setValue(DoAllScope.WORN);

        assertThat(data.getContainerId()).isNull();
    }

    @Test
    void aStoredAction_isShown() {
        data.setScope(DoAllScope.INSIDE);
        data.setContainerId("forest");

        DoAllActionEditor editor = editor();

        assertThat(choiceOf(editor).getValue()).isEqualTo(DoAllScope.INSIDE);
        assertThat(placeOf(editor).isVisible()).isTrue();
        assertThat(placeOf(editor).getValue()).isEqualTo(forest);
        assertThat(editor.getActionSummary()).startsWith("Things in");
    }

    private DoAllActionEditor editor() {
        DoAllActionEditor editor = new DoAllActionEditor(data, adventure);
        editor.initialize();
        return editor;
    }

    @SuppressWarnings("unchecked")
    private static Select<DoAllScope> choiceOf(DoAllActionEditor anEditor) {
        return (Select<DoAllScope>) anEditor.getChildren().filter(Select.class::isInstance).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<ThingData> placeOf(DoAllActionEditor anEditor) {
        return (ComboBox<ThingData>) anEditor.getChildren().filter(ComboBox.class::isInstance).findFirst()
                                             .orElseThrow();
    }
}

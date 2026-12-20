package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.ThingData;
import com.pdg.adventure.model.action.AutoTake2ActionData;

class AutoTake2ActionEditorTest {

    private final AdventureData adventure = new AdventureData();
    private final AutoTake2ActionData data = new AutoTake2ActionData();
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
    void offersTheSamePlacesAsCreate() {
        ComboBox<ThingData> place = placeOf(editor());

        assertThat(place.getListDataView().getItems()).containsExactly(pocket, forest, chest);
        assertThat(place.getItemLabelGenerator().apply(pocket)).isEqualTo("your pocket");
    }

    @Test
    void aPlace_isRequired() {
        AutoTake2ActionEditor editor = editor();

        assertThat(editor.validate()).isFalse();
        assertThat(placeOf(editor).isInvalid()).isTrue();

        placeOf(editor).setValue(chest);

        assertThat(editor.validate()).isTrue();
        assertThat(placeOf(editor).isInvalid()).isFalse();
    }

    @Test
    void choosing_storesTheId_clearingForgetsIt() {
        AutoTake2ActionEditor editor = editor();

        placeOf(editor).setValue(forest);
        assertThat(data.getContainerId()).isEqualTo("forest");

        placeOf(editor).clear();
        assertThat(data.getContainerId()).isNull();
    }

    @Test
    void aStoredPlace_isShown() {
        assertThat(editor().getActionSummary()).isEqualTo("?");
        data.setContainerId(pocket.getId());

        AutoTake2ActionEditor editor = editor();

        assertThat(placeOf(editor).getValue()).isEqualTo(pocket);
        assertThat(editor.getActionSummary()).isEqualTo("your pocket");
    }

    private AutoTake2ActionEditor editor() {
        AutoTake2ActionEditor editor = new AutoTake2ActionEditor(data, adventure);
        editor.initialize();
        return editor;
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<ThingData> placeOf(AutoTake2ActionEditor anEditor) {
        return (ComboBox<ThingData>) anEditor.getChildren().filter(ComboBox.class::isInstance).findFirst()
                                             .orElseThrow();
    }
}

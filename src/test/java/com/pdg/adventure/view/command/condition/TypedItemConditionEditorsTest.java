package com.pdg.adventure.view.command.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.WornConditionData;

/** Carried, Here and Worn can be told to test the item the player typed. */
class TypedItemConditionEditorsTest {

    private AdventureData adventureData;

    @BeforeEach
    void setUp() {
        adventureData = new AdventureData();
        adventureData.setId("adventure");
        adventureData.setLocationData(new HashMap<>());
        ItemData coat = new ItemData();
        coat.setId("coat");
        coat.setWearable(true);
        ItemContainerData pocket = new ItemContainerData("player-pocket");
        pocket.setId("pocket");
        pocket.setItems(new ArrayList<>(List.of(coat)));
        adventureData.setPlayerPocket(pocket);
    }

    @Test
    void carried_ticking_clearsTheItemAndNeedsNone() {
        CarriedConditionData data = new CarriedConditionData();
        data.setThingId("coat");
        CarriedConditionEditor editor = new CarriedConditionEditor(data, adventureData);
        editor.initialize();

        editor.getTypedItemBox().setValue(true);

        assertThat(data.isTypedItem()).isTrue();
        assertThat(data.getThingId()).isNull();
        assertThat(editor.validate()).isTrue();
        assertThat(editor.getConditionSummary()).isEqualTo("~");
    }

    @Test
    void here_ticking_clearsTheItemAndNeedsNone() {
        HereConditionData data = new HereConditionData();
        HereConditionEditor editor = new HereConditionEditor(data, adventureData);
        editor.initialize();
        assertThat(editor.validate()).isFalse();

        editor.getTypedItemBox().setValue(true);

        assertThat(data.isTypedItem()).isTrue();
        assertThat(editor.validate()).isTrue();
    }

    @Test
    void worn_ticking_clearsTheItemAndNeedsNone_andUntickingRequiresOneAgain() {
        WornConditionData data = new WornConditionData();
        data.setTypedItem(true);
        WornConditionEditor editor = new WornConditionEditor(data, adventureData);
        editor.initialize();
        assertThat(editor.getTypedItemBox().getValue()).isTrue();
        assertThat(editor.validate()).isTrue();

        editor.getTypedItemBox().setValue(false);

        assertThat(data.isTypedItem()).isFalse();
        assertThat(editor.validate()).isFalse();
    }
}

package com.pdg.adventure.view.command.action;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.model.action.LightActionData;

/** Destroy and Light can be told to act on the item the player typed. */
class TypedItemActionEditorsTest {

    private AdventureData adventureData;
    private ItemData lamp;

    @BeforeEach
    void setUp() {
        adventureData = new AdventureData();
        adventureData.setId("adventure");
        adventureData.setLocationData(new HashMap<>());
        lamp = new ItemData();
        lamp.setId("lamp");
        ItemContainerData pocket = new ItemContainerData("player-pocket");
        pocket.setId("pocket");
        pocket.setItems(new ArrayList<>(java.util.List.of(lamp)));
        adventureData.setPlayerPocket(pocket);
    }

    @Test
    void destroy_ticking_clearsTheItemAndNeedsNone() {
        DestroyActionData data = new DestroyActionData();
        data.setThingId("lamp");
        DestroyActionEditor editor = new DestroyActionEditor(data, adventureData);
        editor.initialize();

        editor.getTypedItemBox().setValue(true);

        assertThat(data.isTypedItem()).isTrue();
        assertThat(data.getThingId()).isNull();
        assertThat(editor.validate()).isTrue();
        assertThat(editor.getActionSummary()).isEqualTo("~");
    }

    @Test
    void destroy_unticking_requiresAnItemAgain() {
        DestroyActionData data = new DestroyActionData();
        data.setTypedItem(true);
        DestroyActionEditor editor = new DestroyActionEditor(data, adventureData);
        editor.initialize();
        assertThat(editor.getTypedItemBox().getValue()).isTrue();

        editor.getTypedItemBox().setValue(false);

        assertThat(data.isTypedItem()).isFalse();
        assertThat(editor.validate()).isFalse();
    }

    @Test
    void drop_hasNoSuchBox_becauseAutoDropDoesIt() {
        DropActionEditor editor = new DropActionEditor(new DropActionData(), adventureData);
        editor.initialize();

        assertThat(editor.getTypedItemBox()).isNull();
    }

    @Test
    void light_ticking_needsNoItemButStillALumen() {
        LightActionData data = new LightActionData();
        LightActionEditor editor = new LightActionEditor(data, adventureData);
        editor.initialize();

        editor.getTypedItemBox().setValue(true);
        assertThat(editor.validate()).isFalse();
        data.setLumen(30);
        editor.getLumenField().setValue(30);

        assertThat(data.isTypedItem()).isTrue();
        assertThat(data.getThingId()).isNull();
        assertThat(editor.validate()).isTrue();
        assertThat(editor.getActionSummary()).isEqualTo("~ -> 30 lumen");
    }

    @Test
    void light_aFixedItemStillWorks() {
        LightActionData data = new LightActionData();
        data.setThingId("lamp");
        data.setLumen(20);
        LightActionEditor editor = new LightActionEditor(data, adventureData);
        editor.initialize();

        assertThat(editor.getTypedItemBox().getValue()).isFalse();
        assertThat(editor.validate()).isTrue();
    }
}

package com.pdg.adventure.server.mapping;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.action.AbilityActionData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.AutoTake2ActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.action.DescribeActionData;
import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.model.action.InventoryActionData;
import com.pdg.adventure.model.action.LightActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.action.RemoveActionData;
import com.pdg.adventure.server.action.AbilityAction;
import com.pdg.adventure.server.action.AutoTake2Action;
import com.pdg.adventure.server.action.CreateAction;
import com.pdg.adventure.server.action.DescribeAction;
import com.pdg.adventure.server.action.DestroyAction;
import com.pdg.adventure.server.action.InventoryAction;
import com.pdg.adventure.server.action.LightAction;
import com.pdg.adventure.server.action.ListAtAction;
import com.pdg.adventure.server.action.RemoveAction;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.exception.ItemNotFoundException;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.support.TestRuns;

/** The mappings of {@link ItemActionMappings}; carries over the assertions of the former per-type mapper tests. */
class ItemActionMappingsTest {

    private final ActionMappingRegistry registry = new ActionMappingRegistry(List.of(new ItemActionMappings()));
    private final World world = new World();
    private final RunContext run = TestRuns.with(world);
    private Item lamp;
    private Location hall;
    private Container box;

    @BeforeEach
    void setUp() {
        lamp = new Item(new DescriptionProvider("brass", "lamp"), true);
        lamp.setId("lamp");
        world.add(lamp);
        box = new GenericContainer(new DescriptionProvider("box"), 5);
        box.setId("box");
        world.add(box);
        hall = new Location(new DescriptionProvider("great", "hall"), box);
        hall.setId("hall");
        world.add(hall);
    }

    private Action map(ActionData aData) {
        return registry.toAction(aData, run);
    }

    @Test
    void ability_carriesOverBothLimits() {
        AbilityActionData data = new AbilityActionData();
        data.setMaxWeight(30);
        data.setMaxItems(5);

        AbilityAction result = (AbilityAction) map(data);

        assertThat(result.getMaxWeight()).isEqualTo(30);
        assertThat(result.getMaxItems()).isEqualTo(5);
    }

    @Test
    void create_resolvesContainerDirectly() {
        CreateActionData data = new CreateActionData();
        data.setThingId("lamp");
        data.setContainerId("box");

        assertThat(map(data)).isInstanceOf(CreateAction.class);
    }

    @Test
    void create_fallsBackToLocationItemContainer() {
        CreateActionData data = new CreateActionData();
        data.setThingId("lamp");
        data.setContainerId("hall");

        assertThat(map(data)).isInstanceOf(CreateAction.class);
    }

    @Test
    void create_intoThePocket_resolves() {
        Container pocket = new GenericContainer(new DescriptionProvider("your pocket"), 5);
        pocket.setId("pocket-1");
        world.add(pocket);
        CreateActionData data = new CreateActionData();
        data.setThingId("lamp");
        data.setContainerId("pocket-1");

        map(data).execute();

        assertThat(pocket.getContents()).containsExactly(lamp);
    }

    @Test
    void create_throwsWhenContainerUnresolved() {
        CreateActionData data = new CreateActionData();
        data.setThingId("lamp");
        data.setContainerId("missing");

        assertThatThrownBy(() -> map(data)).isInstanceOf(IllegalStateException.class).hasMessageContaining("missing");
    }

    @Test
    void describe_describesItemWhenTargetIsItem() {
        DescribeActionData data = new DescribeActionData();
        data.setTargetId("lamp");

        assertThat(((DescribeAction) map(data)).execute().getResultMessage()).isEqualTo(lamp.getLongDescription());
    }

    @Test
    void describe_fallsBackToLocationDescription() {
        DescribeActionData data = new DescribeActionData();
        data.setTargetId("hall");

        assertThat(((DescribeAction) map(data)).execute().getResultMessage()).isEqualTo(hall.getLongDescription());
    }

    @Test
    void describe_failsWhenTargetUnknown() {
        DescribeActionData data = new DescribeActionData();
        data.setTargetId("nowhere");
        Action action = map(data);

        assertThatThrownBy(action::execute).isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    void destroy_resolvesThingById() {
        DestroyActionData data = new DestroyActionData();
        data.setThingId("lamp");

        assertThat(((DestroyAction) map(data)).getThing()).isSameAs(lamp);
    }

    @Test
    void destroy_failsFastWhenIdUnknown() {
        DestroyActionData data = new DestroyActionData();
        data.setThingId("missing");

        assertThatThrownBy(() -> map(data)).isInstanceOf(IllegalStateException.class).hasMessageContaining("missing");
    }

    @Test
    void inventory_buildsAnInventoryAction() {
        assertThat(map(new InventoryActionData())).isInstanceOf(InventoryAction.class);
    }

    @Test
    void light_resolvesItemByIdAndCarriesOverTheLumen() {
        LightActionData data = new LightActionData();
        data.setThingId("lamp");
        data.setLumen(50);

        LightAction result = (LightAction) map(data);

        assertThat(result.getItem()).isSameAs(lamp);
        assertThat(result.getLumen()).isEqualTo(50);
    }

    @Test
    void light_failsFastWhenIdUnknown() {
        LightActionData data = new LightActionData();
        data.setThingId("missing");

        assertThatThrownBy(() -> map(data)).isInstanceOf(IllegalStateException.class).hasMessageContaining("missing");
    }

    @Test
    void listAt_resolvesTheContainer() {
        ListAtActionData data = new ListAtActionData();
        data.setId("id");
        data.setContainerId("box");

        ListAtAction result = (ListAtAction) map(data);

        assertThat(result.getContainer()).isSameAs(box);
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void remove_resolvesWearableById() {
        RemoveActionData data = new RemoveActionData();
        data.setThingId("lamp");

        assertThat(((RemoveAction) map(data)).getThing()).isSameAs(lamp);
    }

    @Test
    void remove_failsFastWhenIdUnknown() {
        RemoveActionData data = new RemoveActionData();
        data.setThingId("missing");

        assertThatThrownBy(() -> map(data)).isInstanceOf(IllegalStateException.class).hasMessageContaining("missing");
    }

    @Test
    void autoTake2_thePlaceMayBeALocationOrAContainer() {
        AutoTake2Action fromHall = autoTake2("hall");
        AutoTake2Action fromBox = autoTake2("box");

        assertThat(fromHall.getPlace()).isSameAs(hall.getItemContainer());
        assertThat(fromHall.getPlaceName()).isEqualTo("great hall");
        assertThat(fromBox.getPlace()).isSameAs(box);
        assertThat(fromBox.getPlaceName()).isEqualTo("box");
    }

    @Test
    void autoTake2_anUnknownPlace_isReported() {
        assertThatThrownBy(() -> autoTake2("missing")).isInstanceOf(IllegalStateException.class)
                                                      .hasMessageContaining("missing");
    }

    /** The container of a location is called "Items of ..." or so; the player must not read that. */
    @Test
    void autoTake2_aRefusal_namesTheLocation() {
        run.game().setPocket(new GenericContainer(new DescriptionProvider("pocket"), 5));
        run.game().setCurrentLocation(hall);
        run.game().setCurrentVerb("take");
        run.game().setCurrentNoun("lamp");

        assertThat(autoTake2("hall").execute().getResultMessage())
                .isEqualTo(SystemMessageKey.SM52.defaultText().formatted("great hall"));
    }

    private AutoTake2Action autoTake2(String aContainerId) {
        AutoTake2ActionData data = new AutoTake2ActionData();
        data.setContainerId(aContainerId);
        return (AutoTake2Action) map(data);
    }
}

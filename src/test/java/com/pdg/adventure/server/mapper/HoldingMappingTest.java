package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.support.TestRuns;

/** An item stored as a container is mapped into one object that is both an item and a container. */
@ExtendWith(SpringExtension.class)
@Import({ActionMappingRegistry.class, ConditionMappingRegistry.class, ItemActionMappings.class,
         ConditionMappings.class, AdventureMapper.class, VocabularyMapper.class, LocationMapper.class, ItemContainerMapper.class,
         ItemMapper.class, DirectionMapper.class, CommandMapper.class, CommandDescriptionMapper.class,
         CommandChainMapper.class, CommandProviderMapper.class, DescriptionMapper.class,
         VariableMapper.class})
class HoldingMappingTest {

    @MockitoBean
    GameContext gameContext;

    @Autowired
    private AdventureMapper adventureMapper;

    private final World world = new World();

    private RunContext run() {
        return TestRuns.with(world, gameContext);
    }

    private AdventureData adventure;
    private VocabularyData vocabulary;
    private LocationData hall;

    @BeforeEach
    void createAdventure() {
        world.items().clear();
        world.containers().clear();
        world.locations().clear();
        vocabulary = new VocabularyData();
        hall = TestSupporter.createLocation("hall");
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);
        adventure.setCurrentLocationId("hall");
    }

    @Test
    void aHolderInALocation_isAnItemAndAContainer_andHoldsItsThings() {
        ItemContainerData cat = holder("cat", hall.getItemContainerData());
        cat.setWeight(2);
        cat.setLumen(10);
        ItemData coin = heldBy(cat, "coin");

        adventureMapper.mapToBO(adventure, run());

        Item mappedCat = world.items().get("cat");
        assertThat(mappedCat).isInstanceOf(GenericContainer.class);
        assertThat(world.containers().get("cat")).isSameAs(mappedCat);
        assertThat(mappedCat.isContainable()).isTrue();
        assertThat(mappedCat.getLight()).isEqualTo(10);
        assertThat(mappedCat.getWeight()).isEqualTo(3);
        assertThat(mappedCat.getParentContainer())
                .isSameAs(world.containers().get(hall.getItemContainerData().getId()));
        assertThat(world.items().get(coin.getId()).getParentContainer()).isSameAs(mappedCat);
        assertThat(world.items()).doesNotContainKey(hall.getItemContainerData().getId())
                                              .doesNotContainKey(adventure.getPlayerPocket().getId());
    }

    @Test
    void commandsNamingAHeldThingOrTheHolderAsDestination_resolve() {
        ItemContainerData cat = holder("cat", hall.getItemContainerData());
        ItemData coin = heldBy(cat, "coin");
        CommandData command = TestSupporter.createCommand("purr", vocabulary);
        CarriedConditionData carried = new CarriedConditionData();
        carried.setThingId(coin.getId());
        command.getPreConditions().add(carried);
        command.addAction(new MoveItemActionData(coin.getId(), "cat"));
        cat.setCommandProviderData(TestSupporter.createCommandProvider("chain", command));

        adventureMapper.mapToBO(adventure, run());

        assertThat(world.items().get("cat").getCommandProvider().getAvailableCommands()).hasSize(1);
    }

    @Test
    void aHolderThatStartsInThePocket_isMappedTheSameWay() {
        ItemContainerData bag = holder("bag", adventure.getPlayerPocket());
        ItemData coin = heldBy(bag, "coin");

        adventureMapper.mapToBO(adventure, run());

        Item mappedBag = world.items().get("bag");
        assertThat(mappedBag.getParentContainer())
                .isSameAs(world.containers().get(adventure.getPlayerPocket().getId()));
        assertThat(world.items().get(coin.getId()).getParentContainer()).isSameAs(mappedBag);
    }

    @Test
    void theMaximumWeight_isTakenOverWhenSet() {
        holder("cat", hall.getItemContainerData()).setMaxWeight(3);
        holder("bag", hall.getItemContainerData());

        adventureMapper.mapToBO(adventure, run());

        assertThat(((GenericContainer) world.items().get("cat")).getMaxWeight()).isEqualTo(3);
        assertThat(((GenericContainer) world.items().get("bag")).getMaxWeight())
                .isEqualTo(Integer.MAX_VALUE);
    }

    private ItemContainerData holder(String aNoun, ItemContainerData aPlace) {
        ItemContainerData holder = new ItemContainerData(aNoun);
        TestSupporter.createItem(aNoun, aNoun, vocabulary).copyAttributesTo(holder);
        holder.setContainable(true);
        holder.setParentContainerId(aPlace.getId());
        aPlace.getItems().add(holder);
        return holder;
    }

    private ItemData heldBy(ItemContainerData aHolder, String aNoun) {
        ItemData item = TestSupporter.createItem(aNoun, aNoun, vocabulary);
        item.setContainable(true);
        item.setParentContainerId(aHolder.getId());
        aHolder.getItems().add(item);
        return item;
    }
}

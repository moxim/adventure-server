package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.support.TestRuns;
import com.pdg.adventure.server.tangible.Item;

@ExtendWith(MockitoExtension.class)
class ItemMapperTest {
    private final World world = new World();
    private final RunContext run = TestRuns.with(world);

    @Mock
    private DescriptionMapper descriptionMapper;

    @Mock
    private CommandProviderMapper commandProviderMapper;

    @Mock
    private CommandMapper commandMapper;

    @Mock
    private DescriptionProvider descriptionProvider;

    @Mock
    private DescriptionData descriptionData;

    private ItemMapper itemMapper;

    @BeforeEach
    void setUp() {
        itemMapper = new ItemMapper(descriptionMapper, commandProviderMapper);
    }

    @Test
    void mapToBO_carriesOverTheItemDatasWeight() {
        // Given: a persisted heavy anvil
        ItemData itemData = new ItemData();
        itemData.setId("anvil");
        itemData.setWeight(40);
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData, run);

        // Then
        assertThat(result.getWeight()).isEqualTo(40);
    }

    @Test
    void mapToBO_defaultsToWeightOneWhenUnset() {
        // Given: an item whose weight was never set
        ItemData itemData = new ItemData();
        itemData.setId("key");
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData, run);

        // Then
        assertThat(result.getWeight()).isEqualTo(1);
    }

    @Test
    void mapToBO_convertsItemDataToItem() {
        // Given
        ItemData itemData = new ItemData();
        itemData.setId("magic-ring");
        itemData.setContainable(true);
        itemData.setWearable(true);
        itemData.setWorn(false);
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData, run);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("magic-ring");
        assertThat(result.isContainable()).isTrue();
        assertThat(result.isWearable()).isTrue();
        assertThat(result.isWorn()).isFalse();
    }

    @Test
    void mapToBO_carriesOverTheItemDatasLumen() {
        // Given: a persisted lit torch
        ItemData itemData = new ItemData();
        itemData.setId("torch");
        itemData.setLumen(80);
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData, run);

        // Then
        assertThat(result.getLight()).isEqualTo(80);
    }

    @Test
    void mapToBO_defaultsToNoLightWhenUnset() {
        // Given: an item that has never had its light set (the common case: a key, a sword)
        ItemData itemData = new ItemData();
        itemData.setId("key");
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData, run);

        // Then
        assertThat(result.getLight()).isZero();
    }

    @Test
    void mapToBO_preservesWearableAndContainableFlags() {
        // Given
        ItemData itemData = new ItemData();
        itemData.setId("leather-boots");
        itemData.setContainable(true);
        itemData.setWearable(true);
        itemData.setWorn(true);
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData, run);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("leather-boots");
        assertThat(result.isContainable()).isTrue();
        assertThat(result.isWearable()).isTrue();
        assertThat(result.isWorn()).isTrue();
    }

    @Test
    void mapCommands_putsOrdersInTheirOwnTable() {
        ItemData cat = new ItemData();
        cat.setId("cat");
        CommandProviderData orders = new CommandProviderData();
        orders.add(new CommandData(new CommandDescriptionData()));
        cat.setOrdersData(orders);
        Item item = new Item(new DescriptionProvider("cat"), true);
        GenericCommandProvider commands = new GenericCommandProvider();
        GenericCommandProvider mappedOrders = new GenericCommandProvider();
        world.items().put("cat", item);
        when(commandProviderMapper.mapToBO(cat.getCommandProviderData(), run)).thenReturn(commands);
        when(commandProviderMapper.mapToBO(orders, run)).thenReturn(mappedOrders);

        itemMapper.mapCommands(List.of(cat), run);

        assertThat(item.getCommandProvider()).isSameAs(commands);
        assertThat(item.getOrders()).isSameAs(mappedOrders);
    }
}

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
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@ExtendWith(MockitoExtension.class)
class ItemMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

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
        itemMapper = new ItemMapper(mapperSupporter, descriptionMapper, commandProviderMapper, commandMapper);
    }

    @Test
    void mapToDO_convertsItemToItemData() {
        // Given
        Item item = new Item(descriptionProvider, true);
        item.setId("golden-sword");
        item.setIsWearable(false);
        item.setIsWorn(false);

        when(descriptionMapper.mapToDO(descriptionProvider)).thenReturn(descriptionData);

        // When
        ItemData result = itemMapper.mapToDO(item);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("golden-sword");
        assertThat(result.isContainable()).isTrue();
        assertThat(result.isWearable()).isFalse();
        assertThat(result.isWorn()).isFalse();
        assertThat(result.getDescriptionData()).isEqualTo(descriptionData);
    }

    @Test
    void mapToDO_carriesOverTheItemsLumen() {
        // Given: a lit torch
        Item item = new Item(descriptionProvider, true);
        item.setId("torch");
        item.setLight(80);

        when(descriptionMapper.mapToDO(descriptionProvider)).thenReturn(descriptionData);

        // When
        ItemData result = itemMapper.mapToDO(item);

        // Then
        assertThat(result.getLumen()).isEqualTo(80);
    }

    @Test
    void mapToDO_carriesOverTheItemsWeight() {
        // Given: a heavy anvil
        Item item = new Item(descriptionProvider, true);
        item.setId("anvil");
        item.setWeight(40);

        when(descriptionMapper.mapToDO(descriptionProvider)).thenReturn(descriptionData);

        // When
        ItemData result = itemMapper.mapToDO(item);

        // Then
        assertThat(result.getWeight()).isEqualTo(40);
    }

    @Test
    void mapToBO_carriesOverTheItemDatasWeight() {
        // Given: a persisted heavy anvil
        ItemData itemData = new ItemData();
        itemData.setId("anvil");
        itemData.setWeight(40);
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData);

        // Then
        assertThat(result.getWeight()).isEqualTo(40);
    }

    @Test
    void mapToBO_defaultsToWeightOneWhenUnset() {
        // Given: an item whose weight was never set
        ItemData itemData = new ItemData();
        itemData.setId("key");
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData);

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

        when(descriptionMapper.mapToBO(descriptionData)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData);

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

        when(descriptionMapper.mapToBO(descriptionData)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData);

        // Then
        assertThat(result.getLight()).isEqualTo(80);
    }

    @Test
    void mapToBO_defaultsToNoLightWhenUnset() {
        // Given: an item that has never had its light set (the common case: a key, a sword)
        ItemData itemData = new ItemData();
        itemData.setId("key");
        itemData.setDescriptionData(descriptionData);

        when(descriptionMapper.mapToBO(descriptionData)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData);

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

        when(descriptionMapper.mapToBO(descriptionData)).thenReturn(descriptionProvider);

        // When
        Item result = itemMapper.mapToBO(itemData);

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
        when(mapperSupporter.getMappedItem("cat")).thenReturn(item);
        when(commandProviderMapper.mapToBO(cat.getCommandProviderData())).thenReturn(commands);
        when(commandProviderMapper.mapToBO(orders)).thenReturn(mappedOrders);

        itemMapper.mapCommands(List.of(cat));

        assertThat(item.getCommandProvider()).isSameAs(commands);
        assertThat(item.getOrders()).isSameAs(mappedOrders);
    }
}

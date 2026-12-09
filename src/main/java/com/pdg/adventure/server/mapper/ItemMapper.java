package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 40, description = "Item mapping with dependencies")
public class ItemMapper implements Mapper<ItemData, Item> {
    private final Mapper<DescriptionData, DescriptionProvider> descriptionMapper;
    private final CommandProviderMapper commandProviderMapper;
    private final Mapper<CommandData, Command> commandMapper;
    private final MapperSupporter mapperSupporter;

    public ItemMapper(MapperSupporter aMapperSupporter,
                      DescriptionMapper aDescriptionMapper,
                      CommandProviderMapper aCommandProviderMapper,
                      CommandMapper aCommandMapper) {
        mapperSupporter = aMapperSupporter;
        descriptionMapper = aDescriptionMapper;
        commandProviderMapper = aCommandProviderMapper;
        commandMapper = aCommandMapper;
    }

    public Item mapToBO(ItemData anItemData) {
        final Item item = new Item(descriptionMapper.mapToBO(anItemData.getDescriptionData()),
                                   anItemData.isContainable());
        applyItemData(anItemData, item);
        return item;
    }

    /**
     * Gives an item, a plain one or one that holds things, what its data says about it, and registers it. Commands are
     * mapped later, see {@link #mapCommands}.
     */
    void applyItemData(ItemData anItemData, Item item) {
        item.setId(anItemData.getId());
        item.setIsWearable(anItemData.isWearable());
        item.setIsWorn(anItemData.isWorn());
        item.setLight(anItemData.getLumen());
        item.setWeight(anItemData.getWeight());
        mapperSupporter.addMappedItem(item);
    }

    @Override
    public List<Item> mapToBOs(List<ItemData> anItemDataList) {
        final List<Item> itemList = registerItems(anItemDataList);
        mapCommands(anItemDataList);
        return itemList;
    }

    /**
     * Phase 1: create the items and register them with the MapperSupporter, without mapping
     * their commands. Commands (and their conditions/actions) may reference items anywhere in
     * the adventure by id, so every item must be registered before any command is mapped.
     */
    public List<Item> registerItems(List<ItemData> anItemDataList) {
        final List<Item> itemList = new ArrayList<>(anItemDataList.size());
        for (ItemData itemData : anItemDataList) {
            itemList.add(mapToBO(itemData));
        }
        return itemList;
    }

    /**
     * Phase 2: map the items' commands. Must run after all items of the adventure are registered.
     */
    public void mapCommands(List<ItemData> anItemDataList) {
        for (ItemData itemData : anItemDataList) {
            final Item item = mapperSupporter.getMappedItem(itemData.getId());
            final CommandProviderData commandProviderData = itemData.getCommandProviderData();
            final GenericCommandProvider commandProvider = commandProviderMapper.mapToBO(commandProviderData);
            item.setCommandProvider(commandProvider);
            item.setOrders(commandProviderMapper.mapToBO(itemData.getOrdersData()));
            item.setParentContainer(mapperSupporter.getMappedContainer(itemData.getParentContainerId()));
        }
    }

    public ItemData mapToDO(Item anItem) {
        ItemData itemData = new ItemData();
        itemData.setId(anItem.getId());
        itemData.setDescriptionData(descriptionMapper.mapToDO(anItem.getDescriptionProvider()));
        itemData.setContainable(anItem.isContainable());
        itemData.setWearable(anItem.isWearable());
        itemData.setWorn(anItem.isWorn());
        itemData.setLumen(anItem.getLight());
        itemData.setWeight(anItem.getWeight());
//        DirectionContainerMapper directionContainerMapper = mapperProvider.getMapper(DirectionContainerMapper.class);
//        itemData.setParentContainer(anItem.getParentContainer());
        return itemData;
    }

//    @Override
//    public List<ItemData> mapToDOs(List<Containable> aContainableList) {
//        List<ItemData> itemDataList = new ArrayList<>(aContainableList.size());
//        for (Containable containable : aContainableList) {
//            itemDataList.add(mapToDO((Item)containable));
//        }
//        return itemDataList;
//    }

}

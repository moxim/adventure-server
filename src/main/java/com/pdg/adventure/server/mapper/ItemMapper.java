package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.tangible.Item;

@Service
public class ItemMapper implements Mapper<ItemData, Item> {

    private final DescriptionMapper descriptionMapper;
    private final CommandProviderMapper commandProviderMapper;

    public ItemMapper(DescriptionMapper aDescriptionMapper, CommandProviderMapper aCommandProviderMapper) {
        descriptionMapper = aDescriptionMapper;
        commandProviderMapper = aCommandProviderMapper;
    }

    @Override
    public Item mapToBO(ItemData anItemData, RunContext aRun) {
        final Item item = new Item(descriptionMapper.mapToBO(anItemData.getDescriptionData(), aRun),
                                   anItemData.isContainable());
        applyItemData(anItemData, item, aRun);
        return item;
    }

    /**
     * Gives an item, a plain one or one that holds things, what its data says about it, and registers it in the run's
     * world. Commands are mapped later, see {@link #mapCommands}.
     */
    void applyItemData(ItemData anItemData, Item item, RunContext aRun) {
        item.setId(anItemData.getId());
        item.setIsWearable(anItemData.isWearable());
        item.setIsWorn(anItemData.isWorn());
        item.setLight(anItemData.getLumen());
        item.setWeight(anItemData.getWeight());
        aRun.world().add(item);
    }

    @Override
    public List<Item> mapToBOs(List<ItemData> anItemDataList, RunContext aRun) {
        final List<Item> itemList = registerItems(anItemDataList, aRun);
        mapCommands(anItemDataList, aRun);
        return itemList;
    }

    /**
     * Phase 1: create the items and register them in the run's world, without mapping their commands. Commands (and
     * their conditions/actions) may reference items anywhere in the adventure by id, so every item must be registered
     * before any command is mapped.
     */
    public List<Item> registerItems(List<ItemData> anItemDataList, RunContext aRun) {
        final List<Item> itemList = new ArrayList<>(anItemDataList.size());
        for (ItemData itemData : anItemDataList) {
            itemList.add(mapToBO(itemData, aRun));
        }
        return itemList;
    }

    /**
     * Phase 2: map the items' commands. Must run after all items of the adventure are registered.
     */
    public void mapCommands(List<ItemData> anItemDataList, RunContext aRun) {
        for (ItemData itemData : anItemDataList) {
            final Item item = aRun.world().item(itemData.getId());
            final CommandProviderData commandProviderData = itemData.getCommandProviderData();
            final GenericCommandProvider commandProvider = commandProviderMapper.mapToBO(commandProviderData, aRun);
            item.setCommandProvider(commandProvider);
            item.setOrders(commandProviderMapper.mapToBO(itemData.getOrdersData(), aRun));
            item.setParentContainer(aRun.world().container(itemData.getParentContainerId()));
        }
    }
}

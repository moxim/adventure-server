package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

@Service
public class ItemContainerMapper implements Mapper<ItemContainerData, GenericContainer> {

    private final DescriptionMapper descriptionMapper;
    private final ItemMapper itemMapper;

    public ItemContainerMapper(DescriptionMapper aDescriptionMapper, ItemMapper aItemMapper) {
        descriptionMapper = aDescriptionMapper;
        itemMapper = aItemMapper;
    }

    @Override
    public GenericContainer mapToBO(ItemContainerData anItemContainerData, RunContext aRun) {
        GenericContainer container = registerContainer(anItemContainerData, aRun);
        mapItemCommands(anItemContainerData, aRun);
        return container;
    }

    /**
     * Phase 1: create the container and register it and its items in the run's world, without mapping any item
     * commands. Commands may reference items in other containers by id, so every container's items must be registered
     * before any command is mapped. This is the storage of a location or of the player: not a thing of its own.
     */
    public GenericContainer registerContainer(ItemContainerData anItemContainerData, RunContext aRun) {
        DescriptionProvider descriptionProvider = descriptionMapper.mapToBO(anItemContainerData.getDescriptionData(),
                                                                            aRun);
        return fill(new GenericContainer(descriptionProvider, anItemContainerData.getMaxSize()), anItemContainerData,
                    aRun);
    }

    /** An item that holds things: one object that is registered both as an item and as a container. */
    private GenericContainer registerHolder(ItemContainerData aHolderData, RunContext aRun) {
        DescriptionProvider descriptionProvider = descriptionMapper.mapToBO(aHolderData.getDescriptionData(), aRun);
        GenericContainer holder = new GenericContainer(descriptionProvider, aHolderData.getMaxSize(),
                                                       aHolderData.isContainable());
        itemMapper.applyItemData(aHolderData, holder, aRun);
        return fill(holder, aHolderData, aRun);
    }

    private GenericContainer fill(GenericContainer aContainer, ItemContainerData anItemContainerData, RunContext aRun) {
        aContainer.setId(anItemContainerData.getId());
        if (anItemContainerData.getMaxWeight() != null) {
            aContainer.setMaxWeight(anItemContainerData.getMaxWeight());
        }
        aRun.world().add((Container) aContainer);
        List<Item> itemList = new ArrayList<>(anItemContainerData.getItems().size());
        for (ItemData itemData : anItemContainerData.getItems()) {
            itemList.add(registerItem(itemData, aRun));
        }
        aContainer.setContents(itemList);
        return aContainer;
    }

    /**
     * Phase 1 for the items that are not placed: they and what they hold are in the run's world, but they lie in no
     * container. Their list is not registered as one, so nothing can refer to it.
     */
    public void registerUnplacedItems(ItemContainerData anUnplacedItems, RunContext aRun) {
        anUnplacedItems.getItems().forEach(itemData -> registerItem(itemData, aRun));
    }

    private Item registerItem(ItemData anItemData, RunContext aRun) {
        return anItemData instanceof ItemContainerData holderData ? registerHolder(holderData, aRun)
                                                                  : itemMapper.mapToBO(anItemData, aRun);
    }

    /**
     * Phase 2: map the commands of this container's items, and of what those hold. Must run after all items of the
     * adventure are registered.
     */
    public void mapItemCommands(ItemContainerData anItemContainerData, RunContext aRun) {
        itemMapper.mapCommands(anItemContainerData.getItems(), aRun);
        for (ItemData itemData : anItemContainerData.getItems()) {
            if (itemData instanceof ItemContainerData holderData) {
                mapItemCommands(holderData, aRun);
            }
        }
    }
}

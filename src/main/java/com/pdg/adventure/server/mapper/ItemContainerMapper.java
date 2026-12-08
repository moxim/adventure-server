package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 45, description = "Item container mapping with item dependencies")
public class ItemContainerMapper implements Mapper<ItemContainerData, GenericContainer> {

    private final MapperSupporter mapperSupporter;
    private final Map<String, Item> allItems;
    private final Mapper<DescriptionData, DescriptionProvider> descriptionMapper;
    private final ItemMapper itemMapper;

    public ItemContainerMapper(MapperSupporter aMapperSupporter,
                               DescriptionMapper aDescriptionMapper,
                               ItemMapper aItemMapper) {
        mapperSupporter = aMapperSupporter;
        allItems = aMapperSupporter.getMappedItems();
        descriptionMapper = aDescriptionMapper;
        itemMapper = aItemMapper;
    }

    @Override
    public GenericContainer mapToBO(ItemContainerData anItemContainerData) {
        GenericContainer container = registerContainer(anItemContainerData);
        mapItemCommands(anItemContainerData);
        return container;
    }

    /**
     * Phase 1: create the container and register it and its items with the MapperSupporter,
     * without mapping any item commands. Commands may reference items in other containers by id,
     * so every container's items must be registered before any command is mapped. This is the
     * storage of a location or of the player: not a thing of its own.
     */
    public GenericContainer registerContainer(ItemContainerData anItemContainerData) {
        DescriptionProvider descriptionProvider = descriptionMapper.mapToBO(anItemContainerData.getDescriptionData());
        return fill(new GenericContainer(descriptionProvider, anItemContainerData.getMaxSize()), anItemContainerData);
    }

    /** An item that holds things: one object that is registered both as an item and as a container. */
    private GenericContainer registerHolder(ItemContainerData aHolderData) {
        DescriptionProvider descriptionProvider = descriptionMapper.mapToBO(aHolderData.getDescriptionData());
        GenericContainer holder = new GenericContainer(descriptionProvider, aHolderData.getMaxSize(),
                                                       aHolderData.isContainable());
        itemMapper.applyItemData(aHolderData, holder);
        return fill(holder, aHolderData);
    }

    private GenericContainer fill(GenericContainer aContainer, ItemContainerData anItemContainerData) {
        aContainer.setId(anItemContainerData.getId());
        if (anItemContainerData.getMaxWeight() != null) {
            aContainer.setMaxWeight(anItemContainerData.getMaxWeight());
        }
        mapperSupporter.addMappedContainer(aContainer);
        List<Item> itemList = new ArrayList<>(anItemContainerData.getItems().size());
        for (ItemData itemData : anItemContainerData.getItems()) {
            itemList.add(itemData instanceof ItemContainerData holderData ? registerHolder(holderData)
                                                                          : itemMapper.mapToBO(itemData));
        }
        aContainer.setContents(itemList);
        return aContainer;
    }

    /**
     * Phase 2: map the commands of this container's items, and of what those hold. Must run after all items of the
     * adventure are registered.
     */
    public void mapItemCommands(ItemContainerData anItemContainerData) {
        itemMapper.mapCommands(anItemContainerData.getItems());
        for (ItemData itemData : anItemContainerData.getItems()) {
            if (itemData instanceof ItemContainerData holderData) {
                mapItemCommands(holderData);
            }
        }
    }

    @Override
    public ItemContainerData mapToDO(GenericContainer aContainer) {
        ItemContainerData itemContainerData = new ItemContainerData(aContainer.getParentContainer().getId());
        itemContainerData.setId(aContainer.getId());
        DescriptionData descriptionData = descriptionMapper.mapToDO(aContainer.getDescriptionProvider());
        itemContainerData.setDescriptionData(descriptionData);
        // TODO: map this
//        for (Containable containable : aContainer.getContents()) {
//            itemContainerData.getContents().add(containable);
//        }
        itemContainerData.setMaxSize(aContainer.getMaxSize());
        return itemContainerData;
    }


}

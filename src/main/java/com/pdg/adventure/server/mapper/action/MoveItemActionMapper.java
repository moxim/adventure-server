package com.pdg.adventure.server.mapper.action;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.MoveItemAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 30, description = "Move item action mapper")
public class MoveItemActionMapper extends ActionMapper<MoveItemActionData, MoveItemAction> {
    private final GameContext gameContext;
    private final AdventureConfig adventureConfig;

    public MoveItemActionMapper(MapperSupporter aMapperSupporter, GameContext aGameContext,
                                @Lazy AdventureConfig anAdventureConfig) {
        super(aMapperSupporter);
        this.gameContext = aGameContext;
        this.adventureConfig = anAdventureConfig;
    }

    @Override
    public MoveItemActionData mapToDO(MoveItemAction action) {
        MoveItemActionData data = new MoveItemActionData(
                action.isTypedItem() ? null : action.getTarget().getId(),
                action.getDestination().getId());
        data.setTypedItem(action.isTypedItem());
        return data;
    }

    @Override
    public MoveItemAction mapToBO(MoveItemActionData actionData) {
        Container container = getMapperSupporter().requireMappedContainer(actionData.getDestinationId(), actionData);
        if (actionData.isTypedItem()) {
            return MoveItemAction.typedItemTo(container, gameContext, adventureConfig.allItems());
        }
        Item item = getMapperSupporter().requireMappedItem(actionData.getThingId(), actionData);
        return new MoveItemAction(item, container);
    }
}

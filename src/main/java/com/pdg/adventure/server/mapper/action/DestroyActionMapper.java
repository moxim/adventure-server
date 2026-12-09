package com.pdg.adventure.server.mapper.action;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.DestroyAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 30, description = "Destroy action mapper")
public class DestroyActionMapper extends ActionMapper<DestroyActionData, DestroyAction> {

    private final AdventureConfig adventureConfig;
    private final GameContext gameContext;

    public DestroyActionMapper(MapperSupporter aMapperSupporter, @Lazy AdventureConfig anAdventureConfig,
                               GameContext aGameContext) {
        super(aMapperSupporter);
        adventureConfig = anAdventureConfig;
        gameContext = aGameContext;
    }

    @Override
    public DestroyAction mapToBO(DestroyActionData actionData) {
        if (actionData.isTypedItem()) {
            return DestroyAction.typedItem(gameContext, adventureConfig.allItems());
        }
        return new DestroyAction(
                getMapperSupporter().requireMappedItem(actionData.getThingId(), actionData),
                gameContext);
    }

    @Override
    public DestroyActionData mapToDO(DestroyAction action) {
        DestroyActionData data = new DestroyActionData();
        data.setTypedItem(action.isTypedItem());
        data.setThingId(action.isTypedItem() ? null : action.getThing().getId());
        return data;
    }
}

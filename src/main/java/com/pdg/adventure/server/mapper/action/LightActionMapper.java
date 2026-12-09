package com.pdg.adventure.server.mapper.action;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.model.action.LightActionData;
import com.pdg.adventure.server.action.LightAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 30, description = "Light action mapper")
public class LightActionMapper extends ActionMapper<LightActionData, LightAction> {

    private final GameContext gameContext;
    private final AdventureConfig adventureConfig;

    public LightActionMapper(MapperSupporter aMapperSupporter, GameContext aGameContext,
                             @Lazy AdventureConfig anAdventureConfig) {
        super(aMapperSupporter);
        gameContext = aGameContext;
        adventureConfig = anAdventureConfig;
    }

    @Override
    public LightAction mapToBO(LightActionData actionData) {
        if (actionData.isTypedItem()) {
            return LightAction.typedItem(actionData.getLumen(), gameContext, adventureConfig.allItems());
        }
        Item item = getMapperSupporter().requireMappedItem(actionData.getThingId(), actionData);
        return new LightAction(item, actionData.getLumen());
    }

    @Override
    public LightActionData mapToDO(LightAction action) {
        LightActionData data = new LightActionData();
        data.setTypedItem(action.isTypedItem());
        data.setThingId(action.isTypedItem() ? null : action.getItem().getId());
        data.setLumen(action.getLumen());
        return data;
    }
}

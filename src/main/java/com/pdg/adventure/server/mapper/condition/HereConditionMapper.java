package com.pdg.adventure.server.mapper.condition;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 20, description = "HereCondition mapping with dynamic action resolution")
public class HereConditionMapper extends PreConditionMapper<HereConditionData, HereCondition> {

    private final GameContext gameContext;

    public HereConditionMapper(MapperSupporter aMapperSupporter, GameContext aGameContext) {
        super(aMapperSupporter);
        gameContext = aGameContext;
    }

    @Override
    public HereCondition mapToBO(HereConditionData aHereConditionData) {
        HereCondition result = aHereConditionData.isTypedItem()
                ? HereCondition.typedItem(gameContext)
                : new HereCondition(getMapperSupporter().requireMappedItem(aHereConditionData.getThingId(),
                                                                           aHereConditionData), gameContext);
        result.setId(aHereConditionData.getId());
        return result;
    }

    @Override
    public HereConditionData mapToDO(HereCondition aHereCondition) {
        HereConditionData result = new HereConditionData();
        result.setTypedItem(aHereCondition.isTypedItem());
        result.setThingId(aHereCondition.isTypedItem() ? null : aHereCondition.getThing().getId());
        result.setId(aHereCondition.getId());
        return result;
    }
}

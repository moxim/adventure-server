package com.pdg.adventure.server.mapper.condition;

import org.springframework.stereotype.Service;

import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.WornCondition;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 20, description = "WornCondition mapper")
public class WornConditionMapper extends PreConditionMapper<WornConditionData, WornCondition> {

    private final GameContext gameContext;

    public WornConditionMapper(MapperSupporter aMapperSupporter, GameContext aGameContext) {
        super(aMapperSupporter);
        gameContext = aGameContext;
    }

    @Override
    public WornCondition mapToBO(WornConditionData data) {
        WornCondition result = data.isTypedItem()
                ? WornCondition.typedItem(gameContext)
                : new WornCondition(getMapperSupporter().requireMappedItem(data.getThingId(), data));
        result.setId(data.getId());
        return result;
    }

    @Override
    public WornConditionData mapToDO(WornCondition condition) {
        WornConditionData result = new WornConditionData();
        result.setTypedItem(condition.isTypedItem());
        result.setThingId(condition.isTypedItem() ? null : condition.getThing().getId());
        result.setId(condition.getId());
        return result;
    }
}

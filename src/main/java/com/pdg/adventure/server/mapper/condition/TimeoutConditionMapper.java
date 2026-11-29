package com.pdg.adventure.server.mapper.condition;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.TimeoutConditionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.TimeoutCondition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 20, description = "TimeoutCondition mapping")
public class TimeoutConditionMapper extends PreConditionMapper<TimeoutConditionData, TimeoutCondition> {

    private final GameContext gameContext;

    public TimeoutConditionMapper(MapperSupporter aMapperSupporter, GameContext aGameContext) {
        super(aMapperSupporter);
        gameContext = aGameContext;
    }

    @Override
    public TimeoutCondition mapToBO(TimeoutConditionData aConditionData) {
        TimeoutCondition result = new TimeoutCondition(gameContext);
        result.setId(aConditionData.getId());
        return result;
    }

    @Override
    public TimeoutConditionData mapToDO(TimeoutCondition aCondition) {
        TimeoutConditionData result = new TimeoutConditionData();
        result.setId(aCondition.getId());
        return result;
    }
}

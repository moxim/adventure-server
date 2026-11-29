package com.pdg.adventure.server.mapper.action;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.action.TimeActionData;
import com.pdg.adventure.server.action.TimeAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 30, description = "Time action mapper")
public class TimeActionMapper extends ActionMapper<TimeActionData, TimeAction> {

    public TimeActionMapper(MapperSupporter aMapperSupporter) {
        super(aMapperSupporter);
    }

    @Override
    public TimeAction mapToBO(TimeActionData actionData) {
        return new TimeAction(actionData.getSeconds(), actionData.isOnlyWhileNothingTyped(),
                              getMapperSupporter().getVariableProvider());
    }

    @Override
    public TimeActionData mapToDO(TimeAction action) {
        TimeActionData data = new TimeActionData();
        data.setSeconds(action.getSeconds());
        data.setOnlyWhileNothingTyped(action.isOnlyWhileNothingTyped());
        return data;
    }
}

package com.pdg.adventure.server.mapper.action;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.server.action.CallAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 30, description = "Call action mapper")
public class CallActionMapper extends ActionMapper<CallActionData, CallAction> {

    private final GameContext gameContext;

    public CallActionMapper(MapperSupporter aMapperSupporter, GameContext aGameContext) {
        super(aMapperSupporter);
        gameContext = aGameContext;
    }

    @Override
    public CallAction mapToBO(CallActionData data) {
        return new CallAction(data.getSubWorkflowId(), gameContext);
    }

    @Override
    public CallActionData mapToDO(CallAction action) {
        CallActionData data = new CallActionData();
        data.setSubWorkflowId(action.getSubWorkflowId());
        return data;
    }
}

package com.pdg.adventure.server.mapper.action;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.action.ExitActionData;
import com.pdg.adventure.server.action.ExitAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 30, description = "Exit action mapper")
public class ExitActionMapper extends ActionMapper<ExitActionData, ExitAction> {

    public ExitActionMapper(MapperSupporter aMapperSupporter) {
        super(aMapperSupporter);
    }

    @Override
    public ExitAction mapToBO(ExitActionData data) {
        return new ExitAction();
    }

    @Override
    public ExitActionData mapToDO(ExitAction action) {
        return new ExitActionData();
    }
}

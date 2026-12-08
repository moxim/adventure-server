package com.pdg.adventure.server.mapper.action;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.model.action.SpeakActionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.SpeakAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 30, description = "Speak action mapper")
public class SpeakActionMapper extends ActionMapper<SpeakActionData, SpeakAction> {

    private final GameContext gameContext;
    private final AdventureConfig adventureConfig;

    public SpeakActionMapper(MapperSupporter aMapperSupporter, GameContext aGameContext,
                                @Lazy AdventureConfig anAdventureConfig) {
        super(aMapperSupporter);
        gameContext = aGameContext;
        adventureConfig = anAdventureConfig;
    }

    @Override
    public SpeakAction mapToBO(SpeakActionData data) {
        return new SpeakAction(gameContext, adventureConfig.allItems());
    }

    @Override
    public SpeakActionData mapToDO(SpeakAction action) {
        return new SpeakActionData();
    }
}

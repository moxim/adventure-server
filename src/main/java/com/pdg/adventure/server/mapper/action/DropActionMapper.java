package com.pdg.adventure.server.mapper.action;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.DropAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.engine.ContainerSupplier;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 50, description = "DropAction mapping with dynamic action resolution")
public class DropActionMapper extends ActionMapper<DropActionData, DropAction> {

    private final AdventureConfig adventureConfig;
    private final GameContext gameContext;

    public DropActionMapper(MapperSupporter aMapperSupporter, @Lazy AdventureConfig anAdventureConfig,
                            GameContext aGameContext) {
        super(aMapperSupporter);
        this.adventureConfig = anAdventureConfig;
        this.gameContext = aGameContext;
    }


    @Override
    public DropAction mapToBO(final DropActionData aDropActionData) {
        // Use lazy evaluation - who is acting, and where, is only known when the action runs
        // A character that holds nothing drops nothing.
        DropAction action = new DropAction(
                getMapperSupporter().requireMappedItem(aDropActionData.getThingId(), aDropActionData),
                new ContainerSupplier(() -> gameContext.getActorContainer() == null
                        ? null : gameContext.getActorPlace()));
        return action;
    }

    @Override
    public DropActionData mapToDO(final DropAction from) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}

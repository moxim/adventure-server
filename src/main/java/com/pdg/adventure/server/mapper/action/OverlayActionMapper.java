package com.pdg.adventure.server.mapper.action;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.server.action.OverlayAction;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 30, description = "Overlay action mapper")
public class OverlayActionMapper extends ActionMapper<OverlayActionData, OverlayAction> {

    private final GameContext gameContext;

    public OverlayActionMapper(GameContext aGameContext, MapperSupporter aMapperSupporter) {
        super(aMapperSupporter);
        gameContext = aGameContext;
    }

    @Override
    public OverlayAction mapToBO(OverlayActionData from) {
        OverlayAction action = new OverlayAction(from.getX(), from.getY(), from.getWidth(), from.getHeight(),
                                                 from.getPictureId(), gameContext);
        action.setId(from.getId());
        return action;
    }
}

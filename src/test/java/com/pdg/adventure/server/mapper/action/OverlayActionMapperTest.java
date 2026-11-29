package com.pdg.adventure.server.mapper.action;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.server.action.OverlayAction;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@ExtendWith(MockitoExtension.class)
class OverlayActionMapperTest {

    @Mock private MapperSupporter mapperSupporter;

    @Test
    void newData_isOneCellWideAndHigh() {
        assertThat(new OverlayActionData())
                .extracting(OverlayActionData::getWidth, OverlayActionData::getHeight).containsExactly(1, 1);
    }

    @Test
    void mapToBO_keepsTheAreaThePictureAndTheId() {
        OverlayActionData data = new OverlayActionData();
        data.setX(3);
        data.setY(4);
        data.setWidth(2);
        data.setHeight(5);
        data.setPictureId("door-open");
        data.setId("id");

        OverlayAction result = new OverlayActionMapper(new GameContext(), mapperSupporter).mapToBO(data);

        assertThat(result.getX()).isEqualTo(3);
        assertThat(result.getY()).isEqualTo(4);
        assertThat(result.getWidth()).isEqualTo(2);
        assertThat(result.getHeight()).isEqualTo(5);
        assertThat(result.getPictureId()).isEqualTo("door-open");
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void mapToDO_keepsTheAreaThePictureAndTheId() {
        OverlayAction action = new OverlayAction(3, 4, 2, 5, "door-open", new GameContext());

        OverlayActionData data = new OverlayActionMapper(new GameContext(), mapperSupporter).mapToDO(action);

        assertThat(data.getX()).isEqualTo(3);
        assertThat(data.getY()).isEqualTo(4);
        assertThat(data.getWidth()).isEqualTo(2);
        assertThat(data.getHeight()).isEqualTo(5);
        assertThat(data.getPictureId()).isEqualTo("door-open");
        assertThat(data.getId()).isEqualTo(action.getId());
    }
}

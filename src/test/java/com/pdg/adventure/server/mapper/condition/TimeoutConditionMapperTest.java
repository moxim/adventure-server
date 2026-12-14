package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.model.condition.TimeoutConditionData;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

class TimeoutConditionMapperTest {

    private final TimeoutConditionMapper mapper =
            new TimeoutConditionMapper(mock(MapperSupporter.class), mock(GameContext.class));

    @Test
    void mapToBO_keepsTheId() {
        TimeoutConditionData data = new TimeoutConditionData();
        data.setId("timeout-1");

        assertThat(mapper.mapToBO(data).getId()).isEqualTo("timeout-1");
    }
}

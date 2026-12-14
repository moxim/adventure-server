package com.pdg.adventure.server.mapper.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.model.action.TimeActionData;
import com.pdg.adventure.server.action.TimeAction;
import com.pdg.adventure.server.support.MapperSupporter;

class TimeActionMapperTest {

    private final TimeActionMapper mapper = new TimeActionMapper(mock(MapperSupporter.class));

    @Test
    void mapsBothFieldsToTheAction() {
        TimeActionData data = new TimeActionData();
        data.setSeconds(10);
        data.setOnlyWhileNothingTyped(true);

        TimeAction action = mapper.mapToBO(data);

        assertThat(action.getSeconds()).isEqualTo(10);
        assertThat(action.isOnlyWhileNothingTyped()).isTrue();
    }
}

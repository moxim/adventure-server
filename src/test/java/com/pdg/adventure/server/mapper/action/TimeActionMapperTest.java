package com.pdg.adventure.server.mapper.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.model.action.TimeActionData;
import com.pdg.adventure.server.support.MapperSupporter;

class TimeActionMapperTest {

    private final TimeActionMapper mapper = new TimeActionMapper(mock(MapperSupporter.class));

    @Test
    void mapsBothFieldsToTheActionAndBack() {
        TimeActionData data = new TimeActionData();
        data.setSeconds(10);
        data.setOnlyWhileNothingTyped(true);

        TimeActionData result = mapper.mapToDO(mapper.mapToBO(data));

        assertThat(result.getSeconds()).isEqualTo(10);
        assertThat(result.isOnlyWhileNothingTyped()).isTrue();
    }
}

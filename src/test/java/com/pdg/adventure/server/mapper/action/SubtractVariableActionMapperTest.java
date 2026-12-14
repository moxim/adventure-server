package com.pdg.adventure.server.mapper.action;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.action.SubtractVariableActionData;
import com.pdg.adventure.server.action.SubtractVariableAction;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.support.VariableProvider;

@ExtendWith(MockitoExtension.class)
class SubtractVariableActionMapperTest {

    private static final String FIRST = "bonus";
    private static final String SECOND = "score";

    @Mock private VariableProvider variableProvider;
    @Mock private MapperSupporter mapperSupporter;

    private SubtractVariableActionMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new SubtractVariableActionMapper(mapperSupporter);
    }

    @Test
    void mapToBO_buildsActionWithBothNames() {
        when(mapperSupporter.getVariableProvider()).thenReturn(variableProvider);
        SubtractVariableActionData data = new SubtractVariableActionData();
        data.setFirstVariableName(FIRST);
        data.setSecondVariableName(SECOND);
        data.setId("id");

        SubtractVariableAction result = mapper.mapToBO(data);

        assertThat(result).isNotNull().isInstanceOf(SubtractVariableAction.class);
        assertThat(result.getFirstName()).isEqualTo(FIRST);
        assertThat(result.getSecondName()).isEqualTo(SECOND);
        assertThat(result.getId()).isEqualTo(data.getId());
    }
}

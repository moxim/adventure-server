package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.server.condition.Noun2Condition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Noun2ConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private GameContext gameContext;

    private Noun2ConditionMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new Noun2ConditionMapper(mapperSupporter, gameContext);
    }

    @Test
    void mapToBO_carriesTheNoun2TextAndId() {
        Noun2ConditionData data = new Noun2ConditionData();
        data.setId("noun2-1");
        data.setNoun2Text("machine");

        Noun2Condition result = mapper.mapToBO(data);

        assertThat(result.getId()).isEqualTo("noun2-1");
        assertThat(result.getNoun2()).isEqualTo("machine");
    }
}

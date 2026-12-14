package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

/**
 * Comprehensive unit tests for HereConditionMapper covering:
 * 1. Basic mapToBO conversion (HereConditionData → HereCondition)
 * 2. ID preservation during mapping
 * 3. Item resolution from AdventureConfig
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HereConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private GameContext gameContext;

    @Mock
    private Item mockItem;

    private HereConditionMapper mapper;
    private Map<String, Item> allItemsMap;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        mapper = new HereConditionMapper(mapperSupporter, gameContext);

        allItemsMap = new HashMap<>();
        when(mapperSupporter.requireMappedItem(anyString(), any())).thenAnswer(invocation -> {
            Item item = allItemsMap.get(invocation.getArgument(0, String.class));
            if (item == null) {
                throw new IllegalStateException("Unknown item id '%s'".formatted(
                        invocation.getArgument(0, String.class)));
            }
            return item;
        });
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts HereConditionData to HereCondition")
    void mapToBO_shouldConvertHereConditionDataToHereCondition() {
        // Given: HereConditionData with thing ID
        HereConditionData conditionData = new HereConditionData();
        conditionData.setId("here-condition-001");
        conditionData.setThingId("treasure-chest");

        when(mockItem.getId()).thenReturn("treasure-chest");
        allItemsMap.put("treasure-chest", mockItem);

        // When: mapping to business object
        HereCondition result = mapper.mapToBO(conditionData);

        // Then: HereCondition should be created with proper properties
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("here-condition-001");
        assertThat(result.getThing()).isEqualTo(mockItem);
    }

    @Test
    @DisplayName("Test 2: mapToBO - resolves thing from AdventureConfig")
    void mapToBO_shouldResolveThingFromAdventureConfig() {
        // Given: HereConditionData with specific thing ID
        HereConditionData conditionData = new HereConditionData();
        conditionData.setThingId("ancient-statue");

        Item ancientStatue = org.mockito.Mockito.mock(Item.class);
        when(ancientStatue.getId()).thenReturn("ancient-statue");
        allItemsMap.put("ancient-statue", ancientStatue);

        // When: mapping to business object
        HereCondition result = mapper.mapToBO(conditionData);

        // Then: correct thing should be resolved
        assertThat(result.getThing()).isEqualTo(ancientStatue);
        assertThat(result.getThing().getId()).isEqualTo("ancient-statue");
    }
}

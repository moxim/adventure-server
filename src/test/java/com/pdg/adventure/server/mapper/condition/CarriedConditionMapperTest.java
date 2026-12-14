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

import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

/**
 * Comprehensive unit tests for CarriedConditionMapper covering:
 * 1. Basic mapToBO conversion (CarriedConditionData → CarriedCondition)
 * 2. ID preservation during mapping
 * 3. Item resolution from AdventureConfig
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CarriedConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private GameContext gameContext;

    @Mock
    private Item mockItem;

    private CarriedConditionMapper mapper;
    private Map<String, Item> allItemsMap;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        mapper = new CarriedConditionMapper(mapperSupporter, gameContext);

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
    @DisplayName("Test 1: mapToBO - converts CarriedConditionData to CarriedCondition")
    void mapToBO_shouldConvertCarriedConditionDataToCarriedCondition() {
        // Given: CarriedConditionData with item ID
        CarriedConditionData conditionData = new CarriedConditionData();
        conditionData.setId("carried-condition-001");
        conditionData.setThingId("sword-item");

        when(mockItem.getId()).thenReturn("sword-item");
        allItemsMap.put("sword-item", mockItem);

        // When: mapping to business object
        CarriedCondition result = mapper.mapToBO(conditionData);

        // Then: CarriedCondition should be created with proper properties
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("carried-condition-001");
        assertThat(result.getItem()).isEqualTo(mockItem);
    }

    @Test
    @DisplayName("Test 2: mapToBO - resolves item from AdventureConfig")
    void mapToBO_shouldResolveItemFromAdventureConfig() {
        // Given: CarriedConditionData with specific item ID
        CarriedConditionData conditionData = new CarriedConditionData();
        conditionData.setThingId("magic-key");

        Item magicKey = org.mockito.Mockito.mock(Item.class);
        when(magicKey.getId()).thenReturn("magic-key");
        allItemsMap.put("magic-key", magicKey);

        // When: mapping to business object
        CarriedCondition result = mapper.mapToBO(conditionData);

        // Then: correct item should be resolved
        assertThat(result.getItem()).isEqualTo(magicKey);
        assertThat(result.getItem().getId()).isEqualTo("magic-key");
    }
}

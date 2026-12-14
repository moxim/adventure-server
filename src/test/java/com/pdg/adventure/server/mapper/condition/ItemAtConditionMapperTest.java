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

import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.server.condition.ItemAtCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ItemAtConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private Item mockItem;

    @Mock
    private Location mockLocation;

    private ItemAtConditionMapper mapper;
    private Map<String, Item> allItemsMap;
    private Map<String, Location> allLocationsMap;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        mapper = new ItemAtConditionMapper(mapperSupporter);

        allItemsMap = new HashMap<>();
        allLocationsMap = new HashMap<>();
        when(mapperSupporter.requireMappedItem(anyString(), any())).thenAnswer(invocation -> {
            Item item = allItemsMap.get(invocation.getArgument(0, String.class));
            if (item == null) {
                throw new IllegalStateException("Unknown item id '%s'".formatted(
                        invocation.getArgument(0, String.class)));
            }
            return item;
        });
        when(mapperSupporter.requireMappedLocation(anyString(), any())).thenAnswer(invocation -> {
            Location location = allLocationsMap.get(invocation.getArgument(0, String.class));
            if (location == null) {
                throw new IllegalStateException("Unknown location id '%s'".formatted(
                        invocation.getArgument(0, String.class)));
            }
            return location;
        });
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts ItemAtConditionData to ItemAtCondition")
    void mapToBO_shouldConvertItemAtConditionDataToItemAtCondition() {
        ItemAtConditionData data = new ItemAtConditionData();
        data.setId("itemAt-001");
        data.setThingId("golden-key");
        data.setLocationId("treasure-room");

        when(mockItem.getId()).thenReturn("golden-key");
        when(mockLocation.getId()).thenReturn("treasure-room");
        allItemsMap.put("golden-key", mockItem);
        allLocationsMap.put("treasure-room", mockLocation);

        ItemAtCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("itemAt-001");
        assertThat(result.getThing()).isEqualTo(mockItem);
        assertThat(result.getLocation()).isEqualTo(mockLocation);
    }

    @Test
    @DisplayName("Test 2: mapToBO - resolves both item and location from AdventureConfig")
    void mapToBO_shouldResolveBothItemAndLocationFromAdventureConfig() {
        ItemAtConditionData data = new ItemAtConditionData();
        data.setThingId("silver-sword");
        data.setLocationId("armoury");

        Item silverSword = org.mockito.Mockito.mock(Item.class);
        Location armoury = org.mockito.Mockito.mock(Location.class);
        allItemsMap.put("silver-sword", silverSword);
        allLocationsMap.put("armoury", armoury);

        ItemAtCondition result = mapper.mapToBO(data);

        assertThat(result.getThing()).isEqualTo(silverSword);
        assertThat(result.getLocation()).isEqualTo(armoury);
    }
}

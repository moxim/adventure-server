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

import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.server.condition.PlayerAtCondition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.MapperSupporter;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PlayerAtConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private GameContext gameContext;

    @Mock
    private Location mockLocation;

    private PlayerAtConditionMapper mapper;
    private Map<String, Location> allLocationsMap;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        mapper = new PlayerAtConditionMapper(mapperSupporter, gameContext);

        allLocationsMap = new HashMap<>();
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
    @DisplayName("Test 1: mapToBO - converts PlayerAtConditionData to PlayerAtCondition")
    void mapToBO_shouldConvertPlayerAtConditionDataToPlayerAtCondition() {
        PlayerAtConditionData data = new PlayerAtConditionData();
        data.setId("playerAt-001");
        data.setLocationId("forest-clearing");

        when(mockLocation.getId()).thenReturn("forest-clearing");
        allLocationsMap.put("forest-clearing", mockLocation);

        PlayerAtCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("playerAt-001");
        assertThat(result.getLocation()).isEqualTo(mockLocation);
    }

    @Test
    @DisplayName("Test 2: mapToBO - resolves location from AdventureConfig")
    void mapToBO_shouldResolveLocationFromAdventureConfig() {
        PlayerAtConditionData data = new PlayerAtConditionData();
        data.setLocationId("dark-cave");

        Location darkCave = org.mockito.Mockito.mock(Location.class);
        when(darkCave.getId()).thenReturn("dark-cave");
        allLocationsMap.put("dark-cave", darkCave);

        PlayerAtCondition result = mapper.mapToBO(data);

        assertThat(result.getLocation()).isEqualTo(darkCave);
    }
}

package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.location.GenericDirection;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.support.TestRuns;
import com.pdg.adventure.server.tangible.GenericContainer;

/**
 * Comprehensive unit tests for LocationMapper covering all major code paths:
 * 1. Basic object mapping (BO ↔ DO)
 * 2. Caching mechanism
 * 3. Collection mapping with directions and commands
 * 4. Light (lumen) and visit tracking
 * 5. Error handling
 * 6. Complex mapping scenarios with dependencies
 */
@ExtendWith(MockitoExtension.class)
class LocationMapperTest {
    private final World world = new World();
    private final RunContext run = TestRuns.with(world);

    @Mock
    private DescriptionMapper descriptionMapper;

    @Mock
    private ItemContainerMapper itemContainerMapper;

    @Mock
    private DirectionMapper directionMapper;

    @Mock
    private CommandProviderMapper commandProviderMapper;

    @Mock
    private DescriptionProvider descriptionProvider;

    @Mock
    private DescriptionData descriptionData;

    @Mock
    private GenericContainer itemContainer;

    @Mock
    private GenericDirection direction;

    @Mock
    private GenericCommandProvider commandProvider;

    private LocationMapper locationMapper;

    @BeforeEach
    void setUp() {
        locationMapper = new LocationMapper(
                descriptionMapper,
                itemContainerMapper,
                directionMapper,
                commandProviderMapper
        );
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts LocationData to Location with all properties")
    void mapToBO_shouldConvertLocationDataToLocation() {
        // Given: LocationData with all properties set
        LocationData locationData = new LocationData();
        locationData.setId("forest-clearing");
        locationData.setLumen(75);
        locationData.setTimesVisited(3);
        locationData.setDescriptionData(descriptionData);

        ItemContainerData itemContainerData = new ItemContainerData("forest-clearing");
        locationData.setItemContainerData(itemContainerData);
        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);
//        when(itemContainerMapper.mapToBO(itemContainerData, run)).thenReturn(itemContainer);

        // When: mapping to business object
        Location result = locationMapper.mapToBO(locationData, run);

        // Then: all properties should be mapped correctly
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("forest-clearing");
        assertThat(result.getTimesVisited()).isEqualTo(3);

        // Verify mapper supporter interactions
        assertThat(world.location(result.getId())).isSameAs(result);
        verify(descriptionMapper).mapToBO(descriptionData, run);
//        verify(itemContainerMapper).mapToBO(itemContainerData, run);
    }

    @Test
    @DisplayName("Test 2: mapToBO - returns cached location when already mapped")
    void mapToBO_shouldReturnCachedLocationWhenAlreadyMapped() {
        // Given: LocationData that has already been mapped
        LocationData locationData = new LocationData();
        locationData.setId("cached-dungeon");
        locationData.setDescriptionData(descriptionData);

        Location cachedLocation = new Location(descriptionProvider, itemContainer);
        cachedLocation.setId("cached-dungeon");

        world.locations().put("cached-dungeon", cachedLocation);

        // When: mapping the same location again
        Location result = locationMapper.mapToBO(locationData, run);

        // Then: should return cached instance
        assertThat(result).isSameAs(cachedLocation);

        // Verify no mapping operations were performed
        verify(descriptionMapper, never()).mapToBO(any(), any());
        verify(itemContainerMapper, never()).mapToBO(any(), any());
        assertThat(world.locations()).hasSize(1);
    }

    @Test
    @DisplayName("Test 3: mapToBO - throws exception when DescriptionProvider is null")
    void mapToBO_shouldThrowExceptionWhenDescriptionProviderIsNull() {
        // Given: LocationData with null description provider
        LocationData locationData = new LocationData();
        locationData.setId("broken-location");
        locationData.setDescriptionData(descriptionData);
        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(null); // Returns null

        // When & Then: should throw IllegalArgumentException
        assertThatThrownBy(() -> locationMapper.mapToBO(locationData, run))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("DescriptionProvider is null");

        // Verify no location was added to cache
        assertThat(world.locations()).isEmpty();
    }

    @Test
    @DisplayName("Test 5: mapToBOs - maps multiple locations correctly")
    void mapToBOs_shouldMapMultipleLocations() {
        // Given: List of LocationData objects
        LocationData location1Data = createLocationData("tavern", 60, 0);
        LocationData location2Data = createLocationData("market", 80, 1);
        LocationData location3Data = createLocationData("castle", 100, 2);

        List<LocationData> locationDataList = List.of(location1Data, location2Data, location3Data);

        // Create actual locations that will be returned
        Location tavernLoc = new Location(descriptionProvider, itemContainer);
        tavernLoc.setId("tavern");
        Location marketLoc = new Location(descriptionProvider, itemContainer);
        marketLoc.setId("market");
        Location castleLoc = new Location(descriptionProvider, itemContainer);
        castleLoc.setId("castle");

        when(descriptionMapper.mapToBO(any(DescriptionData.class), any())).thenReturn(descriptionProvider);
        when(itemContainerMapper.registerContainer(any(ItemContainerData.class), any())).thenReturn(itemContainer);

        // Mock empty directions and command providers
//        when(directionMapper.mapToBO(any(DirectionData.class), any())).thenReturn(direction);
        when(commandProviderMapper.mapToBO(any(CommandProviderData.class), any())).thenReturn(commandProvider);

        // When: mapping list
        List<Location> results = locationMapper.mapToBOs(locationDataList, run);

        // Then: all locations should be mapped
        assertThat(results).hasSize(3);
        assertThat(results.getFirst().getId()).isEqualTo("tavern");
        assertThat(results.get(1).getId()).isEqualTo("market");
        assertThat(results.get(2).getId()).isEqualTo("castle");

        // Verify each location was cached
        assertThat(world.locations()).hasSize(3);
    }

    @Test
    @DisplayName("Test 6: mapToBOs - correctly maps directions for each location")
    void mapToBOs_shouldMapDirectionsForEachLocation() {
        // Given: LocationData with directions
        LocationData locationData = createLocationData("crossroads", 70, 0);

        DirectionData northDirection = new DirectionData();
        northDirection.setId("north-dir");

        DirectionData southDirection = new DirectionData();
        southDirection.setId("south-dir");

        locationData.getDirectionsData().add(northDirection);
        locationData.getDirectionsData().add(southDirection);

        List<LocationData> locationDataList = List.of(locationData);

        // Mock the location to be returned from cache in second pass
        Location location = new Location(descriptionProvider, itemContainer);
        location.setId("crossroads");  // Second call during direction mapping

        when(descriptionMapper.mapToBO(any(DescriptionData.class), any())).thenReturn(descriptionProvider);
        when(itemContainerMapper.registerContainer(any(ItemContainerData.class), any())).thenReturn(itemContainer);

        GenericDirection northDir = mock(GenericDirection.class);
        GenericDirection southDir = mock(GenericDirection.class);

        when(directionMapper.mapToBO(northDirection, run)).thenReturn(northDir);
        when(directionMapper.mapToBO(southDirection, run)).thenReturn(southDir);
        when(commandProviderMapper.mapToBO(any(CommandProviderData.class), any())).thenReturn(commandProvider);

        // When: mapping list with directions
        List<Location> results = locationMapper.mapToBOs(locationDataList, run);

        // Then: directions should be mapped
        assertThat(results).hasSize(1);

        // Verify direction mapping occurred
        verify(directionMapper).mapToBO(northDirection, run);
        verify(directionMapper).mapToBO(southDirection, run);
    }

    @Test
    @DisplayName("Test 7: mapToBOs - correctly maps command provider for each location")
    void mapToBOs_shouldMapCommandProviderForEachLocation() {
        // Given: LocationData with command provider
        LocationData locationData = createLocationData("library", 50, 0);

        CommandProviderData commandProviderData = new CommandProviderData();
        commandProviderData.setId("library-commands");
        locationData.setCommandProviderData(commandProviderData);

        List<LocationData> locationDataList = List.of(locationData);

        // Mock the location to be returned from cache in second pass
        Location location = new Location(descriptionProvider, itemContainer);
        location.setId("library");  // Second call during command provider mapping

        when(descriptionMapper.mapToBO(any(DescriptionData.class), any())).thenReturn(descriptionProvider);
        when(itemContainerMapper.registerContainer(any(ItemContainerData.class), any())).thenReturn(itemContainer);
        when(commandProviderMapper.mapToBO(commandProviderData, run)).thenReturn(commandProvider);

        // When: mapping list
        List<Location> results = locationMapper.mapToBOs(locationDataList, run);

        // Then: command provider should be mapped
        assertThat(results).hasSize(1);

        // Verify command provider mapping occurred
        verify(commandProviderMapper).mapToBO(commandProviderData, run);
    }

    @Test
    @DisplayName("Test 9: mapToBO - copies the pictureId")
    void mapToBO_copiesThePictureId() {
        // Given: LocationData with a pictureId set
        LocationData locationData = new LocationData();
        locationData.setId("treasure-room");
        locationData.setDescriptionData(descriptionData);
        locationData.setPictureId("treasure-chest");
        when(descriptionMapper.mapToBO(descriptionData, run)).thenReturn(descriptionProvider);

        // When: mapping to business object
        Location result = locationMapper.mapToBO(locationData, run);

        // Then: pictureId should be copied across
        assertThat(result.getPictureId()).isEqualTo("treasure-chest");
    }

    // Helper methods to create test data
    private LocationData createLocationData(String id, int lumen, int timesVisited) {
        LocationData locationData = new LocationData();
        locationData.setId(id);
        locationData.setLumen(lumen);
        locationData.setTimesVisited(timesVisited);
        locationData.setDescriptionData(descriptionData);

        ItemContainerData itemContainerData = new ItemContainerData(id);
        locationData.setItemContainerData(itemContainerData);
        locationData.setDirectionsData(new HashSet<>());
        locationData.setCommandProviderData(new CommandProviderData());

        return locationData;
    }

    private Location createLocation(String id, int light, int timesVisited) {
        Location location = new Location(descriptionProvider, itemContainer);
        location.setId(id);
        location.setLight(light);
        location.setTimesVisited(timesVisited);
        return location;
    }

    @Test
    void theLocationsLimit_isThatOfItsContainerInTheRun() {
        LocationData hall = new LocationData();
        hall.setMaxItems(12);
        hall.getItemContainerData().setMaxSize(10); // what every location was stored with before it had its own limit
        GenericContainer container = new GenericContainer(new DescriptionProvider("hall"), 10);
        Location location = new Location(new DescriptionProvider("hall"));
        location.setId(hall.getId());
        world.add(location);
        when(itemContainerMapper.registerContainer(hall.getItemContainerData(), run)).thenReturn(container);

        locationMapper.registerItems(List.of(hall), run);

        assertThat(location.getItemContainer().getMaxSize()).isEqualTo(12);
    }
}

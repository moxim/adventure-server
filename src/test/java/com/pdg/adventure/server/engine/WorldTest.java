package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

class WorldTest {

    private final World world = new World();

    private static TakeActionData referrer() {
        TakeActionData data = new TakeActionData();
        data.setId("a1");
        return data;
    }

    @Test
    void requireItemNamesTheBrokenReference() {
        assertThatThrownBy(() -> world.requireItem("lamp", referrer()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unknown item id 'lamp' referenced by TakeActionData 'a1'. Known item ids: []");
    }

    @Test
    void requireLocationNamesTheBrokenReference() {
        assertThatThrownBy(() -> world.requireLocation("hall", referrer()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unknown location id 'hall' referenced by TakeActionData 'a1'. Known location ids: []");
    }

    @Test
    void requireContainerNamesTheBrokenReference() {
        assertThatThrownBy(() -> world.requireContainer("box", referrer()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unknown container id 'box' referenced by TakeActionData 'a1'. Known container ids: []");
    }

    @Test
    void addRegistersById() {
        Container pocket = new GenericContainer(new DescriptionProvider("pocket"), 5);
        pocket.setId("pocket");
        Location hall = new Location(new DescriptionProvider("hall"), pocket);
        hall.setId("hall");
        Item lamp = new Item(new DescriptionProvider("lamp"), true);
        lamp.setId("lamp");

        world.add(hall);
        world.add(lamp);
        world.add(pocket);

        assertThat(world.location("hall")).isSameAs(hall);
        assertThat(world.requireLocation("hall", referrer())).isSameAs(hall);
        assertThat(world.item("lamp")).isSameAs(lamp);
        assertThat(world.requireItem("lamp", referrer())).isSameAs(lamp);
        assertThat(world.container("pocket")).isSameAs(pocket);
        assertThat(world.requireContainer("pocket", referrer())).isSameAs(pocket);
    }

    @Test
    void lookupOfAnUnknownIdIsNull() {
        assertThat(world.location("x")).isNull();
        assertThat(world.item("x")).isNull();
        assertThat(world.container("x")).isNull();
    }
}

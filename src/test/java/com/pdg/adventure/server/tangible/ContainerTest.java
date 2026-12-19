package com.pdg.adventure.server.tangible;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.testhelper.TestSupporter;

class ContainerTest {
    private static final int CONTAINER_MAX_SIZE = 3;
    private static final DescriptionProvider descriptionProvider = new DescriptionProvider("box");
    private final Container sut = new GenericContainer(descriptionProvider, CONTAINER_MAX_SIZE);

    @Test
    void testCreation() {
        // given

        // when

        // then
        assertThat(sut.getContents()).isEmpty();
        assertThat(sut.getSize()).isZero();
        assertThat(sut.getMaxSize()).isEqualTo(CONTAINER_MAX_SIZE);
    }

    @Test
    void aNewContainerHasNoWeightLimit_andCarriesNothing() {
        assertThat(sut.getMaxWeight()).isEqualTo(Integer.MAX_VALUE);
        assertThat(sut.getCarriedWeight()).isZero();
    }

    @Test
    void carriedWeight_sumsTheWeightOfTheContents() {
        Item heavy = new Item(descriptionProvider, true);
        heavy.setWeight(7);
        Item light = new Item(descriptionProvider, true);
        light.setWeight(0);
        Item normal = new Item(descriptionProvider, true); // default weight 1
        sut.add(heavy);
        sut.add(light);
        sut.add(normal);

        assertThat(sut.getCarriedWeight()).isEqualTo(8);
    }

    @Test
    void cannotPutAnyItemIntoContainer() {
        // given

        // when
        ExecutionResult result = sut.add(new Item(descriptionProvider, false));

        // then
        assertThat(result.getResultMessage()).contains("can't put");
    }

    @Test
    void checkContainerMaxed() {
        // given

        // when
        sut.add(new Item(descriptionProvider, true));
        sut.add(new Item(descriptionProvider, true));
        sut.add(new Item(descriptionProvider, true));

        // then
        assertThat(sut.getSize()).isEqualTo(3);
    }

    @Test
    void cannotItemWhenContainerFull() {
        // given
        sut.add(new Item(descriptionProvider, true));
        sut.add(new Item(descriptionProvider, true));
        sut.add(new Item(descriptionProvider, true));

        // when
        ExecutionResult result = sut.add(new Item(descriptionProvider, true));

        // then
        assertThat(result.getResultMessage()).contains("is full");
    }

    @Test
    void cannotRemoveMissingItem() {
        // given

        // when
        ExecutionResult result = sut.remove(new Item(descriptionProvider, true));

        // then
        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
    }

    @Test
    void canRemovePresentItem() {
        // given
        Item item = new Item(descriptionProvider, true);

        // when
        sut.add(item);

        // then
        assertThat(TestSupporter.removeItemToBoolean(sut, item)).isTrue();
    }

    @Test
    void containsReportsPresentItem() {
        // given
        Item item = new Item(descriptionProvider, true);
        sut.add(item);

        // when

        // then
        assertThat(sut.contains(item)).isTrue();
    }

    @Test
    void doesNotContainDifferentItemWithSameDescription() {
        // given: two distinct items sharing the same description ("box")
        Item carried = new Item(descriptionProvider, true);
        Item other = new Item(descriptionProvider, true);
        sut.add(carried);

        // when

        // then
        assertThat(sut.contains(other)).isFalse();
    }

    @Test
    void cannotAddPresentItem() {
        // given
        Item item = new Item(descriptionProvider, true);
        sut.add(item);

        // when
        ExecutionResult result = sut.add(item);

        // then
        assertThat(result.getResultMessage()).contains("already in the");
    }

    @Test
    void place_takesAThingThatCannotBePickedUp() {
        Item statue = new Item(new DescriptionProvider("statue"), false);

        assertThat(sut.place(statue).getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);

        assertThat(sut.getContents()).containsExactly(statue);
        assertThat(statue.getParentContainer()).isSameAs(sut);
    }

    @Test
    void add_stillRefusesIt() {
        Item statue = new Item(new DescriptionProvider("statue"), false);

        assertThat(sut.add(statue).getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);

        assertThat(sut.getContents()).isEmpty();
    }

    @Test
    void place_refusesWhenFull() {
        sut.setMaxSize(0);

        ExecutionResult result = sut.place(new Item(descriptionProvider, false));

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).contains("is full");
    }

    @Test
    void place_refusesAContainerInsideItself() {
        GenericContainer bag = new GenericContainer(new DescriptionProvider("bag"), 10, true);
        GenericContainer purse = new GenericContainer(new DescriptionProvider("purse"), 10, true);
        bag.add(purse);

        ExecutionResult result = purse.place(bag);

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).contains("can't put");
        assertThat(purse.getContents()).isEmpty();
    }
}

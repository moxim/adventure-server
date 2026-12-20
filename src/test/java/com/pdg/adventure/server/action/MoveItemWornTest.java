package com.pdg.adventure.server.action;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/** What is worn is worn by whoever has it in the pocket: a thing that goes elsewhere is not worn any more. */
class MoveItemWornTest {

    private final GenericContainer pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
    private final GenericContainer bag = new GenericContainer(new DescriptionProvider("bag"), 10, true);
    private final Item coat = new Item(new DescriptionProvider("coat"), true);

    @BeforeEach
    void setUp() {
        pocket.add(coat);
        coat.setIsWearable(true);
        coat.setIsWorn(true);
    }

    @Test
    void movedElsewhere_isNoLongerWorn() {
        ExecutionResult result = new MoveItemAction(coat, bag).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(bag.getContents()).containsExactly(coat);
        assertThat(coat.isWorn()).isFalse();
    }

    @Test
    void refused_staysWorn() {
        bag.setMaxSize(0);

        ExecutionResult result = new MoveItemAction(coat, bag).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(pocket.getContents()).containsExactly(coat);
        assertThat(coat.isWorn()).isTrue();
    }

    @Test
    void movedToWhereItIs_staysWorn() {
        ExecutionResult result = new MoveItemAction(coat, pocket).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(coat.isWorn()).isTrue();
    }
}

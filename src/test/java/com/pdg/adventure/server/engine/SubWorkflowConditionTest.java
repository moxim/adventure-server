package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.action.CallAction;
import com.pdg.adventure.server.action.DropAction;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/**
 * A Workflow II entry calls a sub-workflow whose entry drops the pearl only while it is carried (the pirate's pearl in
 * the demo). Real condition, real action: DROP itself does not check that the item is carried.
 */
class SubWorkflowConditionTest {

    private GameContext gameContext;
    private GenericContainer pocket;
    private GenericContainer here;
    private GenericContainer elsewhere;
    private Item pearl;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        here = new GenericContainer(new DescriptionProvider("deck items"), 10);
        elsewhere = new GenericContainer(new DescriptionProvider("cabin items"), 10);
        gameContext.setPocket(pocket);
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("deck"), here));
        pearl = new Item(new DescriptionProvider("pearl"), true);

        Workflow workflow = gameContext.setUpWorkflows();
        GenericCommandDescription dropAnything = new GenericCommandDescription("drop", "", VocabularyData.WILDCARD_NOUN);
        GenericCommand dropThePearl = new GenericCommand(dropAnything,
                new DropAction(pearl, new ContainerSupplier(() -> gameContext.getCurrentLocation().getItemContainer())));
        dropThePearl.addPreCondition(new CarriedCondition(pearl, gameContext));
        workflow.addSubWorkflowEntry("pearl", dropAnything, dropThePearl);

        GenericCommandDescription dropPearl = new GenericCommandDescription("drop", "", "pearl");
        workflow.addWorkflowTwoEntry(dropPearl, new GenericCommand(dropPearl, new CallAction("pearl", gameContext)));
    }

    @Test
    void aCarriedPearl_isDropped() {
        pocket.add(pearl);

        gameContext.runWorkflowTwo();

        assertThat(here.contains(pearl)).isTrue();
        assertThat(pocket.contains(pearl)).isFalse();
    }

    @Test
    void aPearlThatIsNotCarried_staysWhereItIs() {
        elsewhere.add(pearl);

        gameContext.runWorkflowTwo();

        assertThat(elsewhere.contains(pearl)).isTrue();
        assertThat(here.contains(pearl)).isFalse();
    }
}

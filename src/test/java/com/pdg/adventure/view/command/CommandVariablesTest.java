package com.pdg.adventure.view.command;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;

/** The variables a command creates: those its Set Variable and Random actions write to, with their start values. */
class CommandVariablesTest {

    @Test
    void definesSetAndRandomVariables() {
        CommandData command = new CommandData(new CommandDescriptionData());
        command.addAction(new SetVariableActionData("score", 5));
        RandomActionData dice = new RandomActionData();
        dice.setVariableName("dice");
        command.addAction(dice);
        command.addAction(new SetVariableActionData("score", 7));
        command.addAction(new SetVariableActionData(" ", 1));
        command.addAction(new SetVariableActionData(null, 1));

        assertThat(CommandVariables.definedBy(command)).containsExactly(
                org.assertj.core.api.Assertions.entry("score", 5), org.assertj.core.api.Assertions.entry("dice", 0));
    }
}

package com.pdg.adventure.view.variable;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.AddVariableActionData;
import com.pdg.adventure.model.action.DecrementVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariableActionData;
import com.pdg.adventure.model.action.IncrementVariableActionData;
import com.pdg.adventure.model.action.PrintActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.action.SubtractVariableActionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.variable.VariableUsageTracker.VariableUsage;

/** A variable is used wherever an action or a precondition names it, in any place a command can live. */
class VariableUsageTrackerTest {

    private VocabularyData vocabulary;
    private ItemData lamp;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        lamp = TestSupporter.createItem("lamp", "lamp", vocabulary);
        LocationData hall = TestSupporter.createLocation("hall", lamp);
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);
    }

    @ParameterizedTest
    @CsvSource({"SET, Set Variable Action", "INCREMENT, Increment Variable Action",
                "DECREMENT, Decrement Variable Action", "ADD_FIRST, Add Variable Action",
                "ADD_SECOND, Add Variable Action", "SUBTRACT_FIRST, Subtract Variable Action",
                "SUBTRACT_SECOND, Subtract Variable Action", "RANDOM, Random Action", "PRINT, Print Action",
                "DIAGNOSE, Diagnose Variable Action"})
    void anActionNamingTheVariable_isAUsage(String aKind, String anExpectedType) {
        adventure.getWorkflowData().getInterceptorCommands().add(commandWith(actionNaming(aKind, "score")));

        assertThat(usagesOf("score")).singleElement().satisfies(usage -> {
            assertThat(usage.usageType()).isEqualTo(anExpectedType);
            assertThat(usage.getDisplayText()).contains("Response", "Action #1").doesNotContain("null");
        });
    }

    @ParameterizedTest
    @CsvSource({"EQUALS, Equals Condition", "GREATER, Greater Than Condition", "LESS, Less Than Condition",
                "SAME_ONE, Same Condition", "SAME_TWO, Same Condition"})
    void aConditionNamingTheVariable_isAUsage(String aKind, String anExpectedType) {
        adventure.getWorkflowData().getCommands().add(commandWithCondition(conditionNaming(aKind, "score")));

        assertThat(usagesOf("score")).singleElement().satisfies(usage -> {
            assertThat(usage.usageType()).isEqualTo(anExpectedType);
            assertThat(usage.getDisplayText()).contains("Workflow II entry", "Condition #1");
        });
    }

    @Test
    void aConditionInsideNot_isAUsage() {
        NotConditionData not = new NotConditionData();
        not.setPreCondition(conditionNaming("EQUALS", "score"));
        adventure.getWorkflowData().getCommands().add(commandWithCondition(not));

        assertThat(usagesOf("score")).hasSize(1);
    }

    @Test
    void aCommandOfAnItemInTheLocationAndInThePocket_isAUsage() {
        lamp.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(actionNaming("SET", "score"))));
        ItemData coin = TestSupporter.createItem("coin", "coin", vocabulary);
        coin.setCommandProviderData(TestSupporter.createCommandProvider("chain2", commandWith(actionNaming("SET", "score"))));
        adventure.getPlayerPocket().getItems().add(coin);

        assertThat(usagesOf("score")).extracting(VariableUsage::getDisplayText)
                .anySatisfy(text -> assertThat(text).contains("Item 'a lamp' in 'hall'"))
                .anySatisfy(text -> assertThat(text).contains("Item 'a coin' (in pocket)"));
    }

    @Test
    void anotherVariable_isNoUsage() {
        adventure.getWorkflowData().getCommands().add(commandWith(actionNaming("SET", "lives")));

        assertThat(usagesOf("score")).isEmpty();
    }

    @Test
    void allUsages_groupsEveryNamedVariable() {
        adventure.getWorkflowData().getCommands().add(commandWith(actionNaming("SET", "score")));
        adventure.getWorkflowData().getCommands().add(commandWithCondition(conditionNaming("SAME_ONE", "lives")));

        Map<String, List<VariableUsage>> all = VariableUsageTracker.findAllUsages(adventure);

        assertThat(all).containsOnlyKeys("score", "lives", "lives2");
        assertThat(all.get("lives")).hasSize(1);
    }

    @Test
    void aNullAdventureOrName_findsNothing() {
        assertThat(VariableUsageTracker.findVariableUsages(null, "score")).isEmpty();
        assertThat(VariableUsageTracker.findVariableUsages(adventure, null)).isEmpty();
        assertThat(VariableUsageTracker.findAllUsages(null)).isEmpty();
    }

    private List<VariableUsage> usagesOf(String aName) {
        return VariableUsageTracker.findVariableUsages(adventure, aName);
    }

    private CommandData commandWith(ActionData anAction) {
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.addAction(anAction);
        return command;
    }

    private CommandData commandWithCondition(PreConditionData aCondition) {
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.getPreConditions().add(aCondition);
        return command;
    }

    private static ActionData actionNaming(String aKind, String aName) {
        return switch (aKind) {
            case "SET" -> {
                yield new SetVariableActionData(aName, 1);
            }
            case "INCREMENT" -> {
                IncrementVariableActionData action = new IncrementVariableActionData();
                action.setVariableName(aName);
                yield action;
            }
            case "DECREMENT" -> {
                DecrementVariableActionData action = new DecrementVariableActionData();
                action.setVariableName(aName);
                yield action;
            }
            case "ADD_FIRST", "ADD_SECOND" -> {
                AddVariableActionData action = new AddVariableActionData();
                if (aKind.equals("ADD_FIRST")) {
                    action.setFirstVariableName(aName);
                } else {
                    action.setSecondVariableName(aName);
                }
                yield action;
            }
            case "SUBTRACT_FIRST", "SUBTRACT_SECOND" -> {
                SubtractVariableActionData action = new SubtractVariableActionData();
                if (aKind.equals("SUBTRACT_FIRST")) {
                    action.setFirstVariableName(aName);
                } else {
                    action.setSecondVariableName(aName);
                }
                yield action;
            }
            case "RANDOM" -> {
                RandomActionData action = new RandomActionData();
                action.setVariableName(aName);
                yield action;
            }
            case "PRINT" -> {
                PrintActionData action = new PrintActionData();
                action.setVariableName(aName);
                yield action;
            }
            default -> {
                DiagnoseVariableActionData action = new DiagnoseVariableActionData();
                action.setVariableName(aName);
                yield action;
            }
        };
    }

    private static PreConditionData conditionNaming(String aKind, String aName) {
        return switch (aKind) {
            case "EQUALS" -> {
                EqualsConditionData condition = new EqualsConditionData();
                condition.setVariableName(aName);
                yield condition;
            }
            case "GREATER" -> {
                GreaterThanConditionData condition = new GreaterThanConditionData();
                condition.setVariableName(aName);
                yield condition;
            }
            case "LESS" -> {
                LessThanConditionData condition = new LessThanConditionData();
                condition.setVariableName(aName);
                yield condition;
            }
            default -> {
                SameConditionData condition = new SameConditionData();
                if (aKind.equals("SAME_ONE")) {
                    condition.setFirstVariableName(aName);
                    condition.setSecondVariableName("lives2");
                } else {
                    condition.setSecondVariableName(aName);
                }
                yield condition;
            }
        };
    }

    @Test
    void anActionInAnOrder_isAUsage() {
        lamp.setOrdersData(TestSupporter.createCommandProvider("chain", commandWith(actionNaming("SET", "score"))));

        assertThat(VariableUsageTracker.findVariableUsages(adventure, "score")).hasSize(1);
    }
}

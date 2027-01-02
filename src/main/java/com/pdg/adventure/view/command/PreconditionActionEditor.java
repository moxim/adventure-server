package com.pdg.adventure.view.command;

import com.vaadin.flow.component.html.NativeLabel;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.view.command.action.ActionListEditor;
import com.pdg.adventure.view.command.condition.ConditionListEditor;

public class PreconditionActionEditor extends VerticalLayout {
    private final ConditionListEditor conditionListEditor;
    private final ActionListEditor actionListEditor;

    public PreconditionActionEditor(AdventureData adventureData) {
        this(adventureData, false, true);
    }

    /**
     * @param forWorkflowTwo    whether CLICKED and TIMEOUT can be added: for Workflow II and sub-workflows
     * @param isForTypedCommand whether Do All can be added: everywhere but in Workflow I and II
     */
    public PreconditionActionEditor(AdventureData adventureData, boolean forWorkflowTwo, boolean isForTypedCommand) {
        conditionListEditor = new ConditionListEditor(adventureData, forWorkflowTwo);
        actionListEditor = new ActionListEditor(adventureData, isForTypedCommand);

        VerticalLayout preconditionsSection = new VerticalLayout(new NativeLabel("Preconditions"), conditionListEditor);
        VerticalLayout actionsSection = new VerticalLayout(new NativeLabel("Actions"), actionListEditor);

        HorizontalLayout hl = new HorizontalLayout(preconditionsSection, actionsSection);

        setPadding(false);
        add(hl);
    }

    public void setCommand(CommandData commandData) {
        conditionListEditor.setConditions(commandData.getPreConditions());
        actionListEditor.setActions(commandData.getActions());
    }

    /**
     * Gives the command copies of the rows, as the author may go on editing them: after a failed save, a later edit
     * must wait for the next save too.
     */
    public void saveToCommand(CommandData commandData) {
        commandData.setPreConditions(copiesOf(conditionListEditor.getConditions()));
        commandData.setActions(copiesOf(actionListEditor.getActions()));
    }

    private static <T> List<T> copiesOf(List<T> someRows) {
        return someRows.stream().map(EditingCopy::of).collect(Collectors.toCollection(ArrayList::new));
    }

    /** Validates the conditions and the actions, marking the invalid fields of all of them. */
    public boolean validate() {
        boolean conditionsValid = conditionListEditor.validate();
        boolean actionsValid = actionListEditor.validate();
        return conditionsValid && actionsValid;
    }

    /** Wire a single change callback to both editors so the host view can track dirtiness. */
    public void setOnChange(Runnable onChange) {
        conditionListEditor.setOnChange(onChange);
        actionListEditor.setOnChange(onChange);
    }
}

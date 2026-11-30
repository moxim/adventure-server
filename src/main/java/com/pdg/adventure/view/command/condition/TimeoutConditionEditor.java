package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.html.Span;

import com.pdg.adventure.model.condition.TimeoutConditionData;

@AutoRegisterConditionEditor
public class TimeoutConditionEditor extends ConditionEditorComponent<TimeoutConditionData> {

    public TimeoutConditionEditor(TimeoutConditionData conditionData) {
        super(conditionData);
    }

    @Override
    protected void buildUI() {
        Span description = new Span("Succeeds only while the Processes run because the player did nothing in time "
                                    + "(see the Time action).");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");
        add(description);
    }

    @Override
    public boolean validate() {
        return true;
    }

    @Override
    public String getConditionSummary() {
        return "timeout";
    }
}

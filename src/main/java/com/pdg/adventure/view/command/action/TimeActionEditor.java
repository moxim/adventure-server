package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.IntegerField;

import com.pdg.adventure.model.action.TimeActionData;
import com.pdg.adventure.server.engine.InputTimeout;

/** How long the game waits for the player before it moves on by itself; 0 switches that off. */
@AutoRegisterActionEditor
public class TimeActionEditor extends ActionEditorComponent<TimeActionData> {
    private static final int MIN_SECONDS = 0;

    private IntegerField secondsField;
    private Checkbox onlyWhileNothingTyped;

    public TimeActionEditor(TimeActionData actionData) {
        super(actionData);
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("Time Action");
        Span description = new Span("When the player does nothing for this many seconds, the game says "
                                    + "\"Time passes...\" and runs the Processes again.");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        secondsField = new IntegerField("Seconds");
        secondsField.setMin(MIN_SECONDS);
        secondsField.setMax(InputTimeout.MAX_SECONDS);
        secondsField.setStep(1);
        secondsField.setStepButtonsVisible(true);
        secondsField.setRequired(true);
        secondsField.setHelperText("0 switches the timeout off");
        secondsField.setValue(actionData.getSeconds());
        secondsField.addValueChangeListener(e -> actionData.setSeconds(e.getValue()));

        onlyWhileNothingTyped = new Checkbox("Only while nothing has been typed");
        onlyWhileNothingTyped.setValue(actionData.isOnlyWhileNothingTyped());
        onlyWhileNothingTyped.addValueChangeListener(e -> actionData.setOnlyWhileNothingTyped(e.getValue()));

        Span unchecked = new Span("Unchecked: every key press starts the countdown again, also in the middle of a line.");
        unchecked.getStyle().set("color", "var(--lumo-secondary-text-color)");

        add(title, description, secondsField, onlyWhileNothingTyped, unchecked);
    }

    @Override
    public boolean validate() {
        Integer seconds = secondsField.getValue();
        boolean valid = seconds != null && seconds >= MIN_SECONDS && seconds <= InputTimeout.MAX_SECONDS;
        secondsField.setInvalid(!valid);
        if (!valid) {
            secondsField.setErrorMessage("Please enter a whole number from " + MIN_SECONDS + " to "
                                         + InputTimeout.MAX_SECONDS);
        }
        return valid;
    }

    @Override
    public String getActionSummary() {
        Integer seconds = secondsField == null ? null : secondsField.getValue();
        if (seconds == null) {
            return "(none)";
        }
        return seconds + " s" + (onlyWhileNothingTyped.getValue() ? ", only while nothing typed" : "");
    }
}

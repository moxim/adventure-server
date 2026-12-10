package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;

import com.pdg.adventure.model.action.ExitActionData;

/**
 * Editor component for ExitActionData.
 * The exit action has no configurable parameters - it leaves the table being run. This editor is a pure
 * informational panel.
 */
@AutoRegisterActionEditor
public class ExitActionEditor extends ActionEditorComponent<ExitActionData> {

    public ExitActionEditor(ExitActionData actionData) {
        super(actionData);
        // UI will be built when initialize() is called
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("Exit Action");

        Span description = new Span(
                "Leave this table here: no further entries run. In a Response or a location or item command "
                + "it does what Break does.");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        Span info = new Span("ℹ This action takes no parameters. Place it after the actions that "
                             + "should run for this branch.");

        add(title, description, info);
    }

    @Override
    public boolean validate() {
        return true;
    }

    @Override
    public String getActionSummary() {
        return "";
    }
}

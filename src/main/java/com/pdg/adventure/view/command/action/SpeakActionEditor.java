package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;

import com.pdg.adventure.model.action.SpeakActionData;

/**
 * Editor component for SpeakActionData (Speak).
 * The action has no configurable parameters: it talks to whichever character the player named, so it is
 * meant for a response keyed on the wildcard noun (~), e.g. "SAY ~".
 */
@AutoRegisterActionEditor
public class SpeakActionEditor extends ActionEditorComponent<SpeakActionData> {

    public SpeakActionEditor(SpeakActionData actionData) {
        super(actionData);
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("Speak Action");
        Span description = new Span("What the player puts in quotation marks is given as orders to the item they "
                                    + "named, and carried out from that item's Orders.");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");
        Span info = new Span("ℹ This action takes no parameters. Use it in a response for the wildcard noun (~).");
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

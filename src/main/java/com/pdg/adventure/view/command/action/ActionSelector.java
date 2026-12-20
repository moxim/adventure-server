package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import lombok.Setter;

import com.pdg.adventure.model.action.ActionData;



/**
 * Component for selecting an action type and creating its corresponding editor.
 * Displays a dropdown list of available action types and a "Use" button to create the editor.
 */
public class ActionSelector extends HorizontalLayout {
    private final ComboBox<ActionEditorEntry<?>> typeSelector;
    @Setter
    private transient ActionEditorSelectedListener editorSelectedListener;

    public ActionSelector() {
        this(true);
    }

    /** @param isForTypedCommand whether Do All is offered: everywhere but in Workflow I and II */
    public ActionSelector(boolean isForTypedCommand) {

        // Create the dropdown with all available action types
        typeSelector = new ComboBox<>("Select Action Type");
        typeSelector.setItems(ActionEditorRegistry.available(isForTypedCommand));
        typeSelector.setItemLabelGenerator(ActionEditorEntry::label);
        typeSelector.setPlaceholder("Choose an action...");
        typeSelector.setWidthFull();
        typeSelector.getStyle().set("--vaadin-combo-box-overlay-width", "28em");

         Button addButton = new Button("Add");
        addButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addButton.setEnabled(false);

        // Enable the button only when an action is selected
        typeSelector.addValueChangeListener(e -> addButton.setEnabled(e.getValue() != null));

        // Handle the Use button click
        addButton.addClickListener(_ -> {
            ActionEditorEntry<?> selected = typeSelector.getValue();
            if (selected != null && editorSelectedListener != null) {
                    editorSelectedListener.onEditorSelected(selected.newData().get());
                    typeSelector.clear();
                    addButton.setEnabled(false);
            }
        });

        // Layout setup
        setWidthFull();
        setAlignItems(Alignment.END);
        add(typeSelector, addButton);
        expand(typeSelector);
    }

    @FunctionalInterface
    public interface ActionEditorSelectedListener {
        void onEditorSelected(ActionData data);
    }
}

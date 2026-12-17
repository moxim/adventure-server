package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import lombok.Setter;

import com.pdg.adventure.model.condition.PreConditionData;



public class ConditionSelector extends HorizontalLayout {
    private final ComboBox<ConditionEditorEntry<?>> typeSelector;

    @Setter
    private transient ConditionSelectedListener conditionSelectedListener;


    /** The selector for a list that neither a click nor a timeout runs: CLICKED and TIMEOUT are not offered. */
    public ConditionSelector() {
        this(false);
    }

    /** @param forWorkflowTwo whether CLICKED and TIMEOUT are offered: for Workflow II, and sub-workflows it may call */
    public ConditionSelector(boolean forWorkflowTwo) {
        typeSelector = new ComboBox<>("Add Condition");
        typeSelector.setItems(ConditionEditorRegistry.available(forWorkflowTwo));
        typeSelector.setItemLabelGenerator(ConditionEditorEntry::label);
        typeSelector.setPlaceholder("Choose condition type…");
        typeSelector.setWidthFull();
        typeSelector.getStyle().set("--vaadin-combo-box-overlay-width", "28em");

        Button addButton = new Button("Add");
        addButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addButton.setEnabled(false);

        typeSelector.addValueChangeListener(e -> addButton.setEnabled(e.getValue() != null));

        addButton.addClickListener(_ -> {
            ConditionEditorEntry<?> selected = typeSelector.getValue();
            if (selected != null && conditionSelectedListener != null) {
                conditionSelectedListener.onConditionSelected(selected.newData().get());
                typeSelector.clear();
                addButton.setEnabled(false);
            }
        });

        setWidthFull();
        setAlignItems(Alignment.END);
        add(typeSelector, addButton);
        expand(typeSelector);
    }

    @FunctionalInterface
    public interface ConditionSelectedListener {
        void onConditionSelected(PreConditionData data);
    }
}

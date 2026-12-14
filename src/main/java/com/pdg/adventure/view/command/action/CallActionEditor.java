package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.action.CallActionData;

/** Editor component for CallActionData (CALL): chooses which sub-workflow to run. */
@AutoRegisterActionEditor
public class CallActionEditor extends ActionEditorComponent<CallActionData> {
    private final AdventureData adventureData;
    private ComboBox<SubWorkflowData> subWorkflowComboBox;

    public CallActionEditor(CallActionData actionData, AdventureData adventureData) {
        super(actionData);
        this.adventureData = adventureData;
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("Call Action");
        Span description = new Span("Run a sub-workflow, then carry on with the next action");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        List<SubWorkflowData> subWorkflows = adventureData.getWorkflowData().getSubWorkflows().stream()
                .sorted(Comparator.comparing(SubWorkflowData::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();

        subWorkflowComboBox = new ComboBox<>("Sub-workflow");
        subWorkflowComboBox.setItems(subWorkflows);
        subWorkflowComboBox.setItemLabelGenerator(SubWorkflowData::getName);
        subWorkflowComboBox.setPlaceholder("Select a sub-workflow");
        subWorkflowComboBox.setWidthFull();
        subWorkflowComboBox.setRequired(true);

        chosenSubWorkflow().ifPresent(subWorkflowComboBox::setValue);

        subWorkflowComboBox.addValueChangeListener(e -> actionData.setSubWorkflowId(
                e.getValue() == null ? null : e.getValue().getId()));

        add(title, description, subWorkflowComboBox);
    }

    @Override
    public boolean validate() {
        // TODO: Review needed — an id naming a table that no longer exists is rejected like a missing one, although
        //  the game would run it and do nothing
        boolean isValid = chosenSubWorkflow().isPresent();
        subWorkflowComboBox.setInvalid(!isValid);
        if (!isValid) {
            subWorkflowComboBox.setErrorMessage("Please select a sub-workflow");
        }
        return isValid;
    }

    @Override
    public String getActionSummary() {
        return chosenSubWorkflow().map(SubWorkflowData::getName).orElse("(none)");
    }

    private Optional<SubWorkflowData> chosenSubWorkflow() {
        return adventureData.getWorkflowData().findSubWorkflow(actionData.getSubWorkflowId());
    }
}

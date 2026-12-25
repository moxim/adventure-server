package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import lombok.Setter;

import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.view.command.MovableRow;

public class ActionRow extends Details implements MovableRow {
    private final ActionEditorComponent editor;
    private final Button upButton;
    private final Button downButton;
    @Setter
    private transient Runnable onRemove;
    @Setter
    private transient Runnable onMoveUp;
    @Setter
    private transient Runnable onMoveDown;

    public ActionRow(ActionEditorComponent anEditor, boolean opened) {
        editor = anEditor;
        refreshSummary();
        setOpened(opened);

        upButton = new Button("Up");
        upButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
        upButton.addClickListener(_ -> { if (onMoveUp != null) onMoveUp.run(); });

        downButton = new Button("Down");
        downButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
        downButton.addClickListener(_ -> { if (onMoveDown != null) onMoveDown.run(); });

        Button removeButton = new Button("Remove");
        removeButton.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_SMALL);
        removeButton.addClickListener(_ -> { if (onRemove != null) onRemove.run(); });

        HorizontalLayout controls = new HorizontalLayout(upButton, downButton, removeButton);
        controls.setAlignItems(FlexComponent.Alignment.CENTER);

        add(controls, anEditor);
        setWidthFull();
    }

    /** Recompute the header from the editor's current target value. */
    public void refreshSummary() {
        String typeName = editor.getActionTypeName().replace("ActionData", "");
        String summary = editor.getActionSummary();
        setSummaryText(summary.isBlank() ? typeName : typeName + ": " + summary);
    }

    public ActionData toActionData() {
        return editor.getActionData();
    }

    @Override
    public void setMovable(boolean canMoveUp, boolean canMoveDown) {
        upButton.setEnabled(canMoveUp);
        downButton.setEnabled(canMoveDown);
    }

    public boolean validate() {
        return editor.validate();
    }
}

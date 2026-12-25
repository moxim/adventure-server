package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import lombok.Setter;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.view.command.EditingCopy;
import com.pdg.adventure.view.command.MovableRow;

public class ActionListEditor extends VerticalLayout {
    private final AdventureData adventureData;
    private final VerticalLayout rowsLayout;
    @Setter
    private transient Runnable onChange;   // fired on any user-driven edit (add/remove/reorder/leaf-field)

    public ActionListEditor(AdventureData anAdventureData) {
        this(anAdventureData, true);
    }

    /** @param isForTypedCommand whether Do All can be added: everywhere but in Workflow I and II */
    public ActionListEditor(AdventureData anAdventureData, boolean isForTypedCommand) {
        adventureData = anAdventureData;

        rowsLayout = new VerticalLayout();
        rowsLayout.setPadding(false);
        rowsLayout.setSpacing(true);

        ActionSelector selector = new ActionSelector(isForTypedCommand);
        selector.setEditorSelectedListener(data -> { addRow(data, true); notifyChange(); });

        setPadding(false);
        add(rowsLayout, selector);
    }

    public void setActions(List<ActionData> actions) {
        rowsLayout.removeAll();
        if (actions == null) return;
        for (ActionData data : actions) {
            // programmatic load: no notifyChange, and rows stay folded. The row edits a copy, so the given
            // action keeps its values until the author saves (Reset reloads it).
            addRow(EditingCopy.of(data), false);
        }
    }

    public List<ActionData> getActions() {
        return rowsLayout.getChildren()
                .filter(ActionRow.class::isInstance)
                .map(ActionRow.class::cast)
                .map(ActionRow::toActionData)
                .collect(Collectors.toList());
    }

    /** Validates every action and marks all its invalid fields, not just those of the first invalid action. */
    public boolean validate() {
        return rowsLayout.getChildren()
                .filter(ActionRow.class::isInstance)
                .map(ActionRow.class::cast)
                .map(ActionRow::validate)
                .reduce(true, Boolean::logicalAnd);
    }


    private void addRow(ActionData data, boolean opened) {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(data, adventureData);
        ActionRow row = new ActionRow(editor, opened);
        row.setOnRemove(() -> {
            rowsLayout.remove(row);
            MovableRow.updateMoves(rowsLayout);
            notifyChange();
        });
        row.setOnMoveUp(() -> moveRow(row, -1));
        row.setOnMoveDown(() -> moveRow(row, 1));
        // On leaf-field edits: refresh the row header live, and mark dirty
        // (ports the old CommandEditorView.attachActionEditorListeners). This listener is only ever
        // attached after the editor's initial fields are already populated (both for a freshly
        // selected action and for one loaded via setActions), so every event it sees reflects a real
        // edit - including a ComboBox custom-value commit, which sets its value server-side and so
        // arrives with isFromClient() false despite being entirely user-driven.
        // Fields may sit in a layout inside the editor (the colour field and its swatch do).
        descendantsOf(editor).forEach(child -> {
            if (child instanceof HasValue<?, ?> hasValue) {
                hasValue.addValueChangeListener(e -> {
                    row.refreshSummary();
                    notifyChange();
                });
            }
        });
        rowsLayout.add(row);
        MovableRow.updateMoves(rowsLayout);
        if (opened) {
            // A freshly chosen action: the author's next step is to fill in its first argument.
            editor.focusFirstSelectBox();
        }
    }

    private static Stream<Component> descendantsOf(Component aParent) {
        return aParent.getChildren().flatMap(child -> Stream.concat(Stream.of(child), descendantsOf(child)));
    }

    private void moveRow(ActionRow row, int delta) {
        List<Component> children = rowsLayout.getChildren().collect(Collectors.toList());
        int newIndex = children.indexOf(row) + delta;
        if (newIndex < 0 || newIndex >= children.size()) return;
        rowsLayout.remove(row);
        rowsLayout.addComponentAtIndex(newIndex, row);
        MovableRow.updateMoves(rowsLayout);
        notifyChange();
    }

    private void notifyChange() {
        if (onChange != null) onChange.run();
    }
}

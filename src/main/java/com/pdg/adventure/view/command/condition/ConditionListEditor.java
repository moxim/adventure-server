package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import lombok.Setter;

import java.util.List;
import java.util.stream.Collectors;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.view.command.EditingCopy;
import com.pdg.adventure.view.command.MovableRow;

public class ConditionListEditor extends VerticalLayout {
    private final AdventureData adventureData;
    private final VerticalLayout rowsLayout;
    @Setter
    private transient Runnable onChange;

    public ConditionListEditor(AdventureData adventureData) {
        this(adventureData, false);
    }

    /** @param forWorkflowTwo whether CLICKED and TIMEOUT can be added: for Workflow II and sub-workflows */
    public ConditionListEditor(AdventureData adventureData, boolean forWorkflowTwo) {
        this.adventureData = adventureData;

        rowsLayout = new VerticalLayout();
        rowsLayout.setPadding(false);
        rowsLayout.setSpacing(true);

        ConditionSelector selector = new ConditionSelector(forWorkflowTwo);
        selector.setConditionSelectedListener(data -> { addRow(data, false, true); notifyChange(); });

        setPadding(false);
        add(rowsLayout, selector);
    }

    public void setConditions(List<PreConditionData> conditions) {
        rowsLayout.removeAll();
        if (conditions == null) return;
        for (PreConditionData data : conditions) {
            boolean negate = data instanceof NotConditionData;
            PreConditionData leaf = negate ? ((NotConditionData) data).getPreCondition() : data;
            // programmatic load: rows stay folded. The row edits a copy, so the given condition keeps its
            // values until the author saves (Reset reloads it).
            addRow(EditingCopy.of(leaf), negate, false);
        }
    }

    public List<PreConditionData> getConditions() {
        return rowsLayout.getChildren()
                .filter(c -> c instanceof ConditionRow)
                .map(c -> (ConditionRow) c)
                .map(ConditionRow::toConditionData)
                .collect(Collectors.toList());
    }

    /** Validates every condition and marks all its invalid fields, not just those of the first invalid condition. */
    public boolean validate() {
        return rowsLayout.getChildren()
                .filter(ConditionRow.class::isInstance)
                .map(ConditionRow.class::cast)
                .map(ConditionRow::validate)
                .reduce(true, Boolean::logicalAnd);
    }

    private void addRow(PreConditionData data, boolean negate, boolean opened) {
        ConditionEditorComponent editor = ConditionEditorFactory.createEditor(data, adventureData);
        ConditionRow row = new ConditionRow(editor, negate, opened);
        row.setOnRemove(() -> {
            rowsLayout.remove(row);
            MovableRow.updateMoves(rowsLayout);
            notifyChange();
        });
        row.setOnChange(this::notifyChange);
        row.setOnMoveUp(() -> moveRow(row, -1));
        row.setOnMoveDown(() -> moveRow(row, 1));
        rowsLayout.add(row);
        MovableRow.updateMoves(rowsLayout);
        if (opened) {
            // A freshly chosen condition: the author's next step is to fill in its first argument.
            editor.focusFirstSelectBox();
        }
        // On leaf-field edits: refresh the row header live, and mark dirty (mirrors ActionListEditor,
        // including not gating on isFromClient() - see its comment for why).
        editor.getChildren().forEach(child -> {
            if (child instanceof HasValue<?, ?> hasValue) {
                hasValue.addValueChangeListener(e -> {
                    row.refreshSummary();
                    notifyChange();
                });
            }
        });
    }

    private void moveRow(ConditionRow row, int delta) {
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

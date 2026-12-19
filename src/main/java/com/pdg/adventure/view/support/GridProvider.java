package com.pdg.adventure.view.support;

import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.ItemDoubleClickEvent;
import com.vaadin.flow.data.selection.SelectionListener;
import com.vaadin.flow.function.ValueProvider;

import com.pdg.adventure.api.Describable;

public class GridProvider<T extends Describable> {
    Grid<T> grid;
    private final Grid.Column<T> idColumn;

    public GridProvider(Class<T> clazz) {
        grid = new Grid<>(clazz, false);
        idColumn = grid.addColumn(DescriptionTexts::formatId).setHeader("Id").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(DescriptionTexts::formatDescription).setHeader("Short Description").setSortable(true);
        grid.getColumns().forEach(column -> column.setAutoWidth(true));
        grid.setSizeFull();
        grid.addThemeVariants(GridVariant.LUMO_WRAP_CELL_CONTENT);
    }

    public Grid<T> getGrid() {
        return grid;
    }

    /**
     * Hide the opaque internal-id column. Views whose entity id is a raw ULID call this to drop the
     * noise; views whose id is a human-readable slug keep it. Hiding (rather than
     * removing) keeps the column in {@code getGrid().getColumns()}, so callers' index-based header
     * tweaks stay valid.
     */
    public void hideIdColumn() {
        idColumn.setVisible(false);
    }

    public void addColumn(ValueProvider<T, ?> valueProvider, String aName) {
        grid.addColumn(valueProvider).setHeader(aName).setAutoWidth(true);
    }

    public void addSelectionListener(SelectionListener<Grid<T>, T> aListener) {
        grid.addSelectionListener(aListener);
    }

    public void addItemDoubleClickListener(ComponentEventListener<ItemDoubleClickEvent<T>> aListener) {
        grid.addItemDoubleClickListener(aListener);
    }
}

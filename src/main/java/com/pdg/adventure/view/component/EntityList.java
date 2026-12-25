package com.pdg.adventure.view.component;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.function.SerializableBiPredicate;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.function.SerializableFunction;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.pdg.adventure.view.support.GridMenus;
import com.pdg.adventure.view.support.TrackedUsage;
import com.pdg.adventure.view.support.UserDialogs;

/**
 * What the lists of an adventure's things share: a search field, a context menu, double-click to open, "Find Usage"
 * and a delete that is refused while the entry is used. Not a layout: the view places {@link #grid()} and
 * {@link #searchField()} itself and adds the columns.
 */
public final class EntityList<T> implements Serializable {

    private final Grid<T> grid;
    private final TextField searchField = new TextField();
    private final GridContextMenu<T> contextMenu;
    private final List<T> items = new ArrayList<>();
    private final ListDataProvider<T> dataProvider = new ListDataProvider<>(items);

    private String type;
    private SerializableFunction<T, String> nameOf;
    private SerializableFunction<T, List<? extends TrackedUsage>> usageFinder;
    private SerializableConsumer<T> deleteAction;
    private SerializableBiConsumer<T, Integer> blockedDeleteReaction = (entry, _) -> showUsages(entry);

    /** @param aFilter entry and search term (trimmed, lower case); not asked for a blank term */
    public EntityList(Grid<T> aGrid, String aSearchPlaceholder, String aSearchTooltipOrNull,
                      SerializableBiPredicate<T, String> aFilter) {
        grid = aGrid;
        grid.setItems(dataProvider);
        dataProvider.setFilter(entry -> {
            String term = searchField.getValue() == null ? "" : searchField.getValue().trim().toLowerCase(Locale.ROOT);
            return term.isEmpty() || aFilter.test(entry, term);
        });
        contextMenu = new GridContextMenu<>(grid);
        GridMenus.openOnRowsOnly(contextMenu);

        searchField.setWidth("50%");
        searchField.setPlaceholder(aSearchPlaceholder);
        if (aSearchTooltipOrNull != null) {
            searchField.setTooltipText(aSearchTooltipOrNull);
        }
        searchField.setPrefixComponent(new Icon(VaadinIcon.SEARCH));
        searchField.setValueChangeMode(ValueChangeMode.EAGER);
        searchField.addValueChangeListener(_ -> dataProvider.refreshAll());
    }

    public Grid<T> grid() {
        return grid;
    }

    public TextField searchField() {
        return searchField;
    }

    /** For what only one view needs. */
    public GridContextMenu<T> contextMenu() {
        return contextMenu;
    }

    /** A menu entry, also run by a double-click on a row. Menu entries appear in the order they are added. */
    public void onOpen(String aLabel, SerializableConsumer<T> anAction) {
        addAction(aLabel, anAction);
        grid.addItemDoubleClickListener(event -> anAction.accept(event.getItem()));
    }

    public void addAction(String aLabel, SerializableConsumer<T> anAction) {
        contextMenu.addItem(aLabel, event -> event.getItem().ifPresent(anAction));
    }

    /**
     * Adds "Find Usage".
     *
     * @param aType what an entry is, in lower case as it reads in the dialogs, e.g. "sound"
     * @param aName what the dialogs call an entry
     */
    public void usages(String aType, SerializableFunction<T, String> aName,
                       SerializableFunction<T, List<? extends TrackedUsage>> aFinder) {
        type = aType;
        nameOf = aName;
        usageFinder = aFinder;
        addAction("Find Usage", this::showUsages);
    }

    /** Adds "Delete"; the action runs once the author confirmed. Call {@link #usages} first. */
    public void onDelete(SerializableConsumer<T> aDelete) {
        if (usageFinder == null) {
            throw new IllegalStateException("usages(...) must be set up before onDelete(...)");
        }
        deleteAction = aDelete;
        addAction("Delete", this::requestDelete);
    }

    /** What happens instead of a delete while the entry is used; by default the usages dialog. */
    public void onBlockedDelete(SerializableBiConsumer<T, Integer> aReaction) {
        blockedDeleteReaction = aReaction;
    }

    /** The button is enabled while an entry is selected. */
    public void enableWithSelection(Button aButton) {
        aButton.setEnabled(selected().isPresent());
        grid.addSelectionListener(event -> aButton.setEnabled(event.getFirstSelectedItem().isPresent()));
    }

    /** What "Delete" does: refused while the entry is used, otherwise asks and then deletes. */
    public void requestDelete(T anEntry) {
        List<? extends TrackedUsage> usages = usageFinder.apply(anEntry);
        if (!usages.isEmpty()) {
            blockedDeleteReaction.accept(anEntry, usages.size());
            return;
        }
        ConfirmDialog dialog = UserDialogs.getConfirmDialog("Delete " + capitalized(type), type,
                                                              nameOf.apply(anEntry));
        dialog.addConfirmListener(_ -> deleteAction.accept(anEntry));
        dialog.open();
    }

    public void showUsages(T anEntry) {
        UserDialogs.showUsages(capitalized(type) + " Usage", type, nameOf.apply(anEntry),
                                 usageFinder.apply(anEntry));
    }

    public Optional<T> selected() {
        return grid.getSelectedItems().stream().findFirst();
    }

    /** Keeps the search; the selection is cleared, since the selected entry may be gone. */
    public void setItems(Collection<T> someItems) {
        grid.deselectAll();
        items.clear();
        items.addAll(someItems);
        dataProvider.refreshAll();
    }

    private static String capitalized(String aWord) {
        return aWord.isEmpty() ? aWord : Character.toUpperCase(aWord.charAt(0)) + aWord.substring(1);
    }
}

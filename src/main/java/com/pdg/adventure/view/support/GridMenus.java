package com.pdg.adventure.view.support;

import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;

/** What the context menus of the lists have in common. */
public final class GridMenus {

    private GridMenus() {
    }

    /**
     * Keeps the menu closed for a right-click on the header or below the rows, where its entries have nothing to act
     * on. A menu that sets a dynamic content provider of its own has to check for the missing item itself.
     */
    public static <T> void openOnRowsOnly(GridContextMenu<T> aMenu) {
        aMenu.setDynamicContentProvider(context -> context.item() != null);
    }
}

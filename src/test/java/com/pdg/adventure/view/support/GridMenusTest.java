package com.pdg.adventure.view.support;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu.DynamicContentContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GridMenusTest extends BrowserlessTest {

    private final List<String> chosen = new ArrayList<>();
    private GridContextMenu<String> menu;

    @BeforeEach
    void setUp() {
        Grid<String> grid = new Grid<>();
        grid.addColumn(text -> text).setHeader("Text");
        grid.setItems("one", "two");
        menu = grid.addContextMenu();
        menu.addItem("Edit", e -> e.getItem().ifPresent(chosen::add));
        GridMenus.openOnRowsOnly(menu);
        UI.getCurrent().add(grid);
    }

    @Test
    void theMenu_opensOnARow() {
        test(menu).open(1);

        test(menu).clickItem("Edit");

        assertThat(chosen).containsExactly("two");
    }

    @Test
    void theMenu_staysClosed_whenTheClickIsOnNoRow() {
        assertThat(menu.getDynamicContentProvider().test(new DynamicContentContext<>(null, null))).isFalse();
    }
}

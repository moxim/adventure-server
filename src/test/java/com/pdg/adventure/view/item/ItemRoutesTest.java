package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.router.RouteConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** The addresses of the views about one item: they name the adventure and the item, but no location. */
class ItemRoutesTest extends BrowserlessTest {

    private static RouteConfiguration routes() {
        return RouteConfiguration.forRegistry(UI.getCurrent().getInternals().getRouter().getRegistry());
    }

    @ParameterizedTest
    @CsvSource({
            "items, AllItemsMenuView",
            "items/new, ItemEditorView",
            "items/i1/edit, ItemEditorView",
            "items/i1/contents, ItemContentsMenuView",
            "items/i1/commands, CommandsMenuView",
            "items/i1/commands/new, CommandEditorView",
            "items/i1/commands/c1/edit, CommandEditorView",
            "items/i1/orders, OrdersMenuView",
            "items/i1/orders/new, OrderEditorView",
            "items/i1/orders/c1/edit, OrderEditorView",
            "locations/l1/items, ItemsMenuView",
            "locations/l1/commands, CommandsMenuView",
            "locations/l1/commands/new, CommandEditorView",
            "locations/l1/commands/c1/edit, CommandEditorView"})
    void anAddress_opensItsView(String aPath, String anExpectedView) {
        assertThat(routes().getRoute("author/adventures/a1/" + aPath)).get()
                .extracting(Class::getSimpleName).isEqualTo(anExpectedView);
    }

    @ParameterizedTest
    @ValueSource(strings = {"items/new", "items/i1/edit", "items/i1/contents", "items/i1/contents/new",
                            "items/i1/commands", "items/i1/orders"})
    void theOldAddressesBelowALocation_areGone(String aPath) {
        assertThat(routes().getRoute("author/adventures/a1/locations/l1/" + aPath)).isEmpty();
    }
}

package com.pdg.adventure.view.item;

import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import jakarta.annotation.security.RolesAllowed;

import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.RouteIds;

/** The items that one item holds. Here {@code :itemId} names the holder. */
@Route(value = "author/adventures/:adventureId/items/:itemId/contents", layout = ItemsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class ItemContentsMenuView extends ItemsMenuView {

    private transient String holderId;

    public ItemContentsMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService);
    }

    @Override
    Optional<ItemContainerData> resolveListedContainer(AdventureData anAdventureData, BeforeEnterEvent event) {
        Optional<ItemData> item = AdventureRouteResolver.resolveItemOrForward(anAdventureData, event);
        if (item.isEmpty()) {
            return Optional.empty();
        }
        if (item.get() instanceof ItemContainerData holder) {
            holderId = holder.getId();
            return Optional.of(holder);
        }
        event.forwardTo(AllItemsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), anAdventureData.getId())));
        return Optional.empty();
    }

    @Override
    String titleFor(AdventureData anAdventureData, ItemContainerData aContainer) {
        return "Contents of Item " + DescriptionTexts.nameOf(aContainer);
    }

    @Override
    void navigateUp() {
        HistoryNavigation.navigateUp(ItemEditorView.class, RouteIds.item(adventureId(), holderId));
    }
}

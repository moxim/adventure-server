package com.pdg.adventure.view.support;

import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.function.BiFunction;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.view.adventure.AdventuresMenuView;
import com.pdg.adventure.view.item.AllItemsMenuView;
import com.pdg.adventure.view.location.LocationsMenuView;

/**
 * Resolves domain objects from a navigation event's route parameters, access-checked
 * where applicable. Every method queues a "not found or access denied" message via
 * {@link FlashNotifier} (shown once the navigation completes, so it survives the forward)
 * and returns {@code Optional.empty()} on failure; the {@code ...OrForward} variants also
 * forward to the nearest still-valid parent view.
 */
public final class AdventureRouteResolver {

    private AdventureRouteResolver() {
    }

    /** Resolves an adventure the user may play. */
    public static Optional<AdventureData> resolveAdventure(BeforeEnterEvent event,
                                                             AdventureAccessService accessService) {
        return resolveAdventure(event, accessService::findAdventureById);
    }

    /** Resolves an adventure the user may edit; being assigned to it as a player is not enough. */
    public static Optional<AdventureData> resolveEditableAdventure(BeforeEnterEvent event,
                                                                   AdventureAccessService accessService) {
        return resolveAdventure(event, accessService::findEditableAdventureById);
    }

    private static Optional<AdventureData> resolveAdventure(
            BeforeEnterEvent event, BiFunction<String, UserData, Optional<AdventureData>> aLookup) {
        Optional<String> adventureId = event.getRouteParameters().get(RouteIds.ADVENTURE_ID.getValue());
        if (adventureId.isEmpty()) {
            return Optional.empty();
        }
        Optional<AdventureData> adventure = aLookup.apply(adventureId.get(), ViewHints.getCurrentUser());
        if (adventure.isEmpty()) {
            showNotFound("Adventure", adventureId.get());
        }
        return adventure;
    }

    public static Optional<LocationData> resolveLocation(AdventureData adventure, BeforeEnterEvent event) {
        Optional<String> locationId = event.getRouteParameters().get(RouteIds.LOCATION_ID.getValue());
        if (locationId.isEmpty()) {
            return Optional.empty();
        }
        LocationData location = adventure.getLocationData().get(locationId.get());
        if (location == null) {
            showNotFound("Location", locationId.get());
            return Optional.empty();
        }
        return Optional.of(location);
    }

    public static Optional<ItemData> resolveItem(AdventureData adventure, BeforeEnterEvent event) {
        Optional<String> itemId = event.getRouteParameters().get(RouteIds.ITEM_ID.getValue());
        if (itemId.isEmpty()) {
            return Optional.empty();
        }
        Optional<ItemData> item = ItemTree.find(adventure, itemId.get()).map(ItemTree.Placed::item);
        if (item.isEmpty()) {
            showNotFound("Item", itemId.get());
        }
        return item;
    }

    /**
     * Resolves the adventure for an editor view from the route parameters, forwarding to the adventures
     * list when it cannot be resolved (missing parameter, unknown id, or no write access).
     * Callers should {@code return} immediately on an empty result.
     */
    public static Optional<AdventureData> resolveAdventureOrForward(BeforeEnterEvent event,
                                                                    AdventureAccessService accessService) {
        Optional<AdventureData> adventure = resolveEditableAdventure(event, accessService);
        if (adventure.isEmpty()) {
            event.forwardTo(AdventuresMenuView.class);
        }
        return adventure;
    }

    /**
     * Resolves the location from the route parameters, forwarding to the given adventure's
     * locations menu when it cannot be resolved. Callers should {@code return} immediately
     * on an empty result.
     */
    public static Optional<LocationData> resolveLocationOrForward(AdventureData adventure,
                                                                  BeforeEnterEvent event) {
        Optional<LocationData> location = resolveLocation(adventure, event);
        if (location.isEmpty()) {
            event.forwardTo(LocationsMenuView.class, new RouteParameters(
                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventure.getId())));
        }
        return location;
    }

    /**
     * Resolves the item from the route parameters, wherever it is in the adventure, forwarding to
     * the list of all items when it cannot be resolved. Only call when the item route parameter is
     * present — an absent parameter also resolves empty and would forward the navigation away.
     * Callers should {@code return} immediately on an empty result.
     */
    public static Optional<ItemData> resolveItemOrForward(AdventureData adventure, BeforeEnterEvent event) {
        Optional<ItemData> item = resolveItem(adventure, event);
        if (item.isEmpty()) {
            event.forwardTo(AllItemsMenuView.class, new RouteParameters(
                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventure.getId())));
        }
        return item;
    }

    /**
     * Decodes a route parameter that may or may not be percent-encoded.
     *
     * <p>Cold-load (bookmark/refresh) navigation delivers route parameters still
     * percent-encoded by the browser; in-app {@code navigate()} calls preserve the raw value
     * as originally constructed. Free-text ids (e.g. vocabulary-derived command specifications)
     * may legitimately contain {@code %} or {@code +} characters that were never encoded, so
     * this performs percent-only decoding (never form/{@code +}-to-space decoding) and falls
     * back to the raw value on malformed input (a bare {@code %} not followed by two hex
     * digits means the value was never encoded in the first place).
     *
     * @param raw the raw route parameter value
     * @return the percent-decoded value, or {@code raw} unchanged if it is not validly
     *         percent-encoded
     */
    public static String decodeRouteParam(String raw) {
        try {
            return UriUtils.decode(raw, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return raw;
        }
    }

    private static void showNotFound(String kind, String id) {
        FlashNotifier.flash(kind + " not found or access denied: " + id);
    }
}

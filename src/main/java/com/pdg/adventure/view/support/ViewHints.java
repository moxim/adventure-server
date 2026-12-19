package com.pdg.adventure.view.support;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.pdg.adventure.security.model.UserData;

/** Small things every view uses: hints above grids, the start button's state, the grid size, the current user. */
public final class ViewHints {

    public static final String NO_START_LOCATION_TEXT =
            "This adventure has no location to start in. Choose one in the locations menu.";

    private ViewHints() {
    }

    public static UserData getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserData userData) {
            return userData;
        }
        throw new IllegalStateException("No authenticated user in security context");
    }

    /**
     * Enables a button that starts a run only when the adventure has a start location; otherwise disables it and
     * explains why in its tooltip.
     */
    public static void enableIfStartable(Button aButton, boolean isStartable, String anEnabledTooltip) {
        aButton.setEnabled(isStartable);
        aButton.setTooltipText(isStartable ? anEnabledTooltip : NO_START_LOCATION_TEXT);
    }

    /**
     * A small, muted hint telling authors that grid rows are opened for editing by double-clicking.
     * Placed near each menu grid so the (otherwise hidden) double-click gesture is discoverable.
     */
    public static Span doubleClickEditHint() {
        return doubleClickHint("edit");
    }

    /** The hint above a grid, naming what a double-click on a row does, e.g. "edit". */
    public static Span doubleClickHint(String anAction) {
        Span hint = new Span("Double-click a row to " + anAction);
        hint.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);
        return hint;
    }

    public static void setSize(Grid<?> aGrid) {
        aGrid.setSizeFull();
        aGrid.setMinWidth("640px");
        aGrid.setMaxHeight("640px");
        aGrid.setMinHeight("500px");
    }
}

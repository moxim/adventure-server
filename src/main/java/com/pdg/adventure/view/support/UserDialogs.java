package com.pdg.adventure.view.support;

import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

/** Messages and questions that look the same in every view. */
public final class UserDialogs {

    private static final int ERROR_DURATION_MS = 5000;

    private UserDialogs() {
    }

    /** Tells the user that something did not work. */
    public static void showError(String aMessage) {
        Notification.show(aMessage, ERROR_DURATION_MS, Notification.Position.MIDDLE)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}

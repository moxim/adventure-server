package com.pdg.adventure.view.support;

import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.List;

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

    /** Asks whether to delete the thing; the caller adds what Delete does and opens it. */
    public static ConfirmDialog getConfirmDialog(final String aHeader, final String aType, final String anId) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(aHeader);

        dialog.setText("Are you sure you want to delete " + aType + " '" + anId + "'?");
        dialog.setConfirmButtonTheme("error primary");

        dialog.setCancelable(true);
        dialog.setConfirmText("Delete");
        return dialog;
    }

    /** Lists where the thing is used, or says that it is not used. */
    public static void showUsages(final String aHeader, String aType, String anItemId,
                                  final List<? extends TrackedUsage> usages) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(aHeader + ": " + anItemId);
        dialog.setWidth("700px");

        if (usages.isEmpty()) {
            dialog.setText("This " + aType + " is not currently used in any commands.");
        } else {
            StringBuilder usageText = new StringBuilder();
            usageText.append("This ").append(aType).append(" is referenced ").append(usages.size())
                     .append(" time(s):\n\n");

            for (TrackedUsage usage : usages) {
                usageText.append("• ").append(usage.getDisplayText()).append("\n");
            }

            Span usageSpan = new Span(usageText.toString());
            usageSpan.getStyle()
                     .set("white-space", "pre-wrap")
                     .set("font-family", "monospace")
                     .set("font-size", "0.9em");

            VerticalLayout content = new VerticalLayout(usageSpan);
            content.setPadding(false);
            dialog.setText(content);
        }

        dialog.setConfirmText("Close");
        dialog.open();
    }
}

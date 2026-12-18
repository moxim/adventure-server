package com.pdg.adventure.view.message;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.component.EntityList;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.GridProvider;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewSupporter;

@Route(value = "author/adventures/:adventureId/messages", layout = MessagesMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class MessagesMenuView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {
    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final EntityList<MessageDescriptionAdapter> list;
    private final Span messageCount = new Span();
    private transient AdventureData adventureData;
    private String pageTitle;

    public MessagesMenuView(AdventureService anAdventureService,
                            AdventureAccessService anAccessService) {
        adventureService = anAdventureService;
        accessService = anAccessService;
        setSizeFull();

        Button backButton = new Button("Back", _ ->
                HistoryNavigation.navigateUp(AdventureEditorView.class,
                                             new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                                adventureData.getId())))
        );
        backButton.addClickShortcut(Key.ESCAPE);

        Button createButton = new Button("Create Message", _ ->
                UI.getCurrent().navigate(MessageEditorView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())))
        );

        messageCount.getStyle().set("align-self", "center");

        VerticalLayout leftSide = new VerticalLayout(createButton, backButton, messageCount);
        leftSide.setMaxWidth("30%");

        list = new EntityList<>(createGrid(), "Search messages", "Find messages by summary or text content",
                                (adapter, term) -> adapter.getShortDescription().toLowerCase(Locale.ROOT).contains(term)
                                        || adapter.getMessageViewModel().getMessageText().toLowerCase(Locale.ROOT)
                                                  .contains(term));
        addMessageTextToTheMenu();
        list.onOpen("Edit", this::navigateToMessageEditor);
        list.usages("message", MessageDescriptionAdapter::getShortDescription,
                    adapter -> MessageUsageTracker.findMessageUsages(adventureData, adapter.getId()));
        list.addAction("Duplicate", this::duplicateMessage);
        list.onDelete(this::delete);
        list.onBlockedDelete((adapter, usageCount) -> {
            Notification notification = Notification.show("Cannot delete message '" + adapter.getShortDescription() +
                                                         "' because it is still referenced " + usageCount +
                                                         " time(s). Please remove those references first.",
                                                         5000, Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        });

        VerticalLayout rightSide = new VerticalLayout(list.searchField(), ViewSupporter.doubleClickEditHint(),
                                                      list.grid());
        rightSide.setSizeFull();

        HorizontalLayout mainLayout = new HorizontalLayout(leftSide, rightSide);
        mainLayout.setSizeFull();

        setMargin(true);
        setPadding(true);

        add(mainLayout);
    }

    private Grid<MessageDescriptionAdapter> createGrid() {
        GridProvider<MessageDescriptionAdapter> gridProvider = new GridProvider<>(MessageDescriptionAdapter.class);
        gridProvider.hideIdColumn();
        gridProvider.getGrid().getColumns().get(1).setHeader("Summary").setFlexGrow(1).setSortable(true);
        gridProvider.addColumn(MessageDescriptionAdapter::getTextPreview, "Message Text");
        gridProvider.getGrid().getColumns().get(2).setFlexGrow(3);
        gridProvider.addColumn(MessageDescriptionAdapter::getLength, "Length");

        Span usedHeader = new Span("Used");
        usedHeader.getElement().setAttribute("title", "How many commands reference this message");
        gridProvider.getGrid().addColumn(MessageDescriptionAdapter::getUsageCount).setHeader(usedHeader).setAutoWidth(true);

        Grid<MessageDescriptionAdapter> messageGrid = gridProvider.getGrid();
        ViewSupporter.setSize(messageGrid);
        messageGrid.setEmptyStateText("No messages yet. Create one to get started.");
        return messageGrid;
    }

    /** The full text of the message the menu was opened on, above the menu entries. */
    private void addMessageTextToTheMenu() {
        GridContextMenu<MessageDescriptionAdapter> contextMenu = list.contextMenu();
        Span messageTextSpan = new Span();
        messageTextSpan.getStyle()
                       .set("font-style", "italic")
                       .set("color", "var(--lumo-secondary-text-color)")
                       .set("padding", "var(--lumo-space-s)")
                       .set("display", "block")
                       .set("max-width", "400px")
                       .set("white-space", "normal")
                       .set("word-wrap", "break-word");

        contextMenu.addGridContextMenuOpenedListener(event -> event.getItem().ifPresent(adapter ->
                messageTextSpan.setText("\"" + adapter.getMessageViewModel().getMessageText() + "\"")));

        contextMenu.addComponentAsFirst(messageTextSpan);
        contextMenu.addComponentAsFirst(new Hr());
    }

    private void navigateToMessageEditor(MessageDescriptionAdapter adapter) {
        UI.getCurrent().navigate(MessageEditorView.class,
                                 new RouteParameters(
                                         new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                                         new RouteParam(RouteIds.MESSAGE_ID.getValue(), adapter.getId())));
    }

    void duplicateMessage(MessageDescriptionAdapter adapter) {
        MessageViewModel original = adapter.getMessageViewModel();
        MessageData newMessage = new MessageData(original.getSummary() + " (copy)", original.getMessageText());
        newMessage.setFont(original.getFont());
        String newId = newMessage.getId();

        adventureData.getMessages().put(newId, newMessage);
        adventureService.saveAdventureData(adventureData);
        refreshGrid();

        UI.getCurrent().navigate(MessageEditorView.class,
                                 new RouteParameters(
                                         new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                                         new RouteParam(RouteIds.MESSAGE_ID.getValue(), newId)));
    }

    private void delete(MessageDescriptionAdapter adapter) {
        adventureData.getMessages().remove(adapter.getId());
        adventureService.saveAdventureData(adventureData);
        refreshGrid();
    }

    EntityList<MessageDescriptionAdapter> list() {
        return list;
    }

    private void refreshGrid() {
        if (adventureData != null) {
            List<MessageData> messageDataList = new ArrayList<>(adventureData.getMessages().values());

            List<MessageDescriptionAdapter> adapters = messageDataList.stream()
                    .map(msgData -> {
                        int usageCount = MessageUsageTracker.countMessageUsages(adventureData,
                                                                                msgData.getId());
                        return new MessageDescriptionAdapter(new MessageViewModel(msgData, usageCount));
                    })
                    .toList();

            list.setItems(adapters);
            messageCount.setText("Total messages: " + adapters.size());
        }
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        pageTitle = "Messages for " + resolvedAdventure.get().getTitle();
        setData(resolvedAdventure.get());
    }

    private void setData(AdventureData anAdventureData) {
        adventureData = anAdventureData;
        refreshGrid();
    }
}

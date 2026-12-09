package com.pdg.adventure.view.command;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.dataview.GridListDataView;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.pdg.adventure.view.support.RouteIds.ADVENTURE_ID;
import static com.pdg.adventure.view.support.RouteIds.LOCATION_ID;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.item.ItemEditorView;
import com.pdg.adventure.view.location.LocationEditorView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewSupporter;

/**
 * The list of the commands of a location or of an item, or of an item's orders. The routes are on the subclasses:
 * Vaadin's {@code @RouteAlias} is inherited, so a subclass of a routed view would claim that view's URLs too.
 */
public abstract class AbstractCommandsMenuView extends VerticalLayout
        implements HasDynamicTitle, BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient ItemService itemService;
    private final transient AdventureAccessService accessService;
    private final Button backButton;
    private final Button createButton;
    private final CommandGrid grid;
    private String pageTitle;
    private LocationData locationData;
    private AdventureData adventureData;
    private ItemData itemData;
    private CommandProviderData commandProviderData;
    private GridListDataView<CommandData> gridListDataView;
    // Not used here: handed on to the command editor and back to the item editor, which reads from them where the
    // author came from.
    private transient QueryParameters queryParameters = QueryParameters.empty();

    protected AbstractCommandsMenuView(AdventureService anAdventureService, ItemService anItemService,
                            AdventureAccessService anAccessService) {
        adventureService = anAdventureService;
        itemService = anItemService;
        accessService = anAccessService;

        setSizeFull();
        grid = new CommandGrid("Create some commands.");
        // Editing is keyed by the command's chain id (a stable id, not the trigger's
        // verb/adjective/noun) so a save that changes the trigger can't move the chain to a
        // different map entry or orphan its siblings.
        grid.setEditAndDeleteHandlers(
                cmd -> commandProviderData.findChainIdContaining(cmd).ifPresent(this::navigateToCommandEditor),
                cmd -> buildDeleteConfirmDialog(cmd).open());

        createButton = new Button("Create", _ -> {
            if (itemData != null) {
                UI.getCurrent().navigate(editorView(), new RouteParameters(
                          new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                          new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                          new RouteParam(RouteIds.ITEM_ID.getValue(), itemData.getId())), queryParameters);
            } else {
                UI.getCurrent().navigate(editorView(), new RouteParameters(
                          new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                          new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())), queryParameters);
            }
        });

        backButton = new Button("Back", _ -> {
            if (itemData != null) {
                HistoryNavigation.navigateUp(ItemEditorView.class, new RouteParameters(
                        new RouteParam(ADVENTURE_ID.getValue(), adventureData.getId()),
                        new RouteParam(LOCATION_ID.getValue(), locationData.getId()),
                        new RouteParam(RouteIds.ITEM_ID.getValue(), itemData.getId())), queryParameters, false);
            } else {
                HistoryNavigation.navigateUp(LocationEditorView.class, new RouteParameters(
                        new RouteParam(LOCATION_ID.getValue(), locationData.getId()),
                        new RouteParam(ADVENTURE_ID.getValue(), adventureData.getId())));
            }
        });
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout vll = new VerticalLayout(createButton, backButton);
        vll.setMaxWidth("10%");
        vll.setMinWidth("10%");
        vll.setWidth("10%");
        VerticalLayout vlr = new VerticalLayout(ViewSupporter.doubleClickEditHint(), grid);

        HorizontalLayout hl = new HorizontalLayout(vll, vlr);
        hl.setSizeFull();
        hl.setFlexGrow(3, vlr);
        add(hl);
    }

    /** The table of the item that this view lists. */
    protected CommandProviderData tableOf(ItemData anItem) {
        return anItem.getCommandProviderData();
    }

    protected Class<? extends AbstractCommandEditorView> editorView() {
        return CommandEditorView.class;
    }

    protected String titlePrefix() {
        return "Commands for ";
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
        Optional<LocationData> resolvedLocation = AdventureRouteResolver.resolveLocationOrForward(resolvedAdventure.get(), event);
        if (resolvedLocation.isEmpty()) {
            return;
        }
        queryParameters = event.getLocation().getQueryParameters();
        final Optional<String> optionalItemId = event.getRouteParameters().get(RouteIds.ITEM_ID.getValue());
        if (optionalItemId.isPresent()) {
            Optional<ItemData> resolvedItem = AdventureRouteResolver.resolveItemOrForward(
                    resolvedAdventure.get(), resolvedLocation.get(), event);
            if (resolvedItem.isEmpty()) {
                return;
            }
            pageTitle = titlePrefix() + ViewSupporter.getDescriptionText(resolvedItem.get().getDescriptionData());
            setData(resolvedAdventure.get(), resolvedLocation.get(), resolvedItem.get());
        } else {
            pageTitle = titlePrefix() + ViewSupporter.getDescriptionText(resolvedLocation.get().getDescriptionData());
            setData(resolvedAdventure.get(), resolvedLocation.get());
        }
    }

    private GridListDataView<CommandData> fillGrid(CommandProviderData aCommandProviderData) {
        final List<CommandData> rows = new ArrayList<>();
        for (CommandChainData chain : aCommandProviderData.getAvailableCommands().values()) {
            rows.addAll(chain.getCommands());
        }
        return grid.showCommands(rows);
    }

    private void setData(AdventureData anAdventureData, LocationData aLocationData, ItemData anItemData) {
        itemData = anItemData;
        populate(anAdventureData, aLocationData);
    }

    private void setData(AdventureData anAdventureData, LocationData aLocationData) {
        itemData = null;
        populate(anAdventureData, aLocationData);
    }

    private void populate(AdventureData anAdventureData, LocationData aLocationData) {
        adventureData = anAdventureData;
        locationData = aLocationData;

        commandProviderData = itemData != null
                ? tableOf(itemData)
                : locationData.getCommandProviderData();

        grid.setFormatter(new PreconditionActionFormatter(adventureData));
        gridListDataView = fillGrid(commandProviderData);
    }

    private void navigateToCommandEditor(String aCommandId) {
        if (itemData != null) {
            UI.getCurrent().navigate(editorView(), new RouteParameters(
                      new RouteParam(RouteIds.COMMAND_ID.getValue(), aCommandId),
                      new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                      new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                      new RouteParam(RouteIds.ITEM_ID.getValue(), itemData.getId())), queryParameters);
        } else {
            UI.getCurrent().navigate(editorView(), new RouteParameters(
                      new RouteParam(RouteIds.COMMAND_ID.getValue(), aCommandId),
                      new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                      new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())), queryParameters);
        }
    }

    /**
     * Test seam: the deletion logic behind the grid's context-menu "Delete" item, callable
     * directly since there's no way to simulate a real context-menu click in a browserless test.
     * Removes the command from whichever chain actually contains it (found by id, not by
     * re-deriving a spec from the command's current description), dropping the chain entry
     * entirely once it's empty.
     */
    void deleteCommand(CommandData aCommand) {
        commandProviderData.findChainIdContaining(aCommand).ifPresent(chainId -> {
            CommandChainData chain = commandProviderData.getAvailableCommands().get(chainId);
            chain.getCommands().remove(aCommand);
            if (chain.getCommands().isEmpty()) {
                commandProviderData.getAvailableCommands().remove(chainId);
            }
        });
        gridListDataView.removeItem(aCommand);
        if (itemData != null) {
            itemService.saveItem(itemData);
        } else {
            adventureService.saveLocationData(locationData);
        }
        gridListDataView.refreshAll();
    }

    /**
     * Package-private for testing, mirroring {@code CommandListEditorView}: GridContextMenu item
     * clicks can't be driven from a browserless test, so the confirmation dialog (and its confirm
     * listener) is built in isolation from the click that opens it.
     */
    ConfirmDialog buildDeleteConfirmDialog(CommandData aCommand) {
        ConfirmDialog dialog = ViewSupporter.getConfirmDialog("Delete Command", "command",
                ViewSupporter.formatDescription(aCommand.getCommandDescription()));
        dialog.addConfirmListener(_ -> deleteCommand(aCommand));
        return dialog;
    }
}


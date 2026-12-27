package com.pdg.adventure.view.location;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.grid.contextmenu.GridMenuItem;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.component.EntityList;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.GridProvider;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.ViewHints;

@Route(value = "author/adventures/:adventureId/locations", layout = LocationsMainLayout.class)
@PageTitle("Locations")
@RolesAllowed("ROLE_AUTHOR")
public class LocationsMenuView extends VerticalLayout implements BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final EntityList<LocationDescriptionAdapter> list;

    private transient AdventureData adventureData;

    private final ComboBox<LocationData> entryLocationSelector;
    private final Button create;
    private final Button edit;
    private final Button world;
    private final Button backButton;
    private final Span numberOfLocations;

    public LocationsMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {

        setSizeFull();

        adventureService = anAdventureService;
        accessService = anAccessService;

        entryLocationSelector = getEntryLocation();
        entryLocationSelector.setTooltipText("This is the location where a new adventures start.");
        // Picking a location here sets it as the adventure's start (and persists it) -- a discoverable
        // alternative to the "Select as start" context-menu item, sharing the same setStartLocation() path.
        entryLocationSelector.addValueChangeListener(event -> {
            if (event.isFromClient() && event.getValue() != null) {
                setStartLocation(event.getValue());
            }
        });

        numberOfLocations = new Span();

        // The adventure's world map; a drill-down like Edit, so it is a plain navigation that adds a history entry.
        world = new Button("The World", VaadinIcon.GLOBE.create(), _ -> {
            UI.getCurrent().navigate(LocationMapView.class,
                                     new RouteParameters(
                                             new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())));
        });

        list = new EntityList<>(createLocationsGrid(), "Find location",
                                "Find locations by ID, noun or any text in its short description",
                                (location, term) -> matchesTerm(location.getNoun(), term)
                                                    || matchesTerm(location.getShortDescription(), term)
                                                    || matchesTerm(location.getId(), term));
        setUpContextMenu();

        edit = new Button("Edit Location", _ -> list.selected().ifPresent(
                location -> navigateToLocationEditor(location.getId())));
        list.enableWithSelection(edit);

        create = new Button("Create Location", _ -> {
            UI.getCurrent().navigate(LocationEditorView.class, new RouteParameters(
//                            new RouteParam(RouteIds.LOCATION_ID.getValue(), "new"),
                      new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())));
        });

        backButton = new Button("Back", _ -> {
            HistoryNavigation.navigateUp(AdventureEditorView.class,
                                         new RouteParameters(
                                                 new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())));
        });
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(entryLocationSelector, numberOfLocations, world, edit, create, backButton);
        leftSide.setMaxWidth("25%");
        leftSide.setMinWidth("25%");
        leftSide.setWidth("25%");

        VerticalLayout rightSide = new VerticalLayout(list.searchField(), ViewHints.doubleClickEditHint(),
                                                      list.grid());
        rightSide.setSizeFull();

        HorizontalLayout jumpRow = new HorizontalLayout(leftSide, rightSide);
        jumpRow.setSizeFull();

        setMargin(true);
        setPadding(true);

        add(jumpRow);
    }

    private ComboBox<LocationData> getEntryLocation() {
        ComboBox<LocationData> field = new ComboBox<>("Entry location");
        field.setItemLabelGenerator(DescriptionTexts::getLocationsShortedDescription);
        return field;
    }

    /** Single source of truth for setting (and persisting) the adventure's start location. */
    private void setStartLocation(LocationData aLocation) {
        adventureData.setCurrentLocationId(aLocation.getId());
        adventureService.saveAdventureData(adventureData);
    }


    private Grid<LocationDescriptionAdapter> createLocationsGrid() {
        GridProvider<LocationDescriptionAdapter> gridProvider = new GridProvider<>(LocationDescriptionAdapter.class);
        gridProvider.hideIdColumn();

        Grid<LocationDescriptionAdapter> grid = gridProvider.getGrid();

        Span lumenHeader = new Span("Lumen");
        lumenHeader.getElement().setAttribute(TITLE_TXT, "Whether the location is lit (1 = lit, 0 = dark)");
        grid.addColumn(LocationDescriptionAdapter::getLumen).setHeader(lumenHeader).setAutoWidth(true);

        Span usedHeader = new Span("Used");
        usedHeader.getElement().setAttribute(TITLE_TXT, "How many exits lead to this location");
        grid.addColumn(LocationDescriptionAdapter::getUsageCount).setHeader(usedHeader).setAutoWidth(true);

        Span commandsHeader = new Span("Commands");
        commandsHeader.getElement().setAttribute(TITLE_TXT, "How many commands are defined in this location");
        grid.addColumn(LocationDescriptionAdapter::getCommandCount).setHeader(commandsHeader).setAutoWidth(true);

        ViewHints.setSize(grid);
        grid.setEmptyStateText("No locations found. Create some to get the story going.");

        return grid;
    }

    /** Edit, Select as start, Find Usage, the long description between two lines, Delete. */
    private void setUpContextMenu() {
        list.onOpen("Edit", location -> navigateToLocationEditor(location.getId()));
        list.addAction("Select as start", adapter -> {
            LocationData loc = adventureData.getLocationData().get(adapter.getId());
            if (loc != null) {
                setStartLocation(loc);
                entryLocationSelector.setValue(loc);
            }
        });
        list.usages("location", DescriptionTexts::nameOf,
                    location -> LocationUsageTracker.findLocationUsages(adventureData, location.getId()));

        GridContextMenu<LocationDescriptionAdapter> contextMenu = list.contextMenu();
        contextMenu.addComponent(new Hr());
        GridMenuItem<LocationDescriptionAdapter> locationDetailItem = contextMenu.addItem("LocationId");
        contextMenu.setDynamicContentProvider(context -> {
            LocationDescriptionAdapter location = context.item();
            // Do not show context menu when header is clicked
            if (location == null) {
                return false;
            }
            locationDetailItem.scrollIntoView();
            locationDetailItem.setText(location.getLongDescription());
            return true;
        });
        contextMenu.addComponent(new Hr());

        list.onDelete(this::delete);
        list.onBlockedDelete((location, usageCount) -> {
            Notification notification = Notification.show(
                    "Cannot delete location '" + DescriptionTexts.nameOf(location) +
                    "' because it is still referenced " + usageCount +
                    " time(s). Please remove those references first.",
                    5000, Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        });
    }

    private boolean matchesTerm(String value, String searchTerm) {
        return value.toLowerCase(Locale.ROOT).contains(searchTerm);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        setAdventureData(resolvedAdventure.get());
    }

    private void setAdventureData(AdventureData anAdventureData) {
        adventureData = anAdventureData;
        fillGUI();
    }

    private void fillGUI() {
        List<LocationData> locations = new ArrayList<>(adventureData.getLocationData().values());
        numberOfLocations.setText("Locations: " + locations.size());
        entryLocationSelector.setItems(locations);
        entryLocationSelector.setValue(adventureData.getLocationData().get(adventureData.getCurrentLocationId()));
        List<LocationDescriptionAdapter> locationDescriptions = new ArrayList<>(locations.size());
        for (LocationData location : locations) {
            int usageCount = LocationUsageTracker.countLocationUsages(adventureData, location.getId());
            locationDescriptions.add(new LocationDescriptionAdapter(location, usageCount));
        }
        list.setItems(locationDescriptions);
    }

    private void navigateToLocationEditor(String aLocationId) {
        UI.getCurrent().navigate(LocationEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.LOCATION_ID.getValue(), aLocationId),
                                                     new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                    adventureData.getId())));
    }

    /** Deleting the start location clears it. */
    private void delete(LocationDescriptionAdapter aLocation) {
        String locationId = aLocation.getId();
        adventureData.getLocationData().remove(locationId);
        if (locationId.equals(adventureData.getCurrentLocationId())) {
            adventureData.setCurrentLocationId("");
            entryLocationSelector.clear();
        }
        adventureService.saveAdventureData(adventureData);
        fillGUI();
    }

    EntityList<LocationDescriptionAdapter> list() {
        return list;
    }

    private static final String TITLE_TXT = "Title";

}

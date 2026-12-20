package com.pdg.adventure.view.location;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.Optional;

import static com.pdg.adventure.model.Word.Type.ADJECTIVE;
import static com.pdg.adventure.model.Word.Type.NOUN;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.command.CommandsMenuView;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.direction.DirectionsMenuView;
import com.pdg.adventure.view.item.ItemsMenuView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.DescriptionTexts;

@Route(value = "author/adventures/:adventureId/locations/:locationId/edit", layout = LocationsMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/new", layout = LocationsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class LocationEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeLeaveObserver, BeforeEnterObserver {

    private static final int MIN_LUMEN = 0;
    private static final int MAX_LUMEN = 100;
    private static final int LUMEN_STEP = 1;
    private static final int MIN_ITEMS = 1;
    private static final String TOO_FEW_ITEMS = "It must be possible to hold at least one thing";

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final EditorLifecycle<LocationViewModel> lifecycle;
    private final VocabularyPickerField adjectiveSelector;
    private final VocabularyPickerField nounSelector;
    private final ComboBox<PictureData> pictureSelector;

    private String pageTitle;

    private transient String locationId;
    private transient LocationData locationData;
    private transient AdventureData adventureData;

    public LocationEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {

        setSizeFull();

        adventureService = anAdventureService;
        accessService = anAccessService;
        lifecycle = new EditorLifecycle<>(LocationViewModel.class, "the location");
        lifecycle.onBack(() -> new EditorLifecycle.BackTarget(LocationsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));
        lifecycle.onSave(this::save);
        final Binder<LocationViewModel> binder = lifecycle.binder();

        locationData = new LocationData();
        locationId = locationData.getId();

        adjectiveSelector = new VocabularyPickerField("Adjective", "The qualifier for this location.");

        nounSelector = new VocabularyPickerField("Noun", "The main theme of this location.");
        nounSelector.setPlaceholder("Select a noun (required)");

        TextField locationIdTF = getLocationIdTF();
        TextField adventureIdTF = getAdventureIdTF();
        TextArea shortDescription = getShortDescTextArea();
        TextArea longDescription = getLongDescTextArea();
        IntegerField lumen = getLumenField();
        IntegerField maxThings = getMaxThingsField();
        IntegerField exits = getExitsField();
        IntegerField commands = getCommandsField();
        pictureSelector = getPictureSelector();

        // Bind fields
        binder.forField(nounSelector).asRequired("Noun is required")
              .withValidator(word -> word != null && !word.getText().isEmpty(), "Please select a noun with text")
              .bind(LocationViewModel::getNoun, LocationViewModel::setNoun);
        binder.forField(adjectiveSelector).bind(LocationViewModel::getAdjective, LocationViewModel::setAdjective);
        binder.bind(shortDescription, LocationViewModel::getShortDescription, LocationViewModel::setShortDescription);
        binder.bind(longDescription, LocationViewModel::getLongDescription, LocationViewModel::setLongDescription);
        binder.forField(lumen).asRequired("Lumen is required")
              .withValidator(value -> value >= MIN_LUMEN && value <= MAX_LUMEN,
                             "Lumen must be between " + MIN_LUMEN + " and " + MAX_LUMEN)
              .bind(LocationViewModel::getLumen, LocationViewModel::setLumen);
        binder.forField(maxThings).asRequired("Maximum number of things is required")
              .withValidator(value -> value >= MIN_ITEMS, TOO_FEW_ITEMS)
              .bind(LocationViewModel::getMaxItems, LocationViewModel::setMaxItems);
        binder.forField(pictureSelector)
              .withConverter(
                      picture -> picture == null ? null : picture.getId(),
                      id -> id == null ? null : adventureData.getPictureData().get(id))
              .bind(LocationViewModel::getPictureId, LocationViewModel::setPictureId);
        binder.bindReadOnly(locationIdTF, LocationViewModel::getId);
        binder.bindReadOnly(adventureIdTF, LocationViewModel::getAdventureId);
        binder.bindReadOnly(exits, LocationViewModel::getNumberOfExits);
        binder.bindReadOnly(commands, LocationViewModel::getNumberOfCommands);

        HorizontalLayout h1 = new HorizontalLayout(adjectiveSelector, nounSelector, exits, commands);
        HorizontalLayout h2 = new HorizontalLayout(lumen, maxThings, pictureSelector);

        VerticalLayout hl = new VerticalLayout(h1, h2);

        Button manageCommands = new Button("Manage Commands");
        manageCommands.addClickListener(_ -> UI.getCurrent().navigate(CommandsMenuView.class, new RouteParameters(
                                                           new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                                                           new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));

        Button manageItems = new Button("Manage Items");
        manageItems.addClickListener(_ -> UI.getCurrent().navigate(ItemsMenuView.class, new RouteParameters(
                                                        new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                                                        new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));

        Button manageExits = new Button("Manage Exits");
        manageExits.addClickListener(_ -> UI.getCurrent().navigate(DirectionsMenuView.class, new RouteParameters(
                                                        new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                                                        new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));

        setMargin(true);
        setPadding(true);

        HorizontalLayout commandRow = new HorizontalLayout(manageCommands, manageItems, manageExits);
        HorizontalLayout idRow = new HorizontalLayout(locationIdTF, adventureIdTF);
        add(idRow, hl, shortDescription, longDescription, commandRow, lifecycle.buttons());
    }

    private TextField getLocationIdTF() {
        TextField field = new TextField("Location ID");
        field.setReadOnly(true);
        return field;
    }

    private TextField getAdventureIdTF() {
        TextField field = new TextField("Adventure ID");
        field.setReadOnly(true);
        return field;
    }

    private TextArea getShortDescTextArea() {
        TextArea field = new TextArea("Short description");
        field.setWidth("95%");
        field.setMinHeight("100px");
        field.setMaxHeight("150px");
        field.setTooltipText("If left empty, this will be derived from the provided noun and verb.");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private TextArea getLongDescTextArea() {
        TextArea field = new TextArea("Long description");
        field.setWidth("95%");
        field.setMinHeight("200px");
        field.setMaxHeight("350px");
        field.setTooltipText("If left empty, this will be derived from the short description.");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private IntegerField getLumenField() {
        IntegerField field = new IntegerField("Lighting (Lumen)");
        field.setMax(MAX_LUMEN);
        field.setMin(MIN_LUMEN);
        field.setStep(LUMEN_STEP);
        field.setTooltipText(
                "Set the lighting of this location. (" + MAX_LUMEN + " = max, " + MIN_LUMEN + " = total darkness)");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private IntegerField getMaxThingsField() {
        IntegerField field = new IntegerField("Maximum number of things");
        field.setMin(MIN_ITEMS);
        // the field checks its minimum before the binder does, and would turn red without a word
        field.setI18n(new IntegerField.IntegerFieldI18n().setMinErrorMessage(TOO_FEW_ITEMS));
        field.setStepButtonsVisible(true);
        field.setWidth("15em"); // the label is cut off at the default width
        field.setTooltipText("How many things can lie here, e.g. when the player drops them.");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private IntegerField getExitsField() {
        IntegerField field = new IntegerField("Number of exits");
        field.setReadOnly(true);
        return field;
    }

    private IntegerField getCommandsField() {
        IntegerField field = new IntegerField("Number of commands");
        field.setReadOnly(true);
        return field;
    }

    private ComboBox<PictureData> getPictureSelector() {
        ComboBox<PictureData> field = new ComboBox<>("Default Picture");
        field.setItemLabelGenerator(PictureData::getName);
        field.setClearButtonVisible(true);
        field.setTooltipText(
                "Shown automatically the first time the player arrives here, and every time they look.");
        return field;
    }

    private void save(LocationViewModel aLocation) {
        final LocationData data = aLocation.getData();
        LocationCreator.syncItemContainerDescription(data);
        adventureData.getLocationData().put(aLocation.getId(), data);
        adventureService.saveAdventureData(adventureData);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        final Optional<String> optionalLocationId = event.getRouteParameters().get(RouteIds.LOCATION_ID.getValue());
        optionalLocationId.ifPresent(id -> locationId = id);
        setData(resolvedAdventure.get());
        pageTitle = optionalLocationId.isPresent()
                ? "Edit Location: " + DescriptionTexts.getDescriptionText(locationData.getDescriptionData())
                : "New Location";
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        lifecycle.beforeLeave(event);
    }

    private void setData(AdventureData anAdventureData) {
        adventureData = anAdventureData;
        locationData = adventureData.getLocationData().getOrDefault(locationId, new LocationData());
        locationId = locationData.getId();

        VocabularyData vocabularyData = adventureData.getVocabularyData();
        pictureSelector.setItems(new java.util.ArrayList<>(adventureData.getPictureData().values()));
        adjectiveSelector.populate(vocabularyData.getWords(ADJECTIVE));
        nounSelector.populate(vocabularyData.getWords(NOUN));

        final LocationViewModel location = new LocationViewModel(locationData);
        location.setAdventureId(adventureData.getId());
        lifecycle.load(location);
    }

}

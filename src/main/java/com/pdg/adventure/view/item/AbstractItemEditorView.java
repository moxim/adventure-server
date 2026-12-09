package com.pdg.adventure.view.item;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static com.pdg.adventure.model.Word.Type.ADJECTIVE;
import static com.pdg.adventure.model.Word.Type.NOUN;

import com.pdg.adventure.model.*;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.adventure.AdventuresMainLayout;
import com.pdg.adventure.view.command.CommandsMenuView;
import com.pdg.adventure.view.command.OrdersMenuView;
import com.pdg.adventure.view.component.ResetBackSaveView;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.support.ItemTree;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewSupporter;

/**
 * The item editor. The routes are on the subclasses: Vaadin's {@code @RouteAlias} is inherited, so a subclass of a
 * routed editor would claim that editor's URLs too.
 */
public abstract class AbstractItemEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeLeaveObserver, BeforeEnterObserver {

    private static final Logger LOG = LoggerFactory.getLogger(AbstractItemEditorView.class);

    private static final int MIN_LUMEN = 0;
    private static final int MAX_LUMEN = 100;
    private static final int LUMEN_STEP = 1;
    private static final int MIN_WEIGHT = 0;
    private static final int WEIGHT_STEP = 1;

    // Which item list the editor was opened from, so leaving it returns there. Without it, the editor belongs to
    // the item list of its location.
    // TODO: Review needed — an editor URL without this parameter (a bookmark made before, a typed address, a link
    //  that does not set it) leads back to the location's item list. Confirm that is the wanted default.
    private static final String FROM_QUERY_PARAM = "from";
    private static final String FROM_ALL_ITEMS = "all-items";

    private final transient AdventureService adventureService;
    private final transient ItemService itemService;
    private final transient AdventureAccessService accessService;
    private final Binder<ItemViewModel> binder;
    private final VocabularyPickerField adjectiveSelector;
    private final VocabularyPickerField nounSelector;

    private Button saveButton;
    private Button resetButton;
    private Button commandsButton;
    private final Button contentsButton;
    private final Button ordersButton;
    private final Checkbox canHoldThings;
    private String pageTitle;

    private transient String itemId;
    private transient ItemData itemData;
    private transient ItemViewModel ivm;
    private transient AdventureData adventureData;
    private transient LocationData locationData;
    // the location's container, or the item that holds the edited one
    private transient ItemContainerData parentContainer;
    private transient boolean existingItem;
    private transient QueryParameters queryParameters = QueryParameters.empty();

    protected AbstractItemEditorView(AdventureService anAdventureService, ItemService anItemService,
                          AdventureAccessService anAccessService) {

        setSizeFull();

        adventureService = anAdventureService;
        itemService = anItemService;
        accessService = anAccessService;
        binder = new Binder<>(ItemViewModel.class);

        itemData = new ItemData();
        itemId = itemData.getId();

        adjectiveSelector = new VocabularyPickerField("Adjective", "The qualifier for this item.");
        nounSelector = new VocabularyPickerField("Noun", "The main theme of this item.");
        nounSelector.setPlaceholder("Select a noun (required)");

        TextField itemIdTF = getItemIdTF();
        TextField adventureIdTF = getAdventureIdTF();
        TextField locationIdTF = getLocationIdTF();
        TextArea shortDescription = getShortDescTextArea();
        TextArea longDescription = getLongDescTextArea();
        IntegerField lumen = getLumenField();
        IntegerField weight = getWeightField();

        // Checkboxes for item properties
        final var isContainableCheckbox = createIsContainableCheckbox();

        Checkbox isWearableCheckbox = new Checkbox("Is wearable");
        isWearableCheckbox.setTooltipText("If checked, this item can be worn by the player.");

        Checkbox isWornCheckbox = new Checkbox("Is worn");
        isWornCheckbox.setTooltipText("If checked, this item starts out being worn.");

        commandsButton = new Button("Manage Commands", _ ->
                UI.getCurrent().navigate(CommandsMenuView.class, new RouteParameters(
                        new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                        new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                        new RouteParam(RouteIds.ITEM_ID.getValue(), itemId)), queryParameters)
        );
        commandsButton.setEnabled(false);

        ordersButton = new Button("Orders", _ ->
                UI.getCurrent().navigate(OrdersMenuView.class, itemRoute(itemId), queryParameters));
        ordersButton.setEnabled(false);

        canHoldThings = new Checkbox("Can hold things");
        canHoldThings.setTooltipText("If checked, other items can be in this one, like a bag or a character.");
        IntegerField maxThings = new IntegerField("Maximum number of things");
        maxThings.setMin(1);
        maxThings.setStepButtonsVisible(true);
        maxThings.setWidth("15em"); // the label is cut off at the default width
        maxThings.setEnabled(false);
        IntegerField maxWeight = new IntegerField("Maximum weight");
        maxWeight.setMin(MIN_WEIGHT);
        maxWeight.setPlaceholder("unlimited");
        maxWeight.setClearButtonVisible(true);
        maxWeight.setEnabled(false);
        canHoldThings.addValueChangeListener(event -> {
            maxThings.setEnabled(event.getValue());
            maxWeight.setEnabled(event.getValue());
        });

        contentsButton = new Button("Contents", _ ->
                UI.getCurrent().navigate(ItemContentsMenuView.class, itemRoute(itemId)));
        contentsButton.setEnabled(false);

        final ResetBackSaveView resetBackSaveView = setUpNavigationButtons();

        // Bind fields
        binder.forField(nounSelector).asRequired("Noun is required")
              .withValidator(word -> word != null && !word.getText().isEmpty(), "Please select a noun with text")
              .bind(ItemViewModel::getNoun, ItemViewModel::setNoun);
        binder.forField(adjectiveSelector).bind(ItemViewModel::getAdjective, ItemViewModel::setAdjective);
        binder.bind(shortDescription, ItemViewModel::getShortDescription, ItemViewModel::setShortDescription);
        binder.bind(longDescription, ItemViewModel::getLongDescription, ItemViewModel::setLongDescription);
        binder.bind(isContainableCheckbox, ItemViewModel::isContainable, ItemViewModel::setContainable);
        binder.bind(isWearableCheckbox, ItemViewModel::isWearable, ItemViewModel::setWearable);
        binder.bind(isWornCheckbox, ItemViewModel::isWorn, ItemViewModel::setWorn);
        binder.bind(canHoldThings, ItemViewModel::isCanHoldThings, ItemViewModel::setCanHoldThings);
        binder.forField(maxThings).asRequired("Maximum number of things is required")
              .withValidator(value -> value >= 1, "It must be possible to hold at least one thing")
              .bind(ItemViewModel::getMaxThings, ItemViewModel::setMaxThings);
        binder.forField(maxWeight)
              .withValidator(value -> value == null || value >= MIN_WEIGHT, "Weight must not be negative")
              .bind(ItemViewModel::getMaxWeight, ItemViewModel::setMaxWeight);
        binder.forField(lumen).asRequired("Lumen is required")
              .withValidator(value -> value >= MIN_LUMEN && value <= MAX_LUMEN,
                             "Lumen must be between " + MIN_LUMEN + " and " + MAX_LUMEN)
              .bind(ItemViewModel::getLumen, ItemViewModel::setLumen);
        binder.forField(weight).asRequired("Weight is required")
              .withValidator(value -> value >= MIN_WEIGHT, "Weight must not be negative")
              .bind(ItemViewModel::getWeight, ItemViewModel::setWeight);
        binder.bindReadOnly(itemIdTF, ItemViewModel::getId);
        binder.bindReadOnly(locationIdTF, ItemViewModel::getLocationId);
        binder.bindReadOnly(adventureIdTF, ItemViewModel::getAdventureId);

        binder.addStatusChangeListener(event -> {
            boolean isValid = event.getBinder().isValid();
            boolean hasChanges = event.getBinder().hasChanges();

            saveButton.setEnabled(hasChanges && isValid);
            resetButton.setEnabled(hasChanges);
        });

        HorizontalLayout h1 = new HorizontalLayout(adjectiveSelector, nounSelector);
        HorizontalLayout h2 = new HorizontalLayout(lumen, weight);
        HorizontalLayout checkboxRow = new HorizontalLayout(isContainableCheckbox, isWearableCheckbox, isWornCheckbox,
                                                            commandsButton, ordersButton);
        checkboxRow.setSpacing(true);
        checkboxRow.setAlignItems(Alignment.CENTER);

        HorizontalLayout holdingRow = new HorizontalLayout(canHoldThings, maxThings, maxWeight, contentsButton);
        holdingRow.setAlignItems(Alignment.BASELINE);

        setMargin(true);
        setPadding(true);

        HorizontalLayout idRow = new HorizontalLayout(itemIdTF, locationIdTF, adventureIdTF);
        add(idRow, h1, h2, shortDescription, longDescription, checkboxRow, holdingRow, resetBackSaveView);
    }

    private Checkbox createIsContainableCheckbox() {
        Checkbox isContainableCheckbox = new Checkbox("Can be picked up / Is containable");
        isContainableCheckbox.setTooltipText("If checked, this item can be picked up and placed in containers.");

        // Add value change listener to handle both checking and unchecking
        isContainableCheckbox.addValueChangeListener(event -> {
            // Only process user interactions, not programmatic changes
            if (!event.isFromClient()) {
                return;
            }

            if (Boolean.TRUE.equals(event.getValue())) {
                binder.writeBeanIfValid(ivm);
            }
        });

        return isContainableCheckbox;
    }

    private TextField getItemIdTF() {
        TextField field = new TextField("Item ID");
        field.setReadOnly(true);
        return field;
    }

    private TextField getAdventureIdTF() {
        TextField field = new TextField("Adventure ID");
        field.setReadOnly(true);
        return field;
    }

    private TextField getLocationIdTF() {
        TextField field = new TextField("Location ID");
        field.setReadOnly(true);
        return field;
    }

    private TextArea getShortDescTextArea() {
        TextArea field = new TextArea("Short description");
        field.setWidth("95%");
        field.setMinHeight("100px");
        field.setMaxHeight("150px");
        field.setTooltipText("If left empty, this will be derived from the provided noun and adjective.");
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
                "Set how much light this item emits, e.g. a lit torch. (" + MAX_LUMEN + " = max, " + MIN_LUMEN
                + " = none)");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private IntegerField getWeightField() {
        IntegerField field = new IntegerField("Weight");
        field.setMin(MIN_WEIGHT);
        field.setStep(WEIGHT_STEP);
        field.setStepButtonsVisible(true);
        field.setTooltipText("How heavy this item is (" + MIN_WEIGHT + " = weightless, default 1).");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private ResetBackSaveView setUpNavigationButtons() {
        final ResetBackSaveView resetBackSaveView = new ResetBackSaveView();

        Button backButton = resetBackSaveView.getBack();
        saveButton = resetBackSaveView.getSave();
        resetButton = resetBackSaveView.getReset();
        resetButton.setEnabled(false);

        backButton.addClickListener(_ -> navigateBack());
        saveButton.addClickListener(_ -> validateSave(ivm));
        resetButton.addClickListener(_ -> binder.readBean(ivm));
        resetBackSaveView.getCancel().addClickShortcut(Key.ESCAPE);

        return resetBackSaveView;
    }

    /** The query parameters that tell the editor it was opened from the {@link AllItemsMenuView}. */
    static QueryParameters openedFromAllItems() {
        return QueryParameters.of(FROM_QUERY_PARAM, FROM_ALL_ITEMS);
    }

    private void navigateBack() {
        if (queryParameters.getParameters().getOrDefault(FROM_QUERY_PARAM, List.of()).contains(FROM_ALL_ITEMS)) {
            HistoryNavigation.navigateUp(AllItemsMenuView.class, new RouteParameters(
                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())), binder.hasChanges());
        } else if (parentContainer != locationData.getItemContainerData()) {
            HistoryNavigation.navigateUp(ItemContentsMenuView.class, itemRoute(parentContainer.getId()),
                                         binder.hasChanges());
        } else {
            HistoryNavigation.navigateUp(ItemsMenuView.class, new RouteParameters(
                    new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())), binder.hasChanges());
        }
    }

    private RouteParameters itemRoute(String anItemId) {
        return new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                                   new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                                   new RouteParam(RouteIds.ITEM_ID.getValue(), anItemId));
    }

    private void validateSave(ItemViewModel anItemViewModel) {
        try {
            if (binder.validate().isOk() && !refusesToStopHolding()) {
                binder.writeBean(anItemViewModel);
                final ItemData modelItemData = anItemViewModel.getData();
                final ItemData form = inChosenForm(modelItemData, anItemViewModel);

                form.setAdventureId(adventureData.getId());
                form.setLocationId(locationData.getId());
                form.setParentContainerId(parentContainer.getId());

                // Save item to its collection first (required for @DBRef to work)
                ItemData savedItem = itemService.saveItem(form);
                putIntoParent(savedItem);

                // Save the adventure data (updates the @DBRef references)
                adventureData.getLocationData().put(locationData.getId(), locationData);
                adventureService.saveAdventureData(adventureData);

                // only now does nothing refer to the document of the item's former shape
                if (existingItem && form != modelItemData) {
                    itemService.removeSupersededDocument(modelItemData);
                }

                navigateBack();
            }
        } catch (Exception e) {
            LOG.error(e.getMessage());
        }
    }

    /**
     * An item that holds things is another class of data than one that does not. Answers the item itself, or a copy
     * in the other form if "Can hold things" was changed.
     */
    private static ItemData inChosenForm(ItemData anItem, ItemViewModel aModel) {
        ItemData form = anItem;
        if (aModel.isCanHoldThings() != (anItem instanceof ItemContainerData)) {
            form = aModel.isCanHoldThings() ? new ItemContainerData(anItem.getId()) : new ItemData();
            anItem.copyAttributesTo(form);
        }
        if (form instanceof ItemContainerData holder) {
            holder.setMaxSize(aModel.getMaxThings());
            holder.setMaxWeight(aModel.getMaxWeight());
        }
        return form;
    }

    private void putIntoParent(ItemData anItem) {
        List<ItemData> items = parentContainer.getItems();
        for (int i = 0; i < items.size(); i++) {
            ItemData item = items.get(i);
            if (item != null && item.getId().equals(anItem.getId())) {
                items.set(i, anItem);
                return;
            }
        }
        items.add(anItem);
    }

    /** What is in an item, or put there by a command, would be left without a place if it stopped holding things. */
    // TODO: Review needed — the item's own commands that name its contents block unticking too, although they do not
    //  block deleting the item.
    private boolean refusesToStopHolding() {
        if (canHoldThings.getValue() || !(itemData instanceof ItemContainerData holder)) {
            return false;
        }
        long held = holder.getItems().stream().filter(Objects::nonNull).count();
        int uses = ItemUsageTracker.findContentsUsages(adventureData, holder.getId()).size();
        if (held == 0 && uses == 0) {
            return false;
        }
        String reason = held > 0 ? "it still holds " + held + " thing(s)" : uses + " command(s) use its contents";
        Notification.show("'Can hold things' cannot be unticked because " + reason + ".", 5000,
                          Notification.Position.MIDDLE).addThemeVariants(NotificationVariant.LUMO_ERROR);
        return true;
    }

    /** The id of the item to edit as the route names it; empty for a new item. */
    Optional<String> editedItemId(BeforeEnterEvent event) {
        return event.getRouteParameters().get(RouteIds.ITEM_ID.getValue());
    }

    /** Where a new item goes. Empty when the route names no such place, after forwarding elsewhere. */
    Optional<ItemContainerData> containerForNewItem(AdventureData anAdventureData, LocationData aLocationData,
                                                    BeforeEnterEvent event) {
        return Optional.of(aLocationData.getItemContainerData());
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
        Optional<ItemContainerData> newItemContainer =
                containerForNewItem(resolvedAdventure.get(), resolvedLocation.get(), event);
        if (newItemContainer.isEmpty()) {
            return;
        }
        final Optional<String> optionalItemId = editedItemId(event);
        optionalItemId.ifPresent(id -> itemId = id);
        queryParameters = event.getLocation().getQueryParameters();
        setData(resolvedAdventure.get(), resolvedLocation.get(), newItemContainer.get());
        pageTitle = optionalItemId.isPresent()
                ? "Edit Item: " + ViewSupporter.getDescriptionText(itemData.getDescriptionData())
                : "New Item";
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        AdventuresMainLayout.checkIfUserWantsToLeavePage(event, binder.hasChanges());
    }

    private void setData(AdventureData anAdventureData, LocationData aLocationData,
                         ItemContainerData aNewItemContainer) {
        adventureData = anAdventureData;
        locationData = aLocationData;

        // Load the item from memory or create a new one. A new ItemData already carries a (ULID) id, so "is this an
        // existing item?" must be answered by where it is found, not by whether the id is non-empty.
        Optional<ItemTree.Placed> placed = (itemId != null && !itemId.isEmpty())
                ? ItemTree.find(locationData.getItemContainerData(), itemId)
                : Optional.empty();
        existingItem = placed.isPresent();
        itemData = placed.map(ItemTree.Placed::item).orElseGet(ItemData::new);
        parentContainer = placed.map(ItemTree.Placed::parent).orElse(aNewItemContainer);
        itemId = itemData.getId();
        itemData.setAdventureId(adventureData.getId());
        itemData.setLocationId(locationData.getId());

        VocabularyData vocabularyData = adventureData.getVocabularyData();
        adjectiveSelector.populate(vocabularyData.getWords(ADJECTIVE));
        if (itemData.getDescriptionData() != null && itemData.getDescriptionData().getAdjective() == null) {
            adjectiveSelector.setHelperText("Why not give this a descriptive adjective?");
        }
        nounSelector.populate(vocabularyData.getWords(NOUN));
        if (itemData.getDescriptionData() != null && itemData.getDescriptionData().getNoun() == null) {
            nounSelector.setHelperText("Give this a descriptive name.");
        }

        saveButton.setEnabled(false);
        // Commands live on the persisted item; only offer them for an item already in the container.
        // Saving commands for an unsaved item would create a dangling document.
        commandsButton.setEnabled(existingItem);
        ordersButton.setText("Orders (" + itemData.getOrdersData().countCommands() + ")");
        ordersButton.setEnabled(existingItem);
        contentsButton.setEnabled(existingItem && itemData instanceof ItemContainerData);
        ivm = new ItemViewModel(itemData);

        binder.readBean(ivm);
    }
}

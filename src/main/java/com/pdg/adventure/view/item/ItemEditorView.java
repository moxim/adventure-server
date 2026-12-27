package com.pdg.adventure.view.item;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.pdg.adventure.model.Word.Type.ADJECTIVE;
import static com.pdg.adventure.model.Word.Type.NOUN;

import com.pdg.adventure.model.*;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.command.CommandsMenuView;
import com.pdg.adventure.view.command.OrdersMenuView;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.support.ItemTree;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.UserDialogs;
import com.pdg.adventure.view.support.DescriptionTexts;

/**
 * The editor of an item, wherever it is, and of a new one. A new item goes into the container that the query
 * parameter {@code in} names; without it, the item is not placed anywhere.
 */
@Route(value = "author/adventures/:adventureId/items/:itemId/edit", layout = ItemsMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/items/new", layout = ItemsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class ItemEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeLeaveObserver, BeforeEnterObserver {

    private static final int MIN_LUMEN = 0;
    private static final int MAX_LUMEN = 100;
    private static final int LUMEN_STEP = 1;
    private static final int MIN_WEIGHT = 0;
    private static final int WEIGHT_STEP = 1;

    private static final String IN_QUERY_PARAM = "in";
    // Set when the editor was opened from the list of all items, so leaving it returns there. Without it, the editor
    // belongs to the list the item is in.
    // TODO: Review needed — an editor URL without this parameter (a bookmark, a typed address, a link that does not
    //  set it) leads back to the list the item is in. Confirm that is the wanted default.
    private static final String FROM_QUERY_PARAM = "from";
    private static final String FROM_ALL_ITEMS = "all-items";

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final EditorLifecycle<ItemViewModel> lifecycle = new EditorLifecycle<>(ItemViewModel.class, "the item");
    private final VocabularyPickerField adjectiveSelector;
    private final VocabularyPickerField nounSelector;

    private final Button commandsButton;
    private final Button contentsButton;
    private final Button ordersButton;
    private final Checkbox canHoldThings;
    private String pageTitle;

    private transient ItemData itemData;
    private transient AdventureData adventureData;
    // the container the item is in, or goes into when it is saved
    private transient ItemContainerData parentContainer;
    private transient QueryParameters queryParameters = QueryParameters.empty();

    public ItemEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {

        setSizeFull();

        adventureService = anAdventureService;
        accessService = anAccessService;
        final Binder<ItemViewModel> binder = lifecycle.binder();

        adjectiveSelector = new VocabularyPickerField("Adjective", "The qualifier for this item.");
        nounSelector = new VocabularyPickerField("Noun", "The main theme of this item.");
        nounSelector.setPlaceholder("Select a noun (required)");

        TextField itemIdTF = getItemIdTF();
        TextField adventureIdTF = getAdventureIdTF();
        TextField startsInTF = getStartsInTF();
        TextArea shortDescription = getShortDescTextArea();
        TextArea longDescription = getLongDescTextArea();
        IntegerField lumen = getLumenField();
        IntegerField weight = getWeightField();

        // Checkboxes for item properties
        Checkbox isContainableCheckbox = new Checkbox("Can be picked up / Is containable");
        isContainableCheckbox.setTooltipText("If checked, this item can be picked up and placed in containers.");

        Checkbox isWearableCheckbox = new Checkbox("Is wearable");
        isWearableCheckbox.setTooltipText("If checked, this item can be worn by the player.");

        Checkbox isWornCheckbox = new Checkbox("Is worn");
        isWornCheckbox.setTooltipText("If checked, this item starts out being worn.");

        commandsButton = new Button("Manage Commands", _ ->
                UI.getCurrent().navigate(CommandsMenuView.class, itemRoute(itemData), queryParameters));
        commandsButton.setEnabled(false);

        ordersButton = new Button("Orders", _ ->
                UI.getCurrent().navigate(OrdersMenuView.class, itemRoute(itemData), queryParameters));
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
                UI.getCurrent().navigate(ItemContentsMenuView.class, itemRoute(itemData)));
        contentsButton.setEnabled(false);

        setUpLifecycle();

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
        binder.bindReadOnly(startsInTF, ItemViewModel::getStartsIn);
        binder.bindReadOnly(adventureIdTF, ItemViewModel::getAdventureId);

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

        HorizontalLayout idRow = new HorizontalLayout(itemIdTF, startsInTF, adventureIdTF);
        add(idRow, h1, h2, shortDescription, longDescription, checkboxRow, holdingRow, lifecycle.buttons());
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

    private TextField getStartsInTF() {
        TextField field = new TextField("Starts in");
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

    private void setUpLifecycle() {
        lifecycle.onBack(this::backTarget);
        lifecycle.checkBeforeSave(this::refuseToStopHolding);
        lifecycle.onSave(this::store);
        lifecycle.onSaved(lifecycle::back);
    }

    /** The query parameters that tell the editor it was opened from the {@link AllItemsMenuView}. */
    static QueryParameters openedFromAllItems() {
        return QueryParameters.of(FROM_QUERY_PARAM, FROM_ALL_ITEMS);
    }

    /**
     * The query parameters that open the editor for a new item.
     *
     * @param aContainerOrNull where the item goes; null leaves it unplaced
     * @param aFromAllItems    whether leaving the editor returns to the {@link AllItemsMenuView}
     */
    static QueryParameters newItemIn(ItemContainerData aContainerOrNull, boolean aFromAllItems) {
        Map<String, String> parameters = new HashMap<>();
        if (aContainerOrNull != null) {
            parameters.put(IN_QUERY_PARAM, aContainerOrNull.getId());
        }
        if (aFromAllItems) {
            parameters.put(FROM_QUERY_PARAM, FROM_ALL_ITEMS);
        }
        return QueryParameters.simple(parameters);
    }

    private EditorLifecycle.BackTarget backTarget() {
        if (parentContainer == adventureData.getUnplacedItems()
            || parentContainer == adventureData.getPlayerPocket()
            || queryParameters.getParameters().getOrDefault(FROM_QUERY_PARAM, List.of()).contains(FROM_ALL_ITEMS)) {
            return new EditorLifecycle.BackTarget(AllItemsMenuView.class, new RouteParameters(
                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())));
        }
        return ItemPlacement.locationWithContainer(adventureData, parentContainer)
                            .map(location -> new EditorLifecycle.BackTarget(ItemsMenuView.class, new RouteParameters(
                                    new RouteParam(RouteIds.LOCATION_ID.getValue(), location.getId()),
                                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))))
                            .orElseGet(() -> new EditorLifecycle.BackTarget(ItemContentsMenuView.class,
                                                                            itemRoute(parentContainer)));
    }

    private RouteParameters itemRoute(ItemData anItem) {
        return RouteIds.item(adventureData.getId(), anItem.getId());
    }

    private void refuseToStopHolding(Runnable aProceed) {
        Optional<String> reason = canHoldThings.getValue()
                ? Optional.empty()
                : ItemForms.reasonToKeepHolding(adventureData, itemData);
        if (reason.isPresent()) {
            UserDialogs.showError("'Can hold things' cannot be unticked because " + reason.get() + ".");
        } else {
            aProceed.run();
        }
    }

    // Repeatable: the copy made for another form replaces the item by its id.
    private void store(ItemViewModel anItemViewModel) {
        final ItemData form = ItemForms.inChosenForm(anItemViewModel.getData(), anItemViewModel);
        form.setAdventureId(adventureData.getId());
        ItemForms.putInto(parentContainer, form);
        ItemPlacement.assignTo(adventureData, form, parentContainer);
        adventureService.saveAdventureData(adventureData);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        AdventureData adventure = resolvedAdventure.get();
        queryParameters = event.getLocation().getQueryParameters();
        if (event.getRouteParameters().get(RouteIds.ITEM_ID.getValue()).isPresent()) {
            AdventureRouteResolver.resolveItemOrForward(adventure, event)
                                  .flatMap(item -> ItemTree.find(adventure, item.getId()))
                                  .ifPresent(placed -> {
                                      setData(adventure, placed.item(), placed.parent(), true);
                                      pageTitle = "Edit Item: " + DescriptionTexts.nameOf(placed.item()) + " ("
                                                  + ItemPlacement.placeInHeader(adventure, placed.parent()) + ")";
                                  });
        } else {
            containerForNewItemOrForward(adventure, event).ifPresent(container -> {
                setData(adventure, new ItemData(), container, false);
                pageTitle = "New Item";
            });
        }
    }

    /** Where a new item goes. Empty when the query names no container of the adventure, after forwarding elsewhere. */
    private Optional<ItemContainerData> containerForNewItemOrForward(AdventureData anAdventureData,
                                                                     BeforeEnterEvent event) {
        Optional<String> containerId = queryParameters.getSingleParameter(IN_QUERY_PARAM);
        if (containerId.isEmpty()) {
            return Optional.of(anAdventureData.getUnplacedItems());
        }
        Optional<ItemContainerData> container = ItemPlacement.findContainer(anAdventureData, containerId.get());
        if (container.isEmpty()) {
            FlashNotifier.flash("Container not found or access denied: " + containerId.get());
            event.forwardTo(AllItemsMenuView.class, new RouteParameters(
                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), anAdventureData.getId())));
        }
        return container;
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        lifecycle.beforeLeave(event);
    }

    private void setData(AdventureData anAdventureData, ItemData anItemData, ItemContainerData aParent,
                         boolean anExisting) {
        adventureData = anAdventureData;
        itemData = anItemData;
        parentContainer = aParent;
        itemData.setAdventureId(adventureData.getId());

        VocabularyData vocabularyData = adventureData.getVocabularyData();
        adjectiveSelector.populate(vocabularyData.getWords(ADJECTIVE));
        if (itemData.getDescriptionData() != null && itemData.getDescriptionData().getAdjective() == null) {
            adjectiveSelector.setHelperText("Why not give this a descriptive adjective?");
        }
        nounSelector.populate(vocabularyData.getWords(NOUN));
        if (itemData.getDescriptionData() != null && itemData.getDescriptionData().getNoun() == null) {
            nounSelector.setHelperText("Give this a descriptive name.");
        }

        // Commands live on the persisted item; only offer them for an item that is saved.
        // Saving commands for an unsaved item would create a dangling document.
        commandsButton.setEnabled(anExisting);
        ordersButton.setText("Orders (" + itemData.getOrdersData().countCommands() + ")");
        ordersButton.setEnabled(anExisting);
        contentsButton.setEnabled(anExisting && itemData instanceof ItemContainerData);
        lifecycle.load(new ItemViewModel(itemData, ItemPlacement.startsIn(adventureData, parentContainer)));
    }
}

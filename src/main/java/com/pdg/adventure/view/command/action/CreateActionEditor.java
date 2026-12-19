package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.ThingData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;

public class CreateActionEditor extends ActionEditorComponent<CreateActionData> {
    private final AdventureData adventureData;
    private final CreateActionData createActionData;
    private ComboBox<ItemData> itemSelector;
    private ComboBox<ThingData> containerSelector;

    public CreateActionEditor(CreateActionData actionData, AdventureData adventureData) {
        super(actionData);
        this.createActionData = actionData;
        this.adventureData = adventureData;
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("Create Action");
        Span description = new Span("Create an item in a location or container");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        List<ItemData> allItems = AdventureContents.collectAllItems(adventureData);

        itemSelector = new ComboBox<>("Item to Create");
        itemSelector.setItems(allItems);
        itemSelector.setItemLabelGenerator(DescriptionTexts::formatDescription);
        itemSelector.setPlaceholder("Select item to create");
        itemSelector.setWidthFull();
        itemSelector.setRequired(true);

        if (createActionData.getThingId() != null) {
            allItems.stream()
                    .filter(item -> item.getId().equals(createActionData.getThingId()))
                    .findFirst()
                    .ifPresent(itemSelector::setValue);
        }

        itemSelector.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                createActionData.setThingId(e.getValue().getId());
            } else {
                createActionData.setThingId(null);
            }
        });

        // the player's pocket, a location (by its own id), or an item that holds things
        List<ThingData> places = new ArrayList<>();
        if (adventureData.getPlayerPocket() != null) {
            places.add(adventureData.getPlayerPocket());
        }
        places.addAll(adventureData.getLocationData().values());
        allItems.stream().filter(ItemContainerData.class::isInstance)
                     .forEach(places::add);

        containerSelector = new ComboBox<>("Container / Location");
        containerSelector.setItems(places);
        containerSelector.setItemLabelGenerator(this::placeLabel);
        containerSelector.setPlaceholder("Select container / location");
        containerSelector.setWidthFull();
        containerSelector.setRequired(true);

        if (createActionData.getContainerId() != null) {
            places.stream()
                  .filter(place -> place.getId().equals(createActionData.getContainerId()))
                        .findFirst()
                        .ifPresent(containerSelector::setValue);
        }

        containerSelector.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                createActionData.setContainerId(e.getValue().getId());
            } else {
                createActionData.setContainerId(null);
            }
        });

        add(title, description, itemSelector, containerSelector);
    }

    @Override
    public boolean validate() {
        boolean itemValid = itemSelector.getValue() != null;
        boolean containerValid = containerSelector.getValue() != null;

        if (!itemValid) {
            itemSelector.setErrorMessage("Please select an item to create");
            itemSelector.setInvalid(true);
        } else {
            itemSelector.setInvalid(false);
        }

        if (!containerValid) {
            containerSelector.setErrorMessage("Please select a container / location");
            containerSelector.setInvalid(true);
        } else {
            containerSelector.setInvalid(false);
        }

        return itemValid && containerValid;
    }

    @Override
    public String getActionSummary() {
        String item = (itemSelector != null && itemSelector.getValue() != null)
                ? DescriptionTexts.formatDescription(itemSelector.getValue()) : "?";
        String container = (containerSelector != null && containerSelector.getValue() != null)
                ? placeLabel(containerSelector.getValue()) : "?";
        return item + " @ " + container;
    }

    private String placeLabel(ThingData aPlace) {
        return aPlace instanceof ItemContainerData holder ? AdventureContents.containerLabel(adventureData, holder)
                                                          : DescriptionTexts.formatDescription((LocationData) aPlace);
    }
}

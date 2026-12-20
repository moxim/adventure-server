package com.pdg.adventure.view.item;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.view.support.ItemTree;
import com.pdg.adventure.view.support.UserDialogs;

/** Asks where an item should start instead, moves it there with what it holds, and saves at once. */
class MoveItemDialog extends Dialog {

    private static final Logger LOG = LoggerFactory.getLogger(MoveItemDialog.class);

    private final transient AdventureData adventure;
    private final transient ItemTree.Placed placed;
    private final transient Runnable save;
    private final transient Runnable afterMove;
    private final ComboBox<ItemPlacement.Place> destination = new ComboBox<>("Destination");

    /**
     * @param aSave       stores the adventure; if it throws, the item goes back to where it was
     * @param anAfterMove refreshes the calling view's list once the move is stored
     */
    MoveItemDialog(AdventureData anAdventure, ItemTree.Placed anItem, Runnable aSave, Runnable anAfterMove) {
        adventure = anAdventure;
        placed = anItem;
        save = aSave;
        afterMove = anAfterMove;

        setHeaderTitle("Move '" + nameOf(placed.item()) + "' to…");
        setWidth("500px");

        long held = placed.item() instanceof ItemContainerData holder
                ? holder.getItems().stream().filter(Objects::nonNull).count() : 0;
        if (held > 0) {
            add(new Paragraph("It holds " + held + " thing(s), which move with it."));
        }

        Button move = new Button("Move", _ -> onMove());
        move.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        move.setEnabled(false);

        destination.setItemLabelGenerator(ItemPlacement.Place::label);
        destination.setItems(ItemPlacement.destinations(adventure, placed));
        destination.setWidthFull();
        // the only thing to complain about is a refused move, see onMove
        destination.setManualValidation(true);
        destination.addValueChangeListener(event -> {
            destination.setInvalid(false);
            move.setEnabled(event.getValue() != null);
        });
        add(destination);

        getFooter().add(new Button("Cancel", _ -> close()), move);
    }

    private static String nameOf(ItemData anItem) {
        String name = (anItem.getDescriptionData().getSafeAdjective() + " "
                       + anItem.getDescriptionData().getSafeNoun()).trim();
        return name.isEmpty() ? anItem.getId() : name;
    }

    private void onMove() {
        ItemContainerData target = destination.getValue().container();
        Optional<String> refusal = ItemPlacement.reasonAgainst(adventure, placed.item(), target);
        if (refusal.isPresent()) {
            destination.setErrorMessage(refusal.get());
            destination.setInvalid(true);
            return;
        }
        Runnable undo = ItemPlacement.move(adventure, placed, target);
        try {
            save.run();
        } catch (RuntimeException e) {
            undo.run();
            LOG.error("Could not move item {}", placed.item().getId(), e);
            UserDialogs.showError("Could not move the item: " + e.getMessage());
            return;
        }
        close();
        afterMove.run();
    }
}

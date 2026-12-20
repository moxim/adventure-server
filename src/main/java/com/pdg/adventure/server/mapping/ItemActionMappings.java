package com.pdg.adventure.server.mapping;

import org.springframework.stereotype.Component;

import java.util.List;

import static com.pdg.adventure.server.mapping.ActionMapping.map;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.action.AbilityActionData;
import com.pdg.adventure.model.action.AutoDropActionData;
import com.pdg.adventure.model.action.AutoRemoveActionData;
import com.pdg.adventure.model.action.AutoTake2ActionData;
import com.pdg.adventure.model.action.AutoTakeActionData;
import com.pdg.adventure.model.action.AutoWearActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.action.DescribeActionData;
import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.model.action.ExamineActionData;
import com.pdg.adventure.model.action.InventoryActionData;
import com.pdg.adventure.model.action.LightActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.RemoveActionData;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.model.action.WearActionData;
import com.pdg.adventure.server.action.AbilityAction;
import com.pdg.adventure.server.action.AutoDropAction;
import com.pdg.adventure.server.action.AutoRemoveAction;
import com.pdg.adventure.server.action.AutoTake2Action;
import com.pdg.adventure.server.action.AutoTakeAction;
import com.pdg.adventure.server.action.AutoWearAction;
import com.pdg.adventure.server.action.CreateAction;
import com.pdg.adventure.server.action.DescribeAction;
import com.pdg.adventure.server.action.DestroyAction;
import com.pdg.adventure.server.action.DoAllAction;
import com.pdg.adventure.server.action.DropAction;
import com.pdg.adventure.server.action.ExamineAction;
import com.pdg.adventure.server.action.InventoryAction;
import com.pdg.adventure.server.action.LightAction;
import com.pdg.adventure.server.action.ListAtAction;
import com.pdg.adventure.server.action.MoveItemAction;
import com.pdg.adventure.server.action.RemoveAction;
import com.pdg.adventure.server.action.TakeAction;
import com.pdg.adventure.server.action.WearAction;
import com.pdg.adventure.server.engine.ContainerSupplier;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.exception.ItemNotFoundException;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.tangible.Item;

/** Mappings of the actions that work on items and containers. */
@Component
public class ItemActionMappings implements ActionMappingCatalogue {

    @Override
    public List<ActionMapping<?>> mappings() {
        return List.of(
                map(TakeActionData.class, (d, run) -> new TakeAction(
                        run.world().requireItem(d.getThingId(), d),
                        new ContainerSupplier(run.game()::getActorContainer))),
                // Who is acting, and where, is only known when the action runs. A character that holds nothing
                // drops nothing.
                map(DropActionData.class, (d, run) -> {
                    GameContext game = run.game();
                    return new DropAction(run.world().requireItem(d.getThingId(), d),
                                          new ContainerSupplier(() -> game.getActorContainer() == null
                                                  ? null : game.getActorPlace()));
                }),
                map(WearActionData.class, (d, run) -> new WearAction(run.world().requireItem(d.getThingId(), d))),
                map(RemoveActionData.class, (d, run) -> new RemoveAction(run.world().requireItem(d.getThingId(), d))),
                map(DestroyActionData.class, (d, run) -> d.isTypedItem()
                        ? DestroyAction.typedItem(run.game(), run.world().items())
                        : new DestroyAction(run.world().requireItem(d.getThingId(), d), run.game())),
                map(CreateActionData.class, (d, run) -> new CreateAction(
                        run.world().requireItem(d.getThingId(), d),
                        new ContainerSupplier(resolveContainer(run.world(), d.getContainerId())),
                        run.game())),
                map(DoAllActionData.class, (d, run) -> new DoAllAction(
                        d.getScope(),
                        d.getScope() == DoAllScope.INSIDE ? resolveContainer(run.world(), d.getContainerId()) : null,
                        run.game())),
                map(MoveItemActionData.class, ItemActionMappings::moveItem),
                map(LightActionData.class, (d, run) -> d.isTypedItem()
                        ? LightAction.typedItem(d.getLumen(), run.game(), run.world().items())
                        : new LightAction(run.world().requireItem(d.getThingId(), d), d.getLumen())),
                map(ListAtActionData.class, (d, run) -> new ListAtAction(
                        run.world().requireContainer(d.getContainerId(), d))),
                map(InventoryActionData.class, (d, run) -> new InventoryAction(
                        new ContainerSupplier(run.game()::getActorContainer))),
                map(AbilityActionData.class, (d, run) -> new AbilityAction(d.getMaxWeight(), d.getMaxItems(),
                                                                           run.game())),
                map(AutoTakeActionData.class, (d, run) -> new AutoTakeAction(run.game(), run.world().items())),
                map(AutoTake2ActionData.class, (d, run) -> new AutoTake2Action(
                        resolveContainer(run.world(), d.getContainerId()),
                        nameOfPlace(run.world(), d.getContainerId()), run.game(), run.world().items())),
                map(AutoDropActionData.class, (d, run) -> new AutoDropAction(run.game(), run.world().items())),
                map(AutoWearActionData.class, (d, run) -> new AutoWearAction(run.game(), run.world().items())),
                map(AutoRemoveActionData.class, (d, run) -> new AutoRemoveAction(run.game(), run.world().items())),
                map(ExamineActionData.class, (d, run) -> new ExamineAction(run.game())),
                map(DescribeActionData.class, (d, run) -> {
                    String targetId = d.getTargetId();
                    World world = run.world();
                    return new DescribeAction(() -> describe(world, targetId));
                }));
    }

    private static MoveItemAction moveItem(MoveItemActionData aData, RunContext aRun) {
        Container container = aRun.world().requireContainer(aData.getDestinationId(), aData);
        if (aData.isTypedItem()) {
            return MoveItemAction.typedItemTo(container, aRun.game(), aRun.world().items());
        }
        Item item = aRun.world().requireItem(aData.getThingId(), aData);
        return new MoveItemAction(item, container);
    }

    private static Container resolveContainer(World aWorld, String aContainerId) {
        Container container = aWorld.container(aContainerId);
        if (container != null) {
            return container;
        }
        Location location = aWorld.location(aContainerId);
        if (location != null) {
            return location.getItemContainer();
        }
        throw new IllegalStateException("Cannot resolve containerId: " + aContainerId);
    }

    /** A location's container is named after its id or an earlier name of the location, so the location itself is asked. */
    private static String nameOfPlace(World aWorld, String aContainerId) {
        Location location = aWorld.location(aContainerId);
        return location != null ? location.getStrippedBasicDescription()
                                : resolveContainer(aWorld, aContainerId).getStrippedBasicDescription();
    }

    private static String describe(World aWorld, String aTargetId) {
        Item item = aWorld.item(aTargetId);
        if (item != null) {
            return item.getLongDescription();
        }
        Location location = aWorld.location(aTargetId);
        if (location != null) {
            return location.getLongDescription();
        }
        throw new ItemNotFoundException(aTargetId);
    }
}

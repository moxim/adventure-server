package com.pdg.adventure.server.mapping;

import org.springframework.stereotype.Component;

import java.util.List;

import static com.pdg.adventure.server.mapping.ConditionMapping.map;

import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.ChanceConditionData;
import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.model.condition.TimeoutConditionData;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.condition.Adjective2Condition;
import com.pdg.adventure.server.condition.AdverbCondition;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.ChanceCondition;
import com.pdg.adventure.server.condition.ClickedCondition;
import com.pdg.adventure.server.condition.EqualsCondition;
import com.pdg.adventure.server.condition.GreaterThanCondition;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.condition.ItemAtCondition;
import com.pdg.adventure.server.condition.LessThanCondition;
import com.pdg.adventure.server.condition.Noun2Condition;
import com.pdg.adventure.server.condition.PlayerAtCondition;
import com.pdg.adventure.server.condition.PrepositionCondition;
import com.pdg.adventure.server.condition.SameCondition;
import com.pdg.adventure.server.condition.TimeoutCondition;
import com.pdg.adventure.server.condition.WornCondition;

/** Mappings of all conditions but Not, which {@link ConditionMappingRegistry} maps itself. */
@Component
public class ConditionMappings implements ConditionMappingCatalogue {

    @Override
    public List<ConditionMapping<?>> mappings() {
        return List.of(
                map(CarriedConditionData.class, (d, run) -> d.isTypedItem()
                        ? CarriedCondition.typedItem(run.game())
                        : new CarriedCondition(run.world().requireItem(d.getThingId(), d), run.game())),
                map(HereConditionData.class, (d, run) -> d.isTypedItem()
                        ? HereCondition.typedItem(run.game())
                        : new HereCondition(run.world().requireItem(d.getThingId(), d), run.game())),
                map(WornConditionData.class, (d, run) -> d.isTypedItem()
                        ? WornCondition.typedItem(run.game())
                        : new WornCondition(run.world().requireItem(d.getThingId(), d), run.game())),
                map(ItemAtConditionData.class, (d, run) -> new ItemAtCondition(
                        run.world().requireItem(d.getThingId(), d), run.world().requireLocation(d.getLocationId(), d))),
                map(PlayerAtConditionData.class, (d, run) -> new PlayerAtCondition(
                        run.world().requireLocation(d.getLocationId(), d), run.game())),
                map(ChanceConditionData.class, (d, run) -> new ChanceCondition(d.getValue())),
                map(EqualsConditionData.class, (d, run) -> new EqualsCondition(d.getVariableName(), d.getValue(),
                                                                               run.variables())),
                map(GreaterThanConditionData.class, (d, run) -> new GreaterThanCondition(d.getVariableName(),
                                                                                         d.getValue(),
                                                                                         run.variables())),
                map(LessThanConditionData.class, (d, run) -> new LessThanCondition(d.getVariableName(), d.getValue(),
                                                                                   run.variables())),
                map(SameConditionData.class, (d, run) -> new SameCondition(d.getFirstVariableName(),
                                                                           d.getSecondVariableName(),
                                                                           run.variables())),
                map(ClickedConditionData.class, (d, run) -> new ClickedCondition(d.getX0(), d.getY0(), d.getX1(), d.getY1(),
                                                                             run.game())),
                map(TimeoutConditionData.class, (d, run) -> new TimeoutCondition(run.game())),
                map(AdverbConditionData.class, (d, run) -> new AdverbCondition(
                        run.vocabulary().rootText(d.getAdverbText()), run.game())),
                map(PrepositionConditionData.class, (d, run) -> new PrepositionCondition(
                        run.vocabulary().rootText(d.getPrepositionText()), run.game())),
                map(Noun2ConditionData.class, (d, run) -> new Noun2Condition(
                        run.vocabulary().rootText(d.getNoun2Text()), run.game())),
                map(Adjective2ConditionData.class, (d, run) -> new Adjective2Condition(
                        run.vocabulary().rootText(d.getAdjective2Text()), run.game())));
    }
}

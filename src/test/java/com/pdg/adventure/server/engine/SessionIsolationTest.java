package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.mapper.AdventureMapper;
import com.pdg.adventure.server.mapper.CommandChainMapper;
import com.pdg.adventure.server.mapper.CommandDescriptionMapper;
import com.pdg.adventure.server.mapper.CommandMapper;
import com.pdg.adventure.server.mapper.CommandProviderMapper;
import com.pdg.adventure.server.mapper.DescriptionMapper;
import com.pdg.adventure.server.mapper.DirectionMapper;
import com.pdg.adventure.server.mapper.ItemContainerMapper;
import com.pdg.adventure.server.mapper.ItemMapper;
import com.pdg.adventure.server.mapper.LocationMapper;
import com.pdg.adventure.server.mapper.VariableMapper;
import com.pdg.adventure.server.mapper.VocabularyMapper;
import com.pdg.adventure.server.mapper.WorkflowMapper;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.VariableProvider;

/** Two players' runs of the same adventure: nothing one run does shows up in the other. */
@ExtendWith(SpringExtension.class)
@Import({RunLoader.class, AdventureMapper.class, WorkflowMapper.class, ActionMappingRegistry.class,
         ConditionMappingRegistry.class, ItemActionMappings.class, ConditionMappings.class, VocabularyMapper.class,
         LocationMapper.class, ItemContainerMapper.class, ItemMapper.class, DirectionMapper.class, CommandMapper.class,
         CommandDescriptionMapper.class, CommandChainMapper.class, CommandProviderMapper.class,
         DescriptionMapper.class, VariableMapper.class})
class SessionIsolationTest {

    @Autowired
    private RunLoader runLoader;

    private RunContext annasRun;
    private RunContext bensRun;

    @BeforeEach
    void setUp() {
        annasRun = runLoader.load(adventure("hall"), new GameContext.RunIdentity("anna", "adv-1", "Demo", "1.0"),
                                  Map.of());
        bensRun = runLoader.load(adventure("hall"), new GameContext.RunIdentity("ben", "adv-1", "Demo", "1.0"),
                                 Map.of());
    }

    @Test
    void gameContextFields_areIndependentPerSession() {
        annasRun.game().setCurrentNoun("lamp");
        assertThat(bensRun.game().getCurrentNoun()).isEqualTo(VocabularyData.EMPTY_STRING);
        bensRun.game().setCurrentNoun("key");

        assertThat(annasRun.game().getCurrentNoun()).isEqualTo("lamp");
    }

    @Test
    void outputSink_ofOneSessionNeverReceivesTheOtherSessionsOutput() {
        List<String> annasOutput = new ArrayList<>();

        annasRun.game().setOutputSink(annasOutput::add);
        bensRun.game().tell("for ben");

        assertThat(annasOutput).isEmpty();
    }

    @Test
    void variables_areIndependentPerSession() {
        annasRun.variables().set("score", 5);

        assertThat(bensRun.variables().isDefined("score")).isFalse();
    }

    @Test
    void locationRegistry_followsTheCurrentSession() {
        Location annasRoom = mock(Location.class);

        annasRun.world().locations().put("room", annasRoom);
        assertThat(bensRun.world().location("room")).isNull();

        assertThat(annasRun.world().location("room")).isSameAs(annasRoom);
        assertThat(annasRun.world().location("hall")).isNotSameAs(bensRun.world().location("hall"));
    }

    private static AdventureData adventure(String... someLocationIds) {
        AdventureData data = new AdventureData();
        data.setId("adv-1");
        data.setCurrentLocationId(someLocationIds[0]);
        data.getPlayerPocket().setId("pocket");
        for (String id : someLocationIds) {
            LocationData location = new LocationData();
            location.setId(id);
            location.getDescriptionData().setNoun(new Word(id, Word.Type.NOUN));
            location.getDescriptionData().setShortDescription(id);
            location.getItemContainerData().setId(id + "-items");
            data.getLocationData().put(id, location);
        }
        return data;
    }
}

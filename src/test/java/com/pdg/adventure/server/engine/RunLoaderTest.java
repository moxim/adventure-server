package com.pdg.adventure.server.engine;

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
import com.pdg.adventure.model.Word;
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
import com.pdg.adventure.support.ExpectedLogErrors;

/** RunLoader builds a fresh run from stored adventure data, in the order loading has always used. */
@ExtendWith(SpringExtension.class)
@Import({RunLoader.class, AdventureMapper.class, WorkflowMapper.class, ActionMappingRegistry.class,
         ConditionMappingRegistry.class, ItemActionMappings.class, ConditionMappings.class, VocabularyMapper.class,
         LocationMapper.class, ItemContainerMapper.class, ItemMapper.class, DirectionMapper.class, CommandMapper.class,
         CommandDescriptionMapper.class, CommandChainMapper.class, CommandProviderMapper.class,
         DescriptionMapper.class, VariableMapper.class})
class RunLoaderTest {

    private static final GameContext.RunIdentity WHO = new GameContext.RunIdentity("player-1", "adv-1", "Demo", "1.0");

    @Autowired
    private RunLoader runLoader;

    @Test
    void startsAtTheStoredLocation() {
        AdventureData data = adventure("hall", "kitchen");
        data.setCurrentLocationId("kitchen");

        RunContext run = runLoader.load(data, WHO, Map.of());

        assertThat(run.game().getCurrentLocation()).isSameAs(run.world().location("kitchen"));
        assertThat(run.game().getRunIdentity()).isEqualTo(WHO);
    }

    @Test
    @ExpectedLogErrors(from = RunLoader.class,
                       value = {"Warning: Could not find location with ID: 'nowhere'",
                                "Available location IDs: ",
                                "Using fallback location: hall"})
    void fallsBackToTheFirstLocation() {
        AdventureData data = adventure("hall", "kitchen");
        data.setCurrentLocationId("nowhere");

        RunContext run = runLoader.load(data, WHO, Map.of());

        assertThat(run.game().getCurrentLocation()).isNotNull();
        assertThat(run.world().locations()).containsValue(run.game().getCurrentLocation());
    }

    @Test
    void everyLocationSharesThePocket() {
        AdventureData data = adventure("hall", "kitchen");

        RunContext run = runLoader.load(data, WHO, Map.of());

        assertThat(run.game().getPocket()).isNotNull();
        assertThat(run.world().locations().values())
                .allSatisfy(location -> assertThat(location).extracting("carriedItems").isSameAs(run.game().getPocket()));
    }

    @Test
    void authoredVariablesStartAtTheirStartValues() {
        AdventureData data = adventure("hall");
        data.getVariableData().addVariable("lives", 3);
        data.getVariableData().addVariable("Intoxication");

        VariableProvider variables = runLoader.load(data, WHO, Map.of()).variables();

        assertThat(variables.get("lives").get().value()).isEqualTo(3);
        assertThat(variables.get("Intoxication").get().value()).isZero();
    }

    @Test
    void countersStartAtZero() {
        // The reset runs after the authored start values are in, so an authored TURNS of 7 still starts at 0.
        AdventureData data = adventure("hall");
        data.getVariableData().addVariable(VariableProvider.TURNS_VARIABLE_NAME, 7);

        VariableProvider variables = runLoader.load(data, WHO, Map.of()).variables();

        for (String name : List.of(VariableProvider.TURNS_VARIABLE_NAME, VariableProvider.PROMPT_VARIABLE_NAME,
                                   VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME,
                                   VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME)) {
            assertThat(variables.isDefined(name)).as(name).isTrue();
            assertThat(variables.get(name).get().value()).as(name).isZero();
        }
    }

    @Test
    void messagesKeepTheirFont() {
        AdventureData data = adventure("hall");
        MessageData message = new MessageData("sign", "Beware!");
        message.setId("msg-1");
        message.setFont(AdventureFont.values()[AdventureFont.values().length - 1]);
        data.getMessages().put("msg-1", message);

        RunContext run = runLoader.load(data, WHO, Map.of());

        assertThat(run.messages().getMessage("msg-1")).isEqualTo("Beware!");
        assertThat(run.messages().getFont("msg-1")).isEqualTo(message.getFont());
    }

    @Test
    @ExpectedLogErrors(from = RunLoader.class, value = "The adventure '' has no locations defined.")
    void adventureWithoutLocationsIsNotRunnable() {
        AdventureData data = new AdventureData();
        data.setId("adv-empty");

        assertThatThrownBy(() -> runLoader.load(data, WHO, Map.of()))
                .isInstanceOf(AdventureNotRunnableException.class)
                .hasMessage("Adventure 'adv-empty' could not be loaded to run — check it has at least one location.");
    }

    @Test
    void overridesApplyWhileLoading() {
        AdventureMapper adventureMapper = mock(AdventureMapper.class);
        List<String> seenWhileMapping = new ArrayList<>();
        AdventureData data = adventure("hall");
        when(adventureMapper.mapToBO(any(), any())).thenAnswer(invocation -> {
            seenWhileMapping.add(SystemMessageKey.SM9.defaultText());
            throw new IllegalStateException("stop after mapping");
        });
        RunLoader loader = new RunLoader(adventureMapper, mock(WorkflowMapper.class));

        assertThatThrownBy(() -> loader.load(data, WHO, Map.of("9", "Carrying:")))
                .hasMessage("stop after mapping");

        assertThat(seenWhileMapping).containsExactly("Carrying:");
        assertThat(SystemMessageKey.SM9.defaultText()).isNotEqualTo("Carrying:");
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

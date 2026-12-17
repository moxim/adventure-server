package com.pdg.adventure.server.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.SystemMessageData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.storage.repository.AdventureRepository;
import com.pdg.adventure.server.storage.repository.SavedGameRepository;
import com.pdg.adventure.server.storage.repository.VocabularyRepository;
import com.pdg.adventure.server.storage.repository.WordRepository;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.BuilderVersion;
import com.pdg.adventure.server.storage.service.PictureService;
import com.pdg.adventure.server.storage.service.SoundService;

@ExtendWith(MockitoExtension.class)
class AdventureServiceTest {

    @Mock private AdventureRepository adventureRepository;
    @Mock private WordRepository wordRepository;
    @Mock private VocabularyRepository vocabularyRepository;
    @Mock private PictureService pictureService;
    @Mock private SoundService soundService;
    @Mock private SavedGameRepository savedGameRepository;
    @Mock private MongoTemplate mongoTemplate;

    private AdventureService adventureService;

    @BeforeEach
    void setUp() {
        adventureService = new AdventureService(adventureRepository, wordRepository,
                vocabularyRepository, pictureService, soundService, savedGameRepository,
                BuilderVersion.of("9.9.9"), mongoTemplate);
    }

    @Test
    void saveAdventureData_stampsTheBuilderVersion() {
        AdventureData adventure = new AdventureData();
        adventure.setBuilderVersion("0.0.1");

        adventureService.saveAdventureData(adventure);

        assertThat(adventure.getBuilderVersion()).isEqualTo("9.9.9");
        verify(adventureRepository).save(adventure);
    }

    @Test
    void saveAdventureData_withAnUnknownBuilderVersion_leavesTheStampAlone() {
        AdventureService unknownVersion = new AdventureService(adventureRepository,
                wordRepository, vocabularyRepository, pictureService, soundService, savedGameRepository,
                BuilderVersion.of(null), mongoTemplate);
        AdventureData adventure = new AdventureData();
        adventure.setBuilderVersion("0.0.1");

        unknownVersion.saveAdventureData(adventure);

        assertThat(adventure.getBuilderVersion()).isEqualTo("0.0.1");
    }

    @Test
    void saveAdventureData_delegatesToRepository() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");

        adventureService.saveAdventureData(adventure);

        verify(adventureRepository).save(adventure);
    }

    @Test
    void saveAdventureData_savesWordsThenVocabularyThenAdventure() {
        AdventureData adventure = new AdventureData();
        Word lamp = adventure.getVocabularyData().createWord("lamp", Word.Type.NOUN);

        adventureService.saveAdventureData(adventure);

        InOrder order = inOrder(wordRepository, vocabularyRepository, adventureRepository);
        order.verify(wordRepository).saveAll(argThat(words -> words.iterator().next() == lamp));
        order.verify(vocabularyRepository).save(adventure.getVocabularyData());
        order.verify(adventureRepository).save(adventure);
    }

    @Test
    void saveAdventureData_withoutAVocabulary_savesTheAdventureOnly() {
        AdventureData adventure = new AdventureData(null);

        adventureService.saveAdventureData(adventure);

        verify(adventureRepository).save(adventure);
        verifyNoInteractions(wordRepository, vocabularyRepository);
    }

    @Test
    void findAdventureById_found_returnsAdventure() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        when(adventureRepository.findById("adv-1")).thenReturn(Optional.of(adventure));

        Optional<AdventureData> result = adventureService.findAdventureById("adv-1");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo("adv-1");
    }

    @Test
    void findAdventureById_notFound_returnsEmpty() {
        when(adventureRepository.findById("missing")).thenReturn(Optional.empty());

        assertThat(adventureService.findAdventureById("missing")).isEmpty();
    }

    @Test
    void findAdventureById_returnsSystemMessagesAsLoaded() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.getSystemMessages().put("-6", new SystemMessageData("-6", SystemMessageKey.SM40.defaultText()));
        when(adventureRepository.findById("adv-1")).thenReturn(Optional.of(adventure));

        Optional<AdventureData> result = adventureService.findAdventureById("adv-1");

        assertThat(result.get().getSystemMessages()).hasSize(1);
    }
}

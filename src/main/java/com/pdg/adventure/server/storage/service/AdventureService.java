package com.pdg.adventure.server.storage.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureSummary;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.storage.repository.AdventureRepository;
import com.pdg.adventure.server.storage.repository.SavedGameRepository;
import com.pdg.adventure.server.storage.repository.VocabularyRepository;
import com.pdg.adventure.server.storage.repository.WordRepository;

@Service
public class AdventureService {
    private static final Logger LOG = LoggerFactory.getLogger(AdventureService.class);

    private final AdventureRepository adventureRepository;
    private final WordRepository wordRepository;
    private final VocabularyRepository vocabularyRepository;
    private final PictureService pictureService;
    private final SoundService soundService;
    private final SavedGameRepository savedGameRepository;
    private final BuilderVersion builderVersion;

    public AdventureService(AdventureRepository anAdventureRepository,
                            WordRepository aWordRepository,
                            VocabularyRepository aVocabularyRepository,
                            PictureService aPictureService,
                            SoundService aSoundService,
                            SavedGameRepository aSavedGameRepository,
                            BuilderVersion aBuilderVersion) {
        adventureRepository = anAdventureRepository;
        wordRepository = aWordRepository;
        vocabularyRepository = aVocabularyRepository;
        pictureService = aPictureService;
        soundService = aSoundService;
        savedGameRepository = aSavedGameRepository;
        builderVersion = aBuilderVersion;
    }

    /**
     * Saves the adventure with everything it owns. Its texts refer to words, and only the words of its vocabulary are
     * saved, so a text must never use a word the vocabulary does not have.
     */
    public void saveAdventureData(AdventureData anAdventure) {
        LOG.debug("Saving adventure data: {}", anAdventure);
        LOG.info("Saving adventure data: {}", anAdventure.getId());
        builderVersion.current().ifPresent(anAdventure::setBuilderVersion);
        saveVocabulary(anAdventure.getVocabularyData());
        adventureRepository.save(anAdventure);
    }

    private void saveVocabulary(VocabularyData aVocabulary) {
        if (aVocabulary == null) {
            return;
        }
        wordRepository.saveAll(wordsOf(aVocabulary));
        vocabularyRepository.save(aVocabulary);
    }

    private static List<Word> wordsOf(VocabularyData aVocabulary) {
        return aVocabulary.getWords().stream().filter(Objects::nonNull).toList();
    }

    public void deleteWord(Word aWord) {
        LOG.debug("Deleting word data: {}", aWord);
        LOG.info("Deleting word data: {}", aWord.getId());
        wordRepository.delete(aWord);
    }

    public Optional<AdventureData> findAdventureById(String anId) {
        return adventureRepository.findById(anId);
    }

    public List<AdventureSummary> getAdventureSummaries() {
        return adventureRepository.findSummaries();
    }

    /** The summaries of those adventures that exist, in no particular order. */
    public List<AdventureSummary> getAdventureSummaries(Collection<String> someIds) {
        return adventureRepository.findSummariesByIds(someIds);
    }

    /** Deletes the adventure and every document that belongs to it, its players' saved games included. */
    public void deleteAdventure(String anId) {
        Optional<AdventureData> found = adventureRepository.findById(anId);
        if (found.isEmpty()) {
            LOG.warn("Adventure not found for deletion: {}", anId);
            return;
        }
        AdventureData adventure = found.get();

        adventure.getPictureData().keySet().forEach(pictureService::delete);
        adventure.getSoundData().keySet().forEach(soundService::delete);
        VocabularyData vocabulary = adventure.getVocabularyData();
        if (vocabulary != null) {
            wordRepository.deleteAll(wordsOf(vocabulary));
            vocabularyRepository.delete(vocabulary);
        }
        savedGameRepository.deleteByAdventureId(anId);
        adventureRepository.delete(adventure);
        LOG.info("Adventure deleted: {}", anId);
    }
}

package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureSummary;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.SoundData;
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
    private final MongoTemplate mongoTemplate;
    private final AdventureDocumentGraph graph;

    public AdventureService(AdventureRepository anAdventureRepository,
                            WordRepository aWordRepository,
                            VocabularyRepository aVocabularyRepository,
                            PictureService aPictureService,
                            SoundService aSoundService,
                            SavedGameRepository aSavedGameRepository,
                            BuilderVersion aBuilderVersion,
                            MongoTemplate aMongoTemplate) {
        adventureRepository = anAdventureRepository;
        wordRepository = aWordRepository;
        vocabularyRepository = aVocabularyRepository;
        pictureService = aPictureService;
        soundService = aSoundService;
        savedGameRepository = aSavedGameRepository;
        builderVersion = aBuilderVersion;
        mongoTemplate = aMongoTemplate;
        graph = new AdventureDocumentGraph(aMongoTemplate);
    }

    /**
     * Saves the adventure with everything it owns. Its texts refer to words, and only the words of its vocabulary are
     * saved, so a text must never use a word the vocabulary does not have.
     * <p>
     * Pictures and sounds must be stored already. One that is not, because it was deleted in another browser tab since
     * this adventure was loaded, is taken out of the adventure: with a reference to it, the adventure could not be
     * loaded again.
     */
    public void saveAdventureData(AdventureData anAdventure) {
        LOG.debug("Saving adventure data: {}", anAdventure);
        LOG.info("Saving adventure data: {}", anAdventure.getId());
        builderVersion.current().ifPresent(anAdventure::setBuilderVersion);
        dropMissing(anAdventure.getPictureData(), PictureData.class);
        dropMissing(anAdventure.getSoundData(), SoundData.class);
        saveVocabulary(anAdventure.getVocabularyData());
        adventureRepository.save(anAdventure);
    }

    private void dropMissing(Map<String, ?> someEntries, Class<?> aType) {
        if (someEntries == null || someEntries.isEmpty()) {
            return;
        }
        Set<String> missing = new HashSet<>(someEntries.keySet());
        missing.removeAll(mongoTemplate.findDistinct(query(where("_id").in(someEntries.keySet())), "_id", aType,
                                                     String.class));
        if (!missing.isEmpty()) {
            LOG.warn("{} deleted meanwhile, taken out of the adventure: {}", aType.getSimpleName(), missing);
            someEntries.keySet().removeAll(missing);
        }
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

    /**
     * Deletes the adventure and every document that belongs to it, its players' saved games included. What belongs to it
     * is read from the stored documents: an adventure with a part missing, e.g. after a delete that was cut off, cannot
     * be loaded any more, but it can be deleted.
     */
    public void deleteAdventure(String anId) {
        Document adventure = graph.findAdventure(anId);
        if (adventure == null) {
            LOG.warn("Adventure not found for deletion: {}", anId);
            return;
        }

        idsReferredToIn(adventure.get("pictureData")).forEach(pictureService::delete);
        idsReferredToIn(adventure.get("soundData")).forEach(soundService::delete);
        idsReferredToIn(adventure.get("vocabularyData")).forEach(this::deleteVocabulary);
        savedGameRepository.deleteByAdventureId(anId);
        adventureRepository.deleteById(anId);
        LOG.info("Adventure deleted: {}", anId);
    }

    private void deleteVocabulary(String anId) {
        Document vocabulary = mongoTemplate.findById(anId, Document.class,
                                                     mongoTemplate.getCollectionName(VocabularyData.class));
        if (vocabulary == null) {
            LOG.warn("Vocabulary not found for deletion: {}", anId);
            return;
        }
        wordRepository.deleteAllById(idsReferredToIn(vocabulary.get("words")));
        vocabularyRepository.deleteById(anId);
    }

    private static List<String> idsReferredToIn(Object aNode) {
        return AdventureDocumentGraph.referencesIn(aNode).stream().map(reference -> reference.getId().toString())
                                     .toList();
    }
}

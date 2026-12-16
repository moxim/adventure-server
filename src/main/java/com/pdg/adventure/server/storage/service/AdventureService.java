package com.pdg.adventure.server.storage.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.storage.mongo.CascadeDeleteHelper;
import com.pdg.adventure.server.storage.repository.AdventureRepository;
import com.pdg.adventure.server.storage.repository.LocationRepository;
import com.pdg.adventure.server.storage.repository.SavedGameRepository;
import com.pdg.adventure.server.storage.repository.VocabularyRepository;
import com.pdg.adventure.server.storage.repository.WordRepository;

@Service
public class AdventureService {
    private static final Logger LOG = LoggerFactory.getLogger(AdventureService.class);

    private final AdventureRepository adventureRepository;
    private final LocationRepository locationRepository;
    private final WordRepository wordRepository;
    private final VocabularyRepository vocabularyRepository;
    private final PictureService pictureService;
    private final SoundService soundService;
    private final SavedGameRepository savedGameRepository;
    private final CascadeDeleteHelper cascadeDeleteHelper;
    private final BuilderVersion builderVersion;

    public AdventureService(LocationRepository aLocationRepository,
                            AdventureRepository anAdventureRepository,
                            WordRepository aWordRepository,
                            VocabularyRepository aVocabularyRepository,
                            PictureService aPictureService,
                            SoundService aSoundService,
                            SavedGameRepository aSavedGameRepository,
                            CascadeDeleteHelper aCascadeDeleteHelper,
                            BuilderVersion aBuilderVersion) {
        locationRepository = aLocationRepository;
        adventureRepository = anAdventureRepository;
        wordRepository = aWordRepository;
        vocabularyRepository = aVocabularyRepository;
        pictureService = aPictureService;
        soundService = aSoundService;
        savedGameRepository = aSavedGameRepository;
        cascadeDeleteHelper = aCascadeDeleteHelper;
        builderVersion = aBuilderVersion;
    }

    public LocationData findLocationById(String id) {
        final Optional<LocationData> byId = locationRepository.findById(id);
        LocationData result;
        if (byId.isPresent()) {
            result = byId.get();
        } else {
            result = new LocationData();
            result.setId(UUID.randomUUID().toString());
        }
        return result;
    }

    public void saveLocationData(LocationData aLocationData) {
        LOG.debug("Saving location data: {}", aLocationData);
        LOG.info("Saving location data: {}", aLocationData.getId());
        locationRepository.save(aLocationData);
    }

    public List<LocationData> getLocations() {
        return locationRepository.findAll();
    }

    public int getCountOfLocations() {
        return getLocations().size();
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

    public List<AdventureData> getAdventures() {
        return adventureRepository.findAll();
    }

    public List<AdventureData> getAdventuresByIds(Collection<String> ids) {
        return adventureRepository.findAllById(ids);
    }

    public void deleteLocation(String anId) {
        LOG.info("Deleting location: {}", anId);

        Optional<LocationData> locationOpt = locationRepository.findById(anId);

        if (locationOpt.isPresent()) {
            LocationData location = locationOpt.get();

            // A location owns its item container (and the items in it); without the cascade
            // those documents become unreachable orphans once the location is gone.
            cascadeDeleteHelper.cascadeDelete(location);
            locationRepository.delete(location);
        } else {
            LOG.warn("Location not found for deletion: {}", anId);
        }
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
        cascadeDeleteHelper.cascadeDelete(adventure); // the locations and the pocket, with their containers and items
        savedGameRepository.deleteByAdventureId(anId);
        adventureRepository.delete(adventure);
        LOG.info("Adventure deleted: {}", anId);
    }
}

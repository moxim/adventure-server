package com.pdg.adventure.server.storage;

import org.bson.Document;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;
import org.bson.types.Binary;
import org.bson.types.Symbol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Import;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.SoundContentData;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.exception.AdventureImportException;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureExporter;
import com.pdg.adventure.server.storage.service.AdventureImporter;
import com.pdg.adventure.server.storage.service.BuilderVersion;
import com.pdg.adventure.server.storage.service.EmbeddedKeys;
import com.pdg.adventure.server.testhelper.StoredAdventures;
import com.pdg.adventure.server.testhelper.TestSupporter;

@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class AdventureImporterTest {

    private static final List<String> COLLECTIONS =
            List.of("adventures", "locations", "containers", "items", "pictures", "picturecontent", "sounds",
                    "soundcontent", "vocabularies", "words");

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureData original;
    private AdventureExporter exporter;
    private AdventureImporter importer;

    @BeforeEach
    void saveOriginalAdventure() {
        mongoTemplate.getDb().drop();
        original = TestSupporter.createSampleAdventure("Original");
        persist(original);
        exporter = new AdventureExporter(mongoTemplate, BuilderVersion.of("1.2.3"));
        importer = importerWithVersion("1.2.3");
    }

    private AdventureImporter importerWithVersion(String aVersion) {
        return new AdventureImporter(mongoTemplate, BuilderVersion.of(aVersion), AdventureImporter.DEFAULT_MAX_BYTES);
    }

    private void persist(AdventureData anAdventure) {
        TestSupporter.save(mongoTemplate, anAdventure);
    }

    private Map<String, Long> counts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        COLLECTIONS.forEach(c -> counts.put(c, mongoTemplate.getCollection(c).countDocuments()));
        return counts;
    }

    private Set<String> allIds() {
        Set<String> ids = new HashSet<>();
        COLLECTIONS.forEach(c -> mongoTemplate.getCollection(c).find()
                                              .forEach(doc -> ids.add(doc.get("_id").toString())));
        ids.addAll(EmbeddedKeys.ofAll(mongoTemplate));
        return ids;
    }

    /** The exported file with the parsed envelope edited by the given change. */
    private byte[] editedExport(Consumer<Document> aChange) {
        return edited(exporter.export(original.getId()), aChange);
    }

    /** The recorded file of an earlier builder (format 2), edited by the given change. */
    private static byte[] editedFormatTwo(Consumer<Document> aChange) {
        return edited(StoredAdventures.formatTwoFile(), aChange);
    }

    private static byte[] edited(byte[] aFile, Consumer<Document> aChange) {
        Document envelope = Document.parse(new String(aFile, StandardCharsets.UTF_8));
        aChange.accept(envelope);
        return envelope.toJson(JsonWriterSettings.builder().outputMode(JsonMode.EXTENDED).build())
                       .getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void exportThenImportKeepsTheSoundsAndTheirBytes() {
        SoundContentData content = new SoundContentData();
        content.setId("sound-content-1");
        content.setContent(new byte[] {7, 8, 9});
        SoundData sound = new SoundData();
        sound.setAdventureId(original.getId());
        sound.setName("creaking_door");
        sound.setContent(content);
        original.getSoundData().put(sound.getId(), sound);
        mongoTemplate.save(content);
        mongoTemplate.save(sound);
        TestSupporter.save(mongoTemplate, original);
        byte[] file = exporter.export(original.getId());
        mongoTemplate.getDb().drop();

        AdventureImporter.ImportResult result = importer.importAdventure(file);

        AdventureData imported = mongoTemplate.findById(result.adventureId(), AdventureData.class);
        assertThat(imported.getSoundData()).hasSize(1);
        SoundData importedSound = imported.getSoundData().values().iterator().next();
        assertSoftly(softly -> {
            softly.assertThat(importedSound.getName()).isEqualTo("creaking_door");
            softly.assertThat(importedSound.getId()).isNotEqualTo(sound.getId());
            softly.assertThat(importedSound.getContent().getContent()).containsExactly(7, 8, 9);
        });
    }

    @Test
    void exportThenImportIntoAnEmptyDatabaseRebuildsTheAdventure() {
        byte[] file = exporter.export(original.getId());
        Map<String, Long> countsBefore = counts();
        mongoTemplate.getDb().drop();

        AdventureImporter.ImportResult result = importer.importAdventure(file);

        AdventureData imported = mongoTemplate.findById(result.adventureId(), AdventureData.class);
        assertThat(imported).isNotNull();
        LocationData cellar = imported.getLocationData().values().stream()
                                      .filter(l -> !l.getDirectionsData().isEmpty()).findFirst().orElseThrow();
        VocabularyData vocabulary = imported.getVocabularyData();
        assertSoftly(softly -> {
            softly.assertThat(result.builderVersionDiffers()).isFalse();
            softly.assertThat(counts()).isEqualTo(countsBefore);
            softly.assertThat(imported.getTitle()).isEqualTo("Original (imported)");
            softly.assertThat(imported.getFont()).isEqualTo(AdventureFont.MEDIEVAL_SHARP);
            softly.assertThat(imported.getVariableData().getVariableValue("score")).isEqualTo(3);
            softly.assertThat(imported.getMessages()).hasSize(1);
            softly.assertThat(imported.getId()).isNotEqualTo(original.getId());
            softly.assertThat(imported.getLocationData()).hasSize(2);
            softly.assertThat(imported.getLocationData()).containsKey(imported.getCurrentLocationId());
            softly.assertThat(imported.getLocationData())
                  .containsKey(cellar.getDirectionsData().iterator().next().getDestinationId());
            softly.assertThat(imported.getPictureData().get(cellar.getPictureId()).imageBytes())
                  .containsExactly(1, 2, 3);
            softly.assertThat(imported.getPictureData().get(cellar.getPictureId()).getAdventureId())
                  .isEqualTo(imported.getId());
            softly.assertThat(cellar.getItemContainerData().getItems()).extracting(ItemData::getAdventureId)
                  .containsOnly(imported.getId());
            softly.assertThat(imported.getPlayerPocket().getItems()).hasSize(1);
            softly.assertThat(vocabulary.getWords()).extracting(Word::getText)
                  .containsExactlyInAnyOrder("take", "grab");
            softly.assertThat(vocabulary.findWord("grab").orElseThrow().getSynonym())
                  .isEqualTo(vocabulary.findWord("take").orElseThrow());
        });
    }

    @Test
    void importingIntoTheDatabaseTheFileCameFromCreatesAnIndependentCopy() {
        byte[] file = exporter.export(original.getId());
        Set<String> idsBefore = allIds();
        Map<String, Long> countsBefore = counts();

        String firstId = importer.importAdventure(file).adventureId();
        String secondId = importer.importAdventure(file).adventureId();

        assertSoftly(softly -> {
            softly.assertThat(Set.of(original.getId(), firstId, secondId)).hasSize(3);
            countsBefore.forEach((collection, count) -> softly
                    .assertThat(mongoTemplate.getCollection(collection).countDocuments())
                    .as(collection).isEqualTo(count * 3));
            Set<String> newIds = allIds();
            newIds.removeAll(idsBefore);
            softly.assertThat(newIds).hasSize(idsBefore.size() * 2);
        });

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(firstId);
        AdventureData survivor = mongoTemplate.findById(original.getId(), AdventureData.class);
        assertThat(survivor).isNotNull();
        assertThat(survivor.getLocationData()).hasSize(2);
        assertThat(EmbeddedKeys.ofAll(mongoTemplate)).hasSize(16);
    }

    @Test
    void aBrandNewEmptyAdventureCanBeExportedAndImported() {
        AdventureData empty = new AdventureData();
        empty.setTitle("Empty");
        TestSupporter.save(mongoTemplate, empty);

        AdventureImporter.ImportResult result = importer.importAdventure(exporter.export(empty.getId()));

        AdventureData imported = mongoTemplate.findById(result.adventureId(), AdventureData.class);
        assertThat(imported).isNotNull();
        assertThat(imported.getTitle()).isEqualTo("Empty (imported)");
        assertThat(imported.getLocationData()).isEmpty();
        assertThat(imported.getId()).isNotEqualTo(empty.getId());
    }

    @Test
    void aFileFromAnotherBuilderVersionImportsButIsFlagged() {
        byte[] file = exporter.export(original.getId());

        assertThat(importerWithVersion("9.9.9").importAdventure(file).builderVersionDiffers()).isTrue();
    }

    @Test
    void aLeadingByteOrderMarkIsIgnored() {
        byte[] file = ("﻿" + new String(exporter.export(original.getId()), StandardCharsets.UTF_8))
                .getBytes(StandardCharsets.UTF_8);

        assertThat(importer.importAdventure(file).adventureId()).isNotBlank();
    }

    @Test
    void anEmptyFileIsRejected() {
        assertThatThrownBy(() -> importer.importAdventure(new byte[0]))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("empty");
    }

    @Test
    void textThatIsNotJsonIsRejected() {
        assertThatThrownBy(() -> importer.importAdventure("this is not json".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("not valid JSON");
    }

    @Test
    void jsonThatIsNotAnAdventureFileIsRejected() {
        byte[] file = editedExport(envelope -> envelope.put("format", "something-else"));

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("not an adventure file");
    }

    @Test
    void aFileFromANewerFormatVersionIsRejected() {
        int newer = AdventureExporter.FORMAT_VERSION + 1;
        byte[] file = editedExport(envelope -> envelope.put("formatVersion", newer));

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("version " + newer);
    }

    /** A file written before the type aliases and the renamed reference fields (format 1) is upgraded on import. */
    @Test
    void importsAVersionOneFile() {
        Document carried = new Document("_id", "c1")
                .append("_class", "com.pdg.adventure.model.condition.CarriedConditionData").append("itemId", "i1");
        Document not = new Document("_id", "n1")
                .append("_class", "com.pdg.adventure.model.condition.NotConditionData").append("preCondition", carried);
        Document setVariable = new Document("_id", "s1")
                .append("_class", "com.pdg.adventure.model.action.SetVariableActionData")
                .append("variableName", "score").append("variableValue", 3);
        Document command = new Document("_id", "cmd-v1").append("preConditions", List.of(not))
                                                        .append("actions", List.of(setVariable));
        byte[] recorded = new String(StoredAdventures.formatTwoFile(), StandardCharsets.UTF_8)
                .replace("\"action.MoveItem\"", "\"com.pdg.adventure.model.action.MoveItemActionData\"")
                .getBytes(StandardCharsets.UTF_8);
        byte[] file = edited(recorded, envelope -> {
            envelope.put("formatVersion", 1);
            Document adventure = adventureIn(envelope);
            Document workflow = adventure.get("workflowData", Document.class);
            List<Object> commands = new ArrayList<>(workflow.getList("commands", Object.class, List.of()));
            commands.add(command);
            workflow.put("commands", commands);
        });

        String id = importer.importAdventure(file).adventureId();

        AdventureData adventure = mongoTemplate.findById(id, AdventureData.class);
        assertNested(adventure);
        CommandData imported = adventure.getWorkflowData().getCommands().getLast();
        assertThat(imported.getPreConditions().getFirst())
                .isInstanceOfSatisfying(NotConditionData.class, notData -> assertThat(notData.getPreCondition())
                        .isInstanceOfSatisfying(CarriedConditionData.class,
                                                c -> assertThat(c.getThingId()).isEqualTo("i1")));
        assertThat(imported.getActions().getFirst())
                .isInstanceOfSatisfying(SetVariableActionData.class, a -> assertThat(a.getValue()).isEqualTo(3));
    }

    @Test
    void aFileThatIsTooLargeIsRejected() {
        AdventureImporter small = new AdventureImporter(mongoTemplate, BuilderVersion.of("1.2.3"), 10);

        assertThatThrownBy(() -> small.importAdventure(exporter.export(original.getId())))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("larger than");
    }

    @Test
    void aCollectionAdventuresDoNotUseIsRejectedAndNothingIsInserted() {
        byte[] file = editedExport(envelope -> envelope.get("documents", Document.class)
                                                       .put("savedgames", List.of(new Document("_id", "evil"))));
        Map<String, Long> countsBefore = counts();

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("savedgames");
        assertThat(counts()).isEqualTo(countsBefore);
        assertThat(mongoTemplate.getCollection("savedgames").countDocuments()).isZero();
    }

    @Test
    void anAdventureWithoutATitleGetsNoSuffix() {
        byte[] file = editedExport(envelope -> adventureIn(envelope).remove("title"));

        String id = importer.importAdventure(file).adventureId();

        assertThat(mongoTemplate.findById(id, AdventureData.class).getTitle()).isEmpty();
    }

    @Test
    void aFileWithTwoAdventuresIsRejected() {
        byte[] file = editedExport(envelope -> {
            List<Object> adventures = new ArrayList<>(envelope.get("documents", Document.class)
                                                              .getList("adventures", Object.class));
            adventures.add(new Document("_id", "another-one").append("title", "x"));
            envelope.get("documents", Document.class).put("adventures", adventures);
        });

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("exactly one adventure");
    }

    @Test
    void aFileMissingADocumentItReferencesIsRejectedAndNothingIsInserted() {
        byte[] file = editedExport(envelope -> envelope.get("documents", Document.class).remove("words"));
        Map<String, Long> countsBefore = counts();

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("does not contain");
        assertThat(counts()).isEqualTo(countsBefore);
    }

    @Test
    void aDocumentWithoutAnIdIsRejected() {
        byte[] file = editedExport(envelope -> envelope.get("documents", Document.class)
                                                       .getList("words", Document.class).getFirst().remove("_id"));

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("damaged");
    }

    private static Document vocabularyReference(Document anEnvelope) {
        return adventureIn(anEnvelope).get("vocabularyData", Document.class);
    }

    private static Document adventureIn(Document anEnvelope) {
        return anEnvelope.get("documents", Document.class).getList("adventures", Document.class).getFirst();
    }

    private static Document documentIn(Document anEnvelope, String aCollection, String anId) {
        return anEnvelope.get("documents", Document.class).getList(aCollection, Document.class).stream()
                         .filter(document -> anId.equals(document.get("_id"))).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> itemsOf(Document aContainer) {
        return (List<Object>) aContainer.get("items");
    }

    private void assertRejected(byte[] aFile, String aMessagePart) {
        Map<String, Long> countsBefore = counts();

        assertThatThrownBy(() -> importer.importAdventure(aFile))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining(aMessagePart);

        assertThat(counts()).isEqualTo(countsBefore);
    }

    // A reference whose id is not a string can pass a toString() comparison and still be resolved by MongoDB
    // against documents the file does not contain - e.g. another author's.
    @Test
    void aReferenceWhoseIdIsNotAStringIsRejected() {
        byte[] file = editedExport(envelope -> {
            Document reference = vocabularyReference(envelope);
            reference.put("$id", new Symbol(reference.getString("$id")));
        });
        Map<String, Long> countsBefore = counts();

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("reference");
        assertThat(counts()).isEqualTo(countsBefore);
    }

    @Test
    void aReferenceThatNamesAnotherDatabaseIsRejected() {
        byte[] file = editedExport(envelope -> vocabularyReference(envelope).put("$db", "someone-elses"));

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("reference");
    }

    @Test
    void aFieldNameStartingWithADollarIsRejected() {
        byte[] file = editedExport(envelope -> envelope.get("documents", Document.class)
                                                       .getList("adventures", Document.class).getFirst()
                                                       .put("$where", "1"));

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("$where");
    }

    // The file is well-formed but the builder cannot map it (an unknown font): nothing may stay behind.
    @Test
    void aFileTheBuilderCannotReadIsRejectedAndNothingIsLeftBehind() {
        byte[] file = editedExport(envelope -> envelope.get("documents", Document.class)
                                                       .getList("adventures", Document.class).getFirst()
                                                       .put("font", "NO_SUCH_FONT"));
        Map<String, Long> countsBefore = counts();

        assertThatThrownBy(() -> importer.importAdventure(file))
                .isInstanceOf(AdventureImportException.class).hasMessageContaining("cannot read");
        assertThat(counts()).isEqualTo(countsBefore);
    }

    // A new @Document collection must be a deliberate decision: importable (add it to the allowlist) or excluded here.
    @Test
    void everyMongoCollectionIsEitherImportableOrDeliberatelyExcluded() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(
                new AnnotationTypeFilter(org.springframework.data.mongodb.core.mapping.Document.class));
        Set<String> collections = new HashSet<>();
        for (BeanDefinition definition : scanner.findCandidateComponents("com.pdg.adventure")) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            if (type.getProtectionDomain().getCodeSource().getLocation().getPath().contains("/test-classes/")) {
                continue; // test fixtures (e.g. TestStore) are not part of the model
            }
            String collection = type.getAnnotation(org.springframework.data.mongodb.core.mapping.Document.class)
                                    .collection();
            // without an explicit name Spring Data uses the uncapitalized class name
            collections.add(collection.isEmpty() ? StringUtils.uncapitalize(type.getSimpleName()) : collection);
        }

        Set<String> expected = new HashSet<>(AdventureImporter.ALLOWED_COLLECTIONS);
        expected.add("savedgames"); // saved games belong to a player's progress, not to the adventure
        assertThat(collections).isEqualTo(expected);
    }

    @Test
    void anOlderFileWithInlinePictureBytes_stillImportsAndShowsThePicture() {
        byte[] file = editedExport(envelope -> {
            Document documents = envelope.get("documents", Document.class);
            documents.remove("picturecontent");
            documents.getList("pictures", Document.class).forEach(picture -> {
                picture.remove("pictureContent");
                picture.put("content", new Binary(new byte[] {1, 2, 3}));
            });
        });

        AdventureImporter.ImportResult result = importer.importAdventure(file);

        AdventureData imported = mongoTemplate.findById(result.adventureId(), AdventureData.class);
        assertThat(imported.getPictureData().values()).hasSize(1)
                .allSatisfy(picture -> assertThat(picture.imageBytes()).containsExactly(1, 2, 3));
    }

    @Test
    void importsAVersionTwoFile() {
        Set<String> idsInTheFile = new HashSet<>();
        StoredAdventures.formatTwoDocuments().values().forEach(
                documents -> documents.forEach(document -> idsInTheFile.add(document.getString("_id"))));
        mongoTemplate.getDb().drop();

        String id = importer.importAdventure(StoredAdventures.formatTwoFile()).adventureId();

        assertNested(mongoTemplate.findById(id, AdventureData.class));
        assertThat(EmbeddedKeys.of(mongoTemplate, id)).hasSize(10).allSatisfy(
                key -> assertThat(idsInTheFile).doesNotContain(key.substring(key.indexOf('/') + 1)));
        assertThat(allIds()).doesNotContainAnyElementsOf(idsInTheFile);
        assertThat(mongoTemplate.getCollectionNames()).doesNotContain("locations", "containers", "items");
    }

    @Test
    void importingAVersionTwoFileTwice_givesTwoIndependentAdventures() {
        String firstId = importer.importAdventure(StoredAdventures.formatTwoFile()).adventureId();
        String secondId = importer.importAdventure(StoredAdventures.formatTwoFile()).adventureId();

        assertThat(EmbeddedKeys.of(mongoTemplate, firstId))
                .doesNotContainAnyElementsOf(EmbeddedKeys.of(mongoTemplate, secondId));
        TestSupporter.adventureService(mongoTemplate).deleteAdventure(firstId);
        assertNested(mongoTemplate.findById(secondId, AdventureData.class));
    }

    @Test
    void aVersionTwoFileMissingAnItem_isRejected() {
        assertRejected(editedFormatTwo(envelope -> envelope.get("documents", Document.class)
                .getList("items", Document.class).removeIf(item -> "item-coin".equals(item.get("_id")))),
                       "does not contain");
    }

    @Test
    void aVersionTwoFileWithAContainerInsideItself_isRejected() {
        assertRejected(editedFormatTwo(envelope -> itemsOf(documentIn(envelope, "containers", "item-bag"))
                .add(new Document("$ref", "containers").append("$id", "item-chest"))), "cannot be put together");
    }

    @Test
    void aVersionTwoReferenceThatNamesAnotherDatabase_isRejected() {
        assertRejected(editedFormatTwo(envelope -> adventureIn(envelope).get("playerPocket", Document.class)
                                                                        .put("$db", "someone-elses")), "reference");
    }

    @Test
    void aCurrentFileWithALocationsCollection_isRejected() {
        assertRejected(editedExport(envelope -> envelope.get("documents", Document.class)
                .put("locations", List.of(new Document("_id", "evil")))), "locations");
    }

    @Test
    void aReferenceToAStoredItem_isRejected() {
        assertRejected(editedExport(envelope -> itemsOf(adventureIn(envelope).get("playerPocket", Document.class))
                .add(new Document("$ref", "items").append("$id", "someone-elses"))), "reference");
    }

    @Test
    void anEmbeddedItemWithoutAnId_isRejected() {
        assertRejected(editedExport(envelope -> ((Document) itemsOf(
                adventureIn(envelope).get("playerPocket", Document.class)).getFirst()).remove("_id")), "damaged");
    }

    @Test
    void twoEmbeddedItemsWithTheSameId_areRejected() {
        assertRejected(editedExport(envelope -> {
            List<Object> items = itemsOf(adventureIn(envelope).get("playerPocket", Document.class));
            items.add(new Document((Document) items.getFirst()));
        }), "damaged");
    }

    @Test
    void twoItemsWithTheSameId_oneNotPlaced_areRejected() {
        assertRejected(editedExport(envelope -> {
            Document adventure = adventureIn(envelope);
            Document key = (Document) itemsOf(adventure.get("playerPocket", Document.class)).getFirst();
            itemsOf(adventure.get("unplacedItems", Document.class)).add(new Document(key));
        }), "damaged");
    }

    @Test
    void exportThenImport_keepsUnplacedItems() {
        ItemContainerData chest = new ItemContainerData("chest");
        ItemData coin = new ItemData();
        coin.setWeight(7);
        chest.getItems().add(coin);
        TestSupporter.addUnplaced(original, chest);
        persist(original);

        String id = importer.importAdventure(exporter.export(original.getId())).adventureId();

        AdventureData imported = mongoTemplate.findById(id, AdventureData.class);
        assertThat(imported.getUnplacedItems().getItems()).singleElement().isInstanceOfSatisfying(
                ItemContainerData.class, holder -> {
                    assertThat(holder.getId()).isNotEqualTo(chest.getId());
                    assertThat(holder.getItems()).singleElement().satisfies(held -> {
                        assertThat(held.getWeight()).isEqualTo(7);
                        assertThat(held.getId()).isNotEqualTo(coin.getId());
                    });
                });
    }

    /** A file written before items could be without a place (format 3) has no list of them. */
    @Test
    void importsAVersionThreeFile() {
        byte[] file = editedExport(envelope -> {
            envelope.put("formatVersion", 3);
            adventureIn(envelope).remove("unplacedItems");
        });

        AdventureData imported = mongoTemplate.findById(importer.importAdventure(file).adventureId(),
                                                        AdventureData.class);

        assertThat(imported.getUnplacedItems().getItems()).isEmpty();
        assertThat(imported.getLocationData()).hasSize(2);
        assertThat(imported.getPlayerPocket().getItems()).hasSize(1);
    }

    @Test
    void aLocationStoredUnderAnotherId_isRejected() {
        assertRejected(editedExport(envelope -> {
            Document locations = adventureIn(envelope).get("locationData", Document.class);
            locations.put("another-id", locations.remove(locations.keySet().iterator().next()));
        }), "damaged");
    }

    /** The places of everything in {@link StoredAdventures#nested()}, found by the nouns because the ids are new. */
    private static void assertNested(AdventureData anAdventure) {
        LocationData cellar = anAdventure.getLocationData().get(anAdventure.getCurrentLocationId());
        assertThat(cellar.getDescriptionData().getSafeNoun()).isEqualTo("cellar");
        assertThat(nouns(cellar.getItemContainerData())).containsExactly("lamp", "chest");
        ItemContainerData chest = (ItemContainerData) cellar.getItemContainerData().getItems().get(1);
        assertThat(nouns(chest)).containsExactly("bag");
        ItemContainerData bag = (ItemContainerData) chest.getItems().getFirst();
        assertThat(nouns(bag)).containsExactly("coin");
        assertThat(nouns(anAdventure.getPlayerPocket())).containsExactly("key");
        LocationData attic = anAdventure.getLocationData()
                                        .get(cellar.getDirectionsData().iterator().next().getDestinationId());
        assertThat(attic.getDescriptionData().getSafeNoun()).isEqualTo("attic");
        assertThat(attic.getItemContainerData().getItems()).isEmpty();
        assertThat(cellar.getCommandProviderData().getAvailableCommands().get("chain-take").getCommands().getFirst()
                         .getActions().getFirst()).isInstanceOfSatisfying(MoveItemActionData.class, move -> {
            assertThat(move.getThingId()).isEqualTo(bag.getItems().getFirst().getId());
            assertThat(move.getDestinationId()).isEqualTo(anAdventure.getPlayerPocket().getId());
        });
    }

    private static List<String> nouns(ItemContainerData aContainer) {
        return aContainer.getItems().stream().map(item -> item.getDescriptionData().getSafeNoun()).toList();
    }

    private byte[] fileWithAnActionOfColour(String anAlias, Object aColour) {
        return editedExport(envelope -> adventureIn(envelope).put("workflowData", new Document("commands", List.of(
                new Document("_id", "01colourcommand").append("actions", List.of(
                        new Document("_id", "01colouraction").append("colour", aColour)
                                                              .append("_class", anAlias)))))));
    }

    @Test
    void aBrokenColour_isRejectedAndNothingIsInserted() {
        Map<String, Long> countsBefore = counts();

        for (Object colour : List.of("red; background:url(x)", "", 5)) {
            assertRejected(fileWithAnActionOfColour("action.Ink", colour), "colour");
            assertRejected(fileWithAnActionOfColour("action.Paper", colour), "colour");
        }
        assertThat(counts()).isEqualTo(countsBefore);
    }

    @Test
    void aValidOrDefaultColour_isImported() {
        assertThat(importer.importAdventure(fileWithAnActionOfColour("action.Ink", "#FF0000")).adventureId()).isNotBlank();
        assertThat(importer.importAdventure(fileWithAnActionOfColour("action.Paper", "DEFAULT")).adventureId())
                .isNotBlank();
    }
}

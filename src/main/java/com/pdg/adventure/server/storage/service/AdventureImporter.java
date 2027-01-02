package com.pdg.adventure.server.storage.service;

import lombok.Getter;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.exception.AdventureImportException;

/**
 * Reads a file written by {@link AdventureExporter} into this database as a new, independent adventure.
 * <p>
 * The file is untrusted input. Everything is checked before the first insert - format and version, the collections
 * (an allowlist, so a crafted file cannot write elsewhere), exactly one adventure, an id on every document and
 * no reference to a document the file lacks. Then every document gets a new id (see {@link AdventureDuplicator}),
 * so an import can never overwrite anything and importing a file twice gives two adventures.
 */
@Service
public class AdventureImporter {
    private static final Logger LOG = LoggerFactory.getLogger(AdventureImporter.class);

    private static final Set<String> COLOUR_ACTIONS = Set.of("action.Ink", "action.Paper");

    /** Every {@code @Document} collection an adventure reaches. Deliberately without saved games. */
    public static final Set<String> ALLOWED_COLLECTIONS = Set.of(
            "adventures", "pictures", "picturecontent", "sounds", "soundcontent", "vocabularies", "words");

    /** Up to this format version, locations, containers and items were documents of their own. */
    private static final int LAST_VERSION_WITH_OWNED_DOCUMENTS = 2;

    public static final long DEFAULT_MAX_BYTES = 50L * 1024 * 1024;

    private static final long MEGABYTE = 1024L * 1024;
    private static final String TITLE_SUFFIX = " (imported)";
    private static final String NOT_AN_ADVENTURE_FILE = "This is not an adventure file.";

    /** @param builderVersionDiffers the file was written by another version of the builder than this one */
    public record ImportResult(String adventureId, boolean builderVersionDiffers) {
    }

    private final MongoTemplate mongoTemplate;
    private final AdventureDocumentGraph graph;
    private final BuilderVersion builderVersion;
    @Getter
    private final long maxBytes;

    public AdventureImporter(MongoTemplate aMongoTemplate, BuilderVersion aBuilderVersion,
                             @Value("${adventure.import.max-bytes:" + DEFAULT_MAX_BYTES + "}") long aMaxBytes) {
        mongoTemplate = aMongoTemplate;
        graph = new AdventureDocumentGraph(aMongoTemplate);
        builderVersion = aBuilderVersion;
        maxBytes = aMaxBytes;
    }

    /**
     * The new adventure has the title in the file with "(imported)" added, like a duplicate has "(copy)".
     *
     * @return the id of the new adventure
     * @throws AdventureImportException if the file is not a complete adventure file this builder can read
     */
    public ImportResult importAdventure(byte[] aJson) {
        if (aJson == null || aJson.length == 0) {
            throw new AdventureImportException("The file is empty.");
        }
        if (aJson.length > maxBytes) {
            throw new AdventureImportException("The file is larger than the allowed " + describe(maxBytes) + ".");
        }

        Document envelope = parse(aJson);
        int formatVersion = checkHeader(envelope);
        Set<String> allowed = allowedCollections(formatVersion);
        Map<String, List<Document>> documents = readDocuments(envelope, allowed);
        // before the upgrade, which puts documents in the place of the references to them
        documents.values().forEach(docs -> docs.forEach(doc -> checkShape(doc, allowed)));
        documents.values().forEach(docs -> docs.forEach(AdventureImporter::checkColours));
        checkComplete(documents);
        try {
            ExportFormatUpgrades.upgrade(formatVersion, documents);
        } catch (EmbeddingException e) {
            throw new AdventureImportException("The file contains locations or items that cannot be put together: "
                                               + e.getMessage() + ".", e);
        }
        checkComplete(documents);
        checkEmbeddedIds(documents.get(AdventureDocumentGraph.ADVENTURES).getFirst());

        String fileVersion = envelope.getString("builderVersion");
        Optional<String> currentVersion = builderVersion.current();
        boolean differs = fileVersion != null && currentVersion.isPresent()
                          && !fileVersion.equals(currentVersion.get());

        Map<String, List<Document>> copies = AdventureDocumentGraph.copyWithNewIds(documents);
        Document adventure = copies.get(AdventureDocumentGraph.ADVENTURES).getFirst();
        if (adventure.get("title") instanceof String title) {
            adventure.put("title", title + TITLE_SUFFIX);
        }
        Instant now = Instant.now();
        adventure.put("createdAt", now);
        adventure.put("updatedAt", now);

        graph.insertAll(copies);
        String adventureId = adventure.get(AdventureDocumentGraph.ID).toString();
        verifyReadable(adventureId, copies);
        LOG.info("Imported adventure '{}' as {} ({} documents)", adventure.get("title"), adventureId,
                 copies.values().stream().mapToInt(List::size).sum());
        return new ImportResult(adventureId, differs);
    }

    /**
     * A file can be well-formed and still hold content this builder cannot map (e.g. an unknown font). Read the
     * adventure back the way the application will, and take the copy out again by raw ids if that fails - an
     * adventure nobody can open must not stay behind, and deleting it through the service would need the same mapping.
     */
    private void verifyReadable(String anAdventureId, Map<String, List<Document>> aCopies) {
        try {
            AdventureData adventure = mongoTemplate.findById(anAdventureId, AdventureData.class);
            if (adventure == null) {
                throw new IllegalStateException("Imported adventure vanished: " + anAdventureId);
            }
        } catch (RuntimeException e) {
            graph.deleteAll(aCopies);
            LOG.warn("Rejected an adventure file whose content cannot be read", e);
            throw new AdventureImportException("The file contains data this builder cannot read.", e);
        }
    }

    /** The collections a file of the given format version may hold and refer to. */
    static Set<String> allowedCollections(int aFormatVersion) {
        if (aFormatVersion > LAST_VERSION_WITH_OWNED_DOCUMENTS) {
            return ALLOWED_COLLECTIONS;
        }
        Set<String> result = new HashSet<>(ALLOWED_COLLECTIONS);
        result.addAll(OwnedDocuments.COLLECTIONS);
        return result;
    }

    private static void checkComplete(Map<String, List<Document>> someDocuments) {
        List<String> dangling = AdventureDocumentGraph.findDanglingReferences(someDocuments);
        if (!dangling.isEmpty()) {
            throw new AdventureImportException("The file is incomplete: it refers to documents it does not contain ("
                                               + String.join(", ", dangling.stream().limit(5).toList()) + ").");
        }
    }

    /** Commands refer to locations, containers and items by their ids, so each needs one that nothing else has. */
    private static void checkEmbeddedIds(Document anAdventure) {
        Set<String> ids = new HashSet<>();
        for (OwnedDocuments.Owned owned : OwnedDocuments.embeddedIn(anAdventure)) {
            if (!(owned.document().get(AdventureDocumentGraph.ID) instanceof String id) || id.isBlank()
                || !ids.add(id)) {
                throw damagedDocumentIn(owned.collection());
            }
        }
        if (anAdventure.get("locationData") instanceof Document locations) {
            locations.forEach((key, value) -> {
                if (value instanceof Document location && !key.equals(location.get(AdventureDocumentGraph.ID))) {
                    throw damagedDocumentIn("locations");
                }
            });
        }
    }

    private static AdventureImportException damagedDocumentIn(String aCollection) {
        return new AdventureImportException("The file contains a damaged or duplicated document in '" + aCollection
                                            + "'.");
    }

    /**
     * Every sub-document with a reference key must be exactly {@code {$ref: <allowed collection>, $id: <string>}}:
     * MongoDB resolves other id types and a {@code $db} by itself, and so could reach documents the file does not
     * contain. Any other field name starting with {@code $} is not something an adventure has either.
     */
    private static void checkShape(Object aNode, Set<String> someCollections) {
        switch (aNode) {
            case Document document when hasReferenceKey(document) && !isValidReference(document, someCollections) ->
                    throw new AdventureImportException("The file contains a reference that is not valid.");
            case Document document when hasReferenceKey(document) -> { /* a valid reference: a leaf, nothing below it */ }
            case Document document -> document.forEach((name, value) -> {
                if (name.startsWith("$")) {
                    throw new AdventureImportException("The file contains a field name '" + name
                                                       + "', which adventures do not use.");
                }
                checkShape(value, someCollections);
            });
            case Iterable<?> iterable -> iterable.forEach(
                    value -> checkShape(value, someCollections));
            case null, default -> { /* a leaf value */ }
        }
    }

    /** An Ink or Paper with a broken colour would read back well, but its adventure could not be run. */
    private static void checkColours(Object aNode) {
        switch (aNode) {
            case Document document -> {
                Object colour = document.get("colour");
                if (COLOUR_ACTIONS.contains(String.valueOf(document.get("_class"))) && colour != null
                    && !isColour(colour)) {
                    throw new AdventureImportException("The file contains an Ink or Paper action with a colour that is "
                                                       + "not valid: " + colour);
                }
                document.values().forEach(AdventureImporter::checkColours);
            }
            case Iterable<?> iterable -> iterable.forEach(AdventureImporter::checkColours);
            case null, default -> { /* a leaf value */ }
        }
    }

    private static boolean isColour(Object aValue) {
        return aValue instanceof String text
               && (GameColour.DEFAULT.equals(text) || GameColour.parse(text).isPresent());
    }

    private static boolean hasReferenceKey(Document aDocument) {
        return aDocument.containsKey("$ref") || aDocument.containsKey("$id") || aDocument.containsKey("$db");
    }

    private static boolean isValidReference(Document aDocument, Set<String> someCollections) {
        return aDocument.size() == 2 && aDocument.get("$ref") instanceof String collection
               && someCollections.contains(collection) && aDocument.get("$id") instanceof String;
    }

    private static Document parse(byte[] aJson) {
        String text = new String(aJson, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1); // a byte order mark, as some editors write it
        }
        try {
            return Document.parse(text);
        } catch (RuntimeException e) {
            throw new AdventureImportException("The file is not valid JSON.", e);
        }
    }

    /** @return the file's format version */
    private static int checkHeader(Document anEnvelope) {
        if (!AdventureExporter.FORMAT.equals(anEnvelope.get("format"))
            || !(anEnvelope.get("formatVersion") instanceof Number version)) {
            throw new AdventureImportException(NOT_AN_ADVENTURE_FILE);
        }
        if (version.intValue() < 1) {
            throw new AdventureImportException(NOT_AN_ADVENTURE_FILE);
        }
        if (version.intValue() > AdventureExporter.FORMAT_VERSION) {
            throw new AdventureImportException("The file uses format version " + version.intValue()
                                               + ", but this builder reads up to version "
                                               + AdventureExporter.FORMAT_VERSION + ". Please update the builder.");
        }
        return version.intValue();
    }

    private static Map<String, List<Document>> readDocuments(Document anEnvelope, Set<String> someCollections) {
        if (!(anEnvelope.get("documents") instanceof Document raw)) {
            throw new AdventureImportException(NOT_AN_ADVENTURE_FILE);
        }
        Map<String, List<Document>> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            String collection = entry.getKey();
            if (!someCollections.contains(collection)) {
                throw new AdventureImportException("The file contains data for '" + collection
                                                   + "', which adventures do not use.");
            }
            if (!(entry.getValue() instanceof List<?> list)) {
                throw new AdventureImportException(NOT_AN_ADVENTURE_FILE);
            }
            Set<String> ids = new HashSet<>();
            List<Document> docs = new ArrayList<>(list.size());
            for (Object element : list) {
                if (!(element instanceof Document doc) || !(doc.get(AdventureDocumentGraph.ID) instanceof String id)
                    || id.isBlank() || !ids.add(id)) {
                    throw damagedDocumentIn(collection);
                }
                docs.add(doc);
            }
            result.put(collection, docs);
        }
        if (result.getOrDefault(AdventureDocumentGraph.ADVENTURES, List.of()).size() != 1) {
            throw new AdventureImportException("The file must contain exactly one adventure.");
        }
        return result;
    }

    private static String describe(long aByteCount) {
        return aByteCount >= MEGABYTE ? aByteCount / MEGABYTE + " MB" : aByteCount + " bytes";
    }
}

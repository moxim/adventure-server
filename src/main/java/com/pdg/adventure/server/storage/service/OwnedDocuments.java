package com.pdg.adventure.server.storage.service;

import com.mongodb.DBRef;
import org.bson.Document;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.pdg.adventure.model.ItemContainerData;

/**
 * The locations, containers and items of an adventure as raw documents. They belong to one adventure only. Earlier
 * builders stored each in a collection of its own and referred to it; {@link #embed} puts them into the adventure
 * document instead.
 */
final class OwnedDocuments {
    private static final String LOCATIONS = "locations";
    private static final String CONTAINERS = "containers";
    private static final String ITEMS = "items";

    static final Set<String> COLLECTIONS = Set.of(LOCATIONS, CONTAINERS, ITEMS);

    /**
     * How many containers may sit inside each other. MongoDB refuses documents nested deeper than 100 levels, and a
     * container takes two (itself and its list of items).
     */
    static final int MAX_CONTAINER_DEPTH = 30;

    private static final String LOCATION_DATA = "locationData";
    private static final String ITEM_CONTAINER_DATA = "itemContainerData";
    private static final String PLAYER_POCKET = "playerPocket";
    /** The field of a container, which happens to have the name of the collection. */
    private static final String ITEMS_FIELD = "items";
    private static final String CONTAINER_CLASS = ItemContainerData.class.getName();

    /** One embedded location, container or item, and the collection it was stored in before. */
    record Owned(String collection, Document document) {
    }

    private final Function<DBRef, Document> lookup;
    private final Set<String> embedded = new HashSet<>();

    private OwnedDocuments(Function<DBRef, Document> aLookup) {
        lookup = aLookup;
    }

    /** True if any reference to one of {@link #COLLECTIONS} is left anywhere in the adventure. */
    static boolean hasReferences(Document anAdventure) {
        return !referencesIn(anAdventure).isEmpty();
    }

    /**
     * A copy of the adventure with each reference to a location, container or item replaced by its document,
     * recursively. The argument and the documents looked up stay as they are.
     *
     * @param aLookup finds the document of a reference; null if there is none
     * @throws EmbeddingException if a document is missing or referenced more than once, if a reference is in a place
     *                            where adventures have none, or beyond {@link #MAX_CONTAINER_DEPTH}
     */
    static Document embed(Document anAdventure, Function<DBRef, Document> aLookup) {
        OwnedDocuments owned = new OwnedDocuments(aLookup);
        Document result = new Document(anAdventure);
        if (result.get(LOCATION_DATA) instanceof Document locations) {
            Document copy = new Document(locations);
            copy.replaceAll((_, location) -> owned.resolve(location, Set.of(LOCATIONS), owned::embedIntoLocation));
            result.put(LOCATION_DATA, copy);
        }
        owned.embedContainer(result, PLAYER_POCKET);

        List<String> left = referencesIn(result);
        if (!left.isEmpty()) {
            throw new EmbeddingException("Unexpected reference to " + left.getFirst());
        }
        return result;
    }

    /** Every embedded location, container and item at any depth, found by its place in the adventure. */
    static List<Owned> embeddedIn(Document anAdventure) {
        List<Owned> result = new ArrayList<>();
        if (anAdventure.get(LOCATION_DATA) instanceof Document locations) {
            for (Object value : locations.values()) {
                if (isEmbedded(value)) {
                    Document location = (Document) value;
                    result.add(new Owned(LOCATIONS, location));
                    addContainer(location.get(ITEM_CONTAINER_DATA), result);
                }
            }
        }
        addContainer(anAdventure.get(PLAYER_POCKET), result);
        return result;
    }

    private static void addContainer(Object aValue, List<Owned> aResult) {
        if (isEmbedded(aValue)) {
            Document container = (Document) aValue;
            aResult.add(new Owned(CONTAINERS, container));
            addItemsOf(container, aResult);
        }
    }

    private static void addItemsOf(Document aContainer, List<Owned> aResult) {
        if (aContainer.get(ITEMS_FIELD) instanceof List<?> items) {
            for (Object value : items) {
                if (isEmbedded(value)) {
                    Document item = (Document) value;
                    // the class is written only where it is not the declared ItemData
                    aResult.add(new Owned(CONTAINER_CLASS.equals(item.get("_class")) ? CONTAINERS : ITEMS, item));
                    addItemsOf(item, aResult);
                }
            }
        }
    }

    private static boolean isEmbedded(Object aValue) {
        return aValue instanceof Document && AdventureDocumentGraph.asReference(aValue) == null;
    }

    private Document embedIntoLocation(Document aLocation) {
        Document result = new Document(aLocation);
        embedContainer(result, ITEM_CONTAINER_DATA);
        return result;
    }

    private void embedContainer(Document anOwner, String aField) {
        if (anOwner.get(aField) != null) {
            anOwner.put(aField, resolve(anOwner.get(aField), Set.of(CONTAINERS),
                                        container -> embedIntoContainer(container, 1)));
        }
    }

    private Document embedIntoContainer(Document aContainer, int aDepth) {
        if (!(aContainer.get(ITEMS_FIELD) instanceof List<?> items)) {
            return aContainer; // an item that holds nothing
        }
        if (aDepth > MAX_CONTAINER_DEPTH) {
            throw new EmbeddingException("More than " + MAX_CONTAINER_DEPTH + " containers inside each other: "
                                         + AdventureDocumentGraph.key(CONTAINERS, aContainer.get("_id")));
        }
        List<Object> copy = new ArrayList<>(items.size());
        items.forEach(item -> copy.add(resolve(item, Set.of(CONTAINERS, ITEMS),
                                               inner -> embedIntoContainer(inner, aDepth + 1))));
        Document result = new Document(aContainer);
        result.put(ITEMS_FIELD, copy);
        return result;
    }

    /** The document behind a reference to one of the collections, or an already embedded one, with its own embedded. */
    private Object resolve(Object aValue, Set<String> someCollections, UnaryOperator<Document> anEmbedding) {
        DBRef reference = AdventureDocumentGraph.asReference(aValue);
        if (reference == null) {
            return aValue instanceof Document document ? anEmbedding.apply(document) : aValue;
        }
        if (!someCollections.contains(reference.getCollectionName())) {
            return aValue;
        }
        String key = AdventureDocumentGraph.key(reference.getCollectionName(), reference.getId());
        if (!embedded.add(key)) {
            throw new EmbeddingException("Referenced more than once: " + key);
        }
        Document document = lookup.apply(reference);
        if (document == null) {
            throw new EmbeddingException("Missing document " + key);
        }
        return anEmbedding.apply(document);
    }

    private static List<String> referencesIn(Document anAdventure) {
        return AdventureDocumentGraph.referencesIn(anAdventure).stream()
                                     .filter(reference -> COLLECTIONS.contains(reference.getCollectionName()))
                                     .map(reference -> AdventureDocumentGraph.key(reference.getCollectionName(),
                                                                                  reference.getId()))
                                     .toList();
    }
}

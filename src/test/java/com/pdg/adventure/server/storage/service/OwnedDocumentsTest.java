package com.pdg.adventure.server.storage.service;

import com.mongodb.DBRef;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.server.storage.service.OwnedDocuments.Owned;
import com.pdg.adventure.server.testhelper.StoredAdventures;

/** Puts the recorded adventure's locations, containers and items into the adventure document. */
class OwnedDocumentsTest {
    private Map<String, List<Document>> stored;
    private Document adventure;

    @BeforeEach
    void readTheRecordedFile() {
        stored = StoredAdventures.formatTwoDocuments();
        adventure = stored.get("adventures").getFirst();
    }

    @Test
    void embedsEveryOwnedDocumentAtItsPlace() {
        Document embedded = embed();

        assertThat(keys(embedded)).containsExactlyInAnyOrder(
                "locations/loc-cellar", "locations/loc-attic", "containers/box-cellar", "containers/box-attic",
                "containers/box-pocket", "containers/item-chest", "containers/item-bag", "items/item-lamp",
                "items/item-coin", "items/item-key");
        Document cellar = location(embedded, "loc-cellar");
        Document chest = entry(cellar.get("itemContainerData", Document.class), "item-chest");
        assertThat(entry(entry(chest, "item-bag"), "item-coin").getInteger("weight")).isEqualTo(2);
        assertThat(entry(embedded.get("playerPocket", Document.class), "item-key")).isNotNull();
        assertThat(OwnedDocuments.hasReferences(adventure)).isTrue();
        assertThat(OwnedDocuments.hasReferences(embedded)).isFalse();
    }

    @Test
    void keepsEveryFieldOfEveryOwnedDocument() {
        List<Owned> owned = OwnedDocuments.embeddedIn(embed());

        assertThat(owned).hasSize(10).allSatisfy(
                one -> assertThat(withoutOwned(one.document()))
                        .isEqualTo(withoutOwned(find(one.collection(), one.document().getString("_id")))));
    }

    @Test
    void keepsTheOtherReferences() {
        Set<String> before = new HashSet<>();
        stored.values().forEach(documents -> documents.forEach(document -> collectOtherReferences(document, before)));
        Document embedded = embed();
        Set<String> after = new HashSet<>();
        collectOtherReferences(embedded, after);
        stored.forEach((collection, documents) -> {
            if (!OwnedDocuments.COLLECTIONS.contains(collection)) {
                documents.forEach(document -> collectOtherReferences(document, after));
            }
        });

        assertThat(before).contains("words/word-take", "pictures/picture-cellar", "sounds/sound-door",
                                    "vocabularies/vocabulary-nested");
        assertThat(after).isEqualTo(before);
    }

    @Test
    void leavesItsArgumentUnchanged() {
        embed();

        assertThat(stored).isEqualTo(StoredAdventures.formatTwoDocuments());
    }

    @Test
    void embeddingAgainChangesNothing() {
        Document embedded = embed();

        Document again = OwnedDocuments.embed(embedded, _ -> null);

        assertThat(again).isEqualTo(embedded);
    }

    @Test
    void acceptsTheReferencesOfADatabaseToo() {
        Document fromDatabase = new Document(adventure).append("playerPocket", new DBRef("containers", "box-pocket"));

        assertThat(OwnedDocuments.embed(fromDatabase, this::lookUp)).isEqualTo(embed());
    }

    @Test
    void refusesADanglingReference() {
        stored.get("items").removeIf(item -> "item-coin".equals(item.get("_id")));

        assertThatThrownBy(this::embed).isInstanceOf(EmbeddingException.class).hasMessageContaining("items/item-coin");
    }

    @Test
    void refusesADocumentReferencedTwice() {
        itemsOf("box-pocket").add(reference("items", "item-coin"));

        assertThatThrownBy(this::embed).isInstanceOf(EmbeddingException.class).hasMessageContaining("items/item-coin");
    }

    @Test
    void refusesAContainerInsideItself() {
        itemsOf("item-bag").add(reference("containers", "item-chest"));

        assertThatThrownBy(this::embed).isInstanceOf(EmbeddingException.class)
                                       .hasMessageContaining("containers/item-chest");
    }

    @Test
    void refusesContainersNestedTooDeep() {
        nestInPocket(ItemContainerData.MAX_DEPTH);
        assertThat(keys(embed())).contains("containers/nested-30", "items/nested-item");

        readTheRecordedFile();
        nestInPocket(ItemContainerData.MAX_DEPTH + 1);
        assertThatThrownBy(this::embed).isInstanceOf(EmbeddingException.class)
                                       .hasMessageContaining("containers/nested-31");
    }

    @Test
    void refusesOwnedDocumentsWhereAnAdventureHasNone() {
        find("items", "item-key").put("odd", reference("items", "item-odd"));
        stored.get("items").add(new Document("_id", "item-odd"));
        assertThatThrownBy(this::embed).isInstanceOf(EmbeddingException.class).hasMessageContaining("items/item-odd");

        readTheRecordedFile();
        itemsOf("box-attic").add(reference("locations", "loc-odd"));
        stored.get("locations").add(new Document("_id", "loc-odd"));
        assertThatThrownBy(this::embed).isInstanceOf(EmbeddingException.class)
                                       .hasMessageContaining("locations/loc-odd");
    }

    @Test
    void embeddedIn_skipsWhatIsNotAnOwnedDocument() {
        Document odd = new Document("locationData", new Document("a", null).append("b", "text")
                                                                           .append("c", reference("locations", "x")))
                .append("playerPocket", new Document("_id", "pocket")
                        .append("items", new ArrayList<>(Arrays.asList(null, 3, new Document("_id", "item")))));

        assertThat(keys(odd)).containsExactlyInAnyOrder("containers/pocket", "items/item");
        assertThat(OwnedDocuments.embeddedIn(new Document("_id", "empty"))).isEmpty();
    }

    @Test
    void copyWithNewIds_renewsEmbeddedIds() {
        Document embedded = embed();
        Map<String, List<Document>> originals = new LinkedHashMap<>(stored);
        OwnedDocuments.COLLECTIONS.forEach(originals::remove);
        originals.put("adventures", List.of(embedded));

        Document copy = AdventureDocumentGraph.copyWithNewIds(originals).get("adventures").getFirst();

        assertThat(ids(copy)).hasSize(10).doesNotContainAnyElementsOf(ids(embedded));
        Document locations = copy.get("locationData", Document.class);
        assertThat(locations).hasSize(2).allSatisfy(
                (key, location) -> assertThat(((Document) location).get("_id")).isEqualTo(key));

        Document cellar = location(copy, copy.getString("currentLocationId"));
        Document exit = cellar.getList("directionsData", Document.class).getFirst();
        assertThat(location(copy, exit.getString("destinationId")).get("descriptionData", Document.class)
                                                                  .getString("shortDescription")).isEqualTo("the attic");
        List<Document> things = cellar.get("itemContainerData", Document.class).getList("items", Document.class);
        Document bag = things.get(1).getList("items", Document.class).getFirst();
        Document coin = bag.getList("items", Document.class).getFirst();
        assertThat(coin.getString("parentContainerId")).isEqualTo(bag.getString("_id"));

        Document command = cellar.get("commandProviderData", Document.class).get("availableCommands", Document.class)
                                 .get("chain-take", Document.class).getList("commands", Document.class).getFirst();
        assertThat(command.getString("_id")).isEqualTo("command-take");
        assertThat(exit.get("commandData", Document.class).getString("_id")).isEqualTo("command-up");
        Document action = command.getList("actions", Document.class).getFirst();
        assertThat(action.getString("thingId")).isEqualTo(coin.getString("_id"));
        assertThat(action.getString("destinationId"))
                .isEqualTo(copy.get("playerPocket", Document.class).getString("_id"));
    }

    private Document embed() {
        return OwnedDocuments.embed(adventure, this::lookUp);
    }

    private Document lookUp(DBRef aReference) {
        return find(aReference.getCollectionName(), aReference.getId());
    }

    private Document find(String aCollection, Object anId) {
        return stored.get(aCollection).stream().filter(document -> anId.equals(document.get("_id"))).findFirst()
                     .orElse(null);
    }

    private List<Object> itemsOf(String aContainerId) {
        @SuppressWarnings("unchecked") List<Object> items = (List<Object>) find("containers", aContainerId).get("items");
        return items;
    }

    /** Puts that many containers into the pocket's place, one in the other (the pocket counts), and an item inside. */
    private void nestInPocket(int aDepth) {
        List<Object> items = itemsOf("box-pocket");
        for (int depth = 2; depth <= aDepth; depth++) {
            List<Object> inner = new ArrayList<>();
            stored.get("containers").add(new Document("_id", "nested-" + depth).append("items", inner)
                    .append("_class", "com.pdg.adventure.model.ItemContainerData"));
            items.add(reference("containers", "nested-" + depth));
            items = inner;
        }
        stored.get("items").add(new Document("_id", "nested-item"));
        items.add(reference("items", "nested-item"));
    }

    private static Document reference(String aCollection, String anId) {
        return new Document("$ref", aCollection).append("$id", anId);
    }

    private static Document location(Document anAdventure, String anId) {
        return anAdventure.get("locationData", Document.class).get(anId, Document.class);
    }

    private static Document entry(Document aContainer, String anId) {
        return aContainer.getList("items", Document.class).stream().filter(item -> anId.equals(item.get("_id")))
                         .findFirst().orElseThrow();
    }

    private static List<String> keys(Document anAdventure) {
        return OwnedDocuments.embeddedIn(anAdventure).stream()
                             .map(owned -> owned.collection() + "/" + owned.document().get("_id")).toList();
    }

    private static Set<Object> ids(Document anAdventure) {
        return OwnedDocuments.embeddedIn(anAdventure).stream().map(owned -> owned.document().get("_id"))
                             .collect(Collectors.toSet());
    }

    private static Document withoutOwned(Document aDocument) {
        Document result = new Document(aDocument);
        result.remove("itemContainerData");
        result.remove("items");
        return result;
    }

    private static void collectOtherReferences(Object aNode, Set<String> someReferences) {
        switch (aNode) {
            case Document document when document.containsKey("$ref") -> {
                if (!OwnedDocuments.COLLECTIONS.contains(document.getString("$ref"))) {
                    someReferences.add(document.getString("$ref") + "/" + document.get("$id"));
                }
            }
            case Document document -> document.values().forEach(value -> collectOtherReferences(value, someReferences));
            case List<?> list -> list.forEach(value -> collectOtherReferences(value, someReferences));
            case null, default -> { /* a leaf value */ }
        }
    }
}

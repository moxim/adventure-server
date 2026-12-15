package com.pdg.adventure.server.storage.service;

import com.mongodb.DBRef;
import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

/** Rewriting raw documents written before the type aliases and the consistent reference field names. */
class ActionConditionDocumentUpgradeTest {

    private static final String ACTION = "com.pdg.adventure.model.action.";
    private static final String CONDITION = "com.pdg.adventure.model.condition.";

    private static Document node(String aClassName) {
        return new Document("_id", "id-" + aClassName).append("_class", aClassName);
    }

    @Test
    void replacesTheClassNameByTheAlias() {
        Document drop = node(ACTION + "DropActionData").append("thingId", "i");

        assertThat(ActionConditionDocumentUpgrade.upgrade(drop)).isEqualTo(1);
        assertThat(drop.get("_class")).isEqualTo("action.Drop");
        assertThat(drop.get("thingId")).isEqualTo("i");
    }

    /** The alias is the one the class declares, which stays when a class is renamed later. */
    @Test
    void takesTheAliasFromTheClassAnnotation() {
        Document renamed = node(ACTION + "RenamedLaterActionData");

        ActionConditionDocumentUpgrade.upgrade(renamed);

        assertThat(renamed.get("_class")).isEqualTo("action.NamedFirst");
    }

    @Test
    void renamesTheKeysOfTheAffectedType() {
        Document carried = node(CONDITION + "CarriedConditionData").append("itemId", "i");
        Document same = node(CONDITION + "SameConditionData").append("variableNameOne", "a")
                                                             .append("variableNameTwo", "b");
        Document setVariable = node(ACTION + "SetVariableActionData").append("variableName", "v")
                                                                     .append("variableValue", 3);
        Document create = node(ACTION + "CreateActionData").append("containerProviderId", "c");
        Document add = node(ACTION + "AddVariableActionData").append("firstName", "a").append("secondName", "b");
        Document increment = node(ACTION + "IncrementVariableActionData").append("name", "score");

        ActionConditionDocumentUpgrade.upgrade(List.of(carried, same, setVariable, create, add, increment));

        assertSoftly(softly -> {
            softly.assertThat(carried).containsEntry("thingId", "i").doesNotContainKey("itemId");
            softly.assertThat(same).containsEntry("firstVariableName", "a").containsEntry("secondVariableName", "b")
                  .doesNotContainKeys("variableNameOne", "variableNameTwo");
            softly.assertThat(setVariable).containsEntry("value", 3).containsEntry("variableName", "v")
                  .doesNotContainKey("variableValue");
            softly.assertThat(create).containsEntry("containerId", "c").doesNotContainKey("containerProviderId");
            softly.assertThat(add).containsEntry("firstVariableName", "a").containsEntry("secondVariableName", "b")
                  .doesNotContainKeys("firstName", "secondName");
            softly.assertThat(increment).containsEntry("variableName", "score").doesNotContainKey("name");
        });
    }

    @Test
    void renamesKeysOnlyOnTheAffectedType() {
        Document print = node(ACTION + "PrintActionData").append("name", "v");
        Document subWorkflow = new Document("_id", "sw").append("name", "x")
                .append("commands", List.of(new Document("actions", List.of(print))));

        ActionConditionDocumentUpgrade.upgrade(subWorkflow);

        assertThat(subWorkflow).containsEntry("name", "x");
        assertThat(print).containsEntry("variableName", "v").doesNotContainKey("name");
    }

    @Test
    void rewritesNestedConditionsInsideNot() {
        Document carried = node(CONDITION + "CarriedConditionData").append("itemId", "i");
        Document not = node(CONDITION + "NotConditionData").append("preCondition", carried);

        assertThat(ActionConditionDocumentUpgrade.upgrade(not)).isEqualTo(2);
        assertThat(not.get("_class")).isEqualTo("condition.Not");
        assertThat(carried).containsEntry("_class", "condition.Carried").containsEntry("thingId", "i");
    }

    @Test
    void renamesOldKeysOnANodeThatAlreadyHasItsAlias() {
        Document carried = node("condition.Carried").append("itemId", "i");

        assertThat(ActionConditionDocumentUpgrade.upgrade(carried)).isEqualTo(1);
        assertThat(carried).containsEntry("thingId", "i").doesNotContainKey("itemId");
    }

    @Test
    void isIdempotent() {
        Document carried = node(CONDITION + "CarriedConditionData").append("itemId", "i");
        ActionConditionDocumentUpgrade.upgrade(carried);

        assertThat(ActionConditionDocumentUpgrade.upgrade(carried)).isZero();
    }

    @Test
    void leavesAnUnknownClassAlone() {
        Document gone = node(ACTION + "GoneActionData").append("name", "n");

        assertThat(ActionConditionDocumentUpgrade.upgrade(gone)).isZero();
        assertThat(gone).containsEntry("_class", ACTION + "GoneActionData").containsEntry("name", "n");
    }

    @Test
    void leavesDbRefsAlone() {
        DBRef picture = new DBRef("pictures", "p");
        Document holder = new Document("_id", "h").append("pictureRef", picture)
                .append("actions", List.of(node(ACTION + "QuitActionData")));

        assertThat(ActionConditionDocumentUpgrade.upgrade(holder)).isEqualTo(1);
        assertThat(holder.get("pictureRef")).isSameAs(picture);
    }
}

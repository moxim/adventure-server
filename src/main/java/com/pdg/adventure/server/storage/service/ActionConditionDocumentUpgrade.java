package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.springframework.data.annotation.TypeAlias;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Brings raw action and condition documents to the current stored form: the full class name in {@code _class}
 * becomes the type alias ({@code action.Drop}, {@code condition.Not}), and the reference fields that were renamed
 * get their new keys.
 * <p>
 * Works in place at any depth of a document (documents, lists, map values), because actions and conditions sit
 * wherever a command sits. References ({@code DBRef}) are left alone. Used by the startup migration and by the import
 * of export files of format 1, so both upgrade old documents the same way. Running it again changes nothing.
 */
public final class ActionConditionDocumentUpgrade {
    private static final Logger LOG = LoggerFactory.getLogger(ActionConditionDocumentUpgrade.class);

    private static final String TYPE = "_class";
    private static final String ACTION_PACKAGE = "com.pdg.adventure.model.action.";
    private static final String CONDITION_PACKAGE = "com.pdg.adventure.model.condition.";
    private static final String ACTION_ALIAS = "action.";
    private static final String CONDITION_ALIAS = "condition.";

    private static final Map<String, String> VARIABLE_NAME = Map.of("name", "variableName");
    private static final Map<String, String> TWO_VARIABLE_NAMES = Map.of("firstName", "firstVariableName",
                                                                         "secondName", "secondVariableName");

    /** Old key → new key, per alias. */
    private static final Map<String, Map<String, String>> RENAMED_KEYS = Map.ofEntries(
            Map.entry("condition.Carried", Map.of("itemId", "thingId")),
            Map.entry("action.IncrementVariable", VARIABLE_NAME),
            Map.entry("action.DecrementVariable", VARIABLE_NAME),
            Map.entry("action.DiagnoseVariable", VARIABLE_NAME),
            Map.entry("action.Print", VARIABLE_NAME),
            Map.entry("action.Random", VARIABLE_NAME),
            Map.entry("action.AddVariable", TWO_VARIABLE_NAMES),
            Map.entry("action.SubtractVariable", TWO_VARIABLE_NAMES),
            Map.entry("condition.Same", Map.of("variableNameOne", "firstVariableName",
                                               "variableNameTwo", "secondVariableName")),
            Map.entry("action.SetVariable", Map.of("variableValue", "value")),
            Map.entry("action.Create", Map.of("containerProviderId", "containerId")));

    private ActionConditionDocumentUpgrade() {
    }

    /** Upgrades every action and condition at or below the node; returns how many were changed. */
    public static int upgrade(Object aNode) {
        return switch (aNode) {
            case Map<?, ?> map -> {
                int below = map.values().stream().mapToInt(ActionConditionDocumentUpgrade::upgrade).sum();
                yield map instanceof Document document && upgradeNode(document) ? below + 1 : below;
            }
            case List<?> list -> list.stream().mapToInt(ActionConditionDocumentUpgrade::upgrade).sum();
            case null, default -> 0;
        };
    }

    private static boolean upgradeNode(Document aDocument) {
        if (!(aDocument.get(TYPE) instanceof String type)) {
            return false;
        }
        String alias = aliasOf(type);
        if (alias == null) {
            return false;
        }
        boolean changed = !alias.equals(type);
        aDocument.put(TYPE, alias);
        for (Map.Entry<String, String> rename : RENAMED_KEYS.getOrDefault(alias, Map.of()).entrySet()) {
            if (aDocument.containsKey(rename.getKey()) && !aDocument.containsKey(rename.getValue())) {
                aDocument.put(rename.getValue(), aDocument.remove(rename.getKey()));
                changed = true;
            }
        }
        return changed;
    }

    /**
     * The alias for a stored type: the type itself if it is an alias already, else the {@link TypeAlias} its class
     * declares (which stays when the class is renamed later); null if it is none of ours or its class is gone.
     */
    private static String aliasOf(String aType) {
        if (aType.startsWith(ACTION_ALIAS) || aType.startsWith(CONDITION_ALIAS)) {
            return aType;
        }
        if (!aType.startsWith(ACTION_PACKAGE) && !aType.startsWith(CONDITION_PACKAGE)) {
            return null;
        }
        TypeAlias alias = declaredAlias(aType);
        if (alias == null) {
            LOG.warn("Stored type {} no longer exists or has no alias; left unchanged", aType);
            return null;
        }
        return alias.value();
    }

    private static TypeAlias declaredAlias(String aClassName) {
        try {
            return Class.forName(aClassName, false, ActionConditionDocumentUpgrade.class.getClassLoader())
                        .getAnnotation(TypeAlias.class);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
}

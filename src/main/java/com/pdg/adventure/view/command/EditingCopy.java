package com.pdg.adventure.view.command;

import org.springframework.objenesis.SpringObjenesis;
import org.springframework.util.ReflectionUtils;

import com.pdg.adventure.model.condition.NotConditionData;

/**
 * Copies an action or a condition for an editor to work on, so that the stored command keeps its values until the
 * author saves: Reset and leaving without saving then find it unchanged. The copy keeps the id.
 */
public final class EditingCopy {
    private static final SpringObjenesis OBJENESIS = new SpringObjenesis();

    private EditingCopy() {
    }

    /**
     * Actions and conditions hold only plain values (strings, numbers, booleans, enums), apart from the condition a
     * {@link NotConditionData} negates, which is copied too. Objenesis creates the copy because not every class has a
     * constructor without arguments.
     */
    @SuppressWarnings("unchecked")
    public static <T> T of(T data) {
        if (data == null) {
            return null;
        }
        T copy = (T) OBJENESIS.newInstance(data.getClass());
        ReflectionUtils.shallowCopyFieldState(data, copy);
        if (copy instanceof NotConditionData not) {
            not.setPreCondition(of(not.getPreCondition()));
        }
        return copy;
    }
}

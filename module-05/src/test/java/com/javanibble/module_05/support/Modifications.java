package com.javanibble.module_05.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import javax.naming.NamingException;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

/**
 * Turns {@link ModificationItem}s into short strings such as {@code "REPLACE telephoneNumber [+31 20 555 0199]"},
 * so a test can assert on exactly what would be sent to the server.
 */
public final class Modifications {

    private Modifications() {
    }

    public static List<String> describe(ModificationItem... items) {
        return describe(Arrays.asList(items));
    }

    public static List<String> describe(Collection<ModificationItem> items) {
        List<String> descriptions = new ArrayList<>();
        for (ModificationItem item : items) {
            String operation = switch (item.getModificationOp()) {
                case DirContext.ADD_ATTRIBUTE -> "ADD";
                case DirContext.REPLACE_ATTRIBUTE -> "REPLACE";
                case DirContext.REMOVE_ATTRIBUTE -> "REMOVE";
                default -> "?";
            };
            try {
                List<?> values = Collections.list(item.getAttribute().getAll());
                descriptions.add(operation + " " + item.getAttribute().getID() + " " + values);
            } catch (NamingException e) {
                throw new IllegalStateException(e);
            }
        }
        return descriptions;
    }
}

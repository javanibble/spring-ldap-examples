package com.javanibble.ldif;

import java.util.List;

/**
 * The outcome of {@link LdifImporter#importFrom}: how many records were added, and the DNs of the ones refused.
 */
public record ImportReport(int imported, List<String> rejected) {

    public ImportReport {
        rejected = List.copyOf(rejected);
    }
}

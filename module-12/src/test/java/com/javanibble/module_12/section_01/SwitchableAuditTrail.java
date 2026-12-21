package com.javanibble.module_12.section_01;

import java.util.ArrayList;
import java.util.List;

import com.javanibble.closure.AuditTrail;

/**
 * An {@link AuditTrail} that records closures, or fails on demand to trigger a rollback.
 */
final class SwitchableAuditTrail implements AuditTrail {

    private final List<String> closed = new ArrayList<>();
    private boolean failing;

    void failFromNowOn() {
        failing = true;
    }

    void reset() {
        failing = false;
        closed.clear();
    }

    List<String> closed() {
        return List.copyOf(closed);
    }

    @Override
    public void accountClosed(String username) {
        if (failing) {
            throw new IllegalStateException("Audit system unavailable");
        }
        closed.add(username);
    }
}

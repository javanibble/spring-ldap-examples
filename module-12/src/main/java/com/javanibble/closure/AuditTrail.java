package com.javanibble.closure;

/**
 * The last step of an account closure: telling another system. It is the step that fails in Module 12.1, so the
 * directory changes made before it have to be undone.
 */
public interface AuditTrail {

    void accountClosed(String username);
}

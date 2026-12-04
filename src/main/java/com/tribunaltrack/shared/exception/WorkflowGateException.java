package com.tribunaltrack.shared.exception;

/**
 * A workflow gate or state transition was denied → HTTP 409 (Blueprint §13).
 */
public class WorkflowGateException extends DomainException {

    public WorkflowGateException(String message) {
        super(409, "Workflow Gate Denied", message);
    }
}

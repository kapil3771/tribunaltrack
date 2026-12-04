package com.tribunaltrack.shared.exception;

/**
 * Requested resource does not exist → HTTP 404 (Blueprint §13).
 */
public class ResourceNotFoundException extends TribunalTrackException {

    public ResourceNotFoundException(String message) {
        super(404, "Resource Not Found", message);
    }

    /** Convenience factory: {@code "<Type> <id> not found"}. */
    public static ResourceNotFoundException of(String resourceType, Object id) {
        return new ResourceNotFoundException(resourceType + " " + id + " not found");
    }
}

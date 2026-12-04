package com.tribunaltrack.shared.exception;

/**
 * Root of the application exception hierarchy (Blueprint §13).
 *
 * <p>Each exception declares the HTTP status and RFC 7807 title it maps to. The
 * status is a plain {@code int} (not Spring's {@code HttpStatus}) so exceptions
 * thrown from framework-free {@code domain} code stay dependency-free.
 */
public abstract class TribunalTrackException extends RuntimeException {

    private final int status;
    private final String title;

    protected TribunalTrackException(int status, String title, String message) {
        super(message);
        this.status = status;
        this.title = title;
    }

    protected TribunalTrackException(int status, String title, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.title = title;
    }

    /** HTTP status code this exception maps to. */
    public int status() {
        return status;
    }

    /** Short, human-readable RFC 7807 title. */
    public String title() {
        return title;
    }
}

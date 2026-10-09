package com.tribunaltrack.desktop.api.forms;

/** Raised when user-entered form JSON is empty or not a JSON object. */
public class InvalidFormPayloadException extends Exception {

    public InvalidFormPayloadException(String message) {
        super(message);
    }
}

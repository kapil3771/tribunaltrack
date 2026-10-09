package com.tribunaltrack.desktop.api;

/**
 * Raised when an API call fails, either because the backend returned a non-2xx
 * response (carrying an RFC 7807 problem) or because the request never reached it.
 */
public class ApiException extends Exception {

    private static final long serialVersionUID = 1L;

    private final int statusCode;
    private final ProblemDetail problem;
    private final boolean transportFailure;

    private ApiException(String message, int statusCode, ProblemDetail problem, boolean transportFailure, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.problem = problem;
        this.transportFailure = transportFailure;
    }

    public static ApiException of(int statusCode, ProblemDetail problem) {
        String message = problem != null ? problem.userMessage() : "Request failed with status " + statusCode;
        return new ApiException(message, statusCode, problem, false, null);
    }

    public static ApiException transport(Throwable cause) {
        String message = "Unable to reach the TribunalTrack backend. Verify the server is running.";
        return new ApiException(message, -1, null, true, cause);
    }

    public int statusCode() {
        return statusCode;
    }

    public ProblemDetail problem() {
        return problem;
    }

    public boolean isTransportFailure() {
        return transportFailure;
    }

    public boolean isUnauthorized() {
        return statusCode == 401;
    }

    /** Message suitable for showing directly in the UI. */
    public String userMessage() {
        return getMessage();
    }
}

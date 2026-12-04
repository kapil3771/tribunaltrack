/**
 * Base exception hierarchy (Blueprint §13).
 *
 * <p>Root {@link com.tribunaltrack.shared.exception.TribunalTrackException} carries
 * an HTTP status code as a plain {@code int} so that exceptions thrown from
 * framework-free {@code domain} packages introduce no Spring dependency. Mapping to
 * an HTTP response and RFC 7807 body happens in
 * {@code com.tribunaltrack.shared.web.GlobalExceptionHandler}.
 */
package com.tribunaltrack.shared.exception;

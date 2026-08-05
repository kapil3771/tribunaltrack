/**
 * Shared kernel — cross-context building blocks with no bounded-context ownership.
 *
 * <p>Value objects, base exception hierarchy, {@code Money}, domain-event base,
 * RFC 7807 error handling, and common configuration. Depended upon by every
 * context; depends on none. Domain-facing members (VOs, exceptions, events) are
 * framework-free; persistence/web/config members may use Spring.
 */
package com.tribunaltrack.shared;

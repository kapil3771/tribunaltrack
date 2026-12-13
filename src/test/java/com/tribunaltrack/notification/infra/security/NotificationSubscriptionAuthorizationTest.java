package com.tribunaltrack.notification.infra.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.shared.exception.AuthenticationException;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

/**
 * SUBSCRIBE revalidates CONNECT's token and the same case-read / oversight
 * policy and notification permission the REST layer uses.
 */
class NotificationSubscriptionAuthorizationTest {

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private final InMemoryCaseParticipantRepository participants =
            new InMemoryCaseParticipantRepository();

    private NotificationSubscriptionAuthorizer authorizer;
    private Case ownedCase;

    private static final AuthenticatedPrincipal IO =
            new AuthenticatedPrincipal(1L, "alice", "IO", Set.of("NOTIFICATION_READ"));
    private static final AuthenticatedPrincipal CLERK =
            new AuthenticatedPrincipal(2L, "clerk", "TRIBUNAL_CLERK", Set.of("NOTIFICATION_READ"));
    private static final AuthenticatedPrincipal ADMIN =
            new AuthenticatedPrincipal(3L, "root", "ADMIN", Set.of("NOTIFICATION_READ"));
    private static final AuthenticatedPrincipal INSURER =
            new AuthenticatedPrincipal(9L, "insurer", "INSURANCE_OFFICER", Set.of("NOTIFICATION_READ"));
    private static final AuthenticatedPrincipal SLSA =
            new AuthenticatedPrincipal(9L, "slsa", "SLSA_REP", Set.of("NOTIFICATION_READ"));

    @BeforeEach
    void setUp() {
        authorizer = new NotificationSubscriptionAuthorizer(new CaseAccessService(cases, participants));
        TestPrincipals.authenticate("alice", "IO");
        ownedCase = cases.save(Case.register(
                FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
        TestPrincipals.clear();
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    // ------------------------------------------------------------ case topics

    @Test
    void caseOwnerMaySubscribeToOwnCaseTopic() {
        assertDoesNotThrow(() -> authorizer.authorize(IO, "/topic/case/" + ownedCase.id()));
    }

    @Test
    void oversightRolesMaySubscribeToAnyCaseTopic() {
        assertDoesNotThrow(() -> authorizer.authorize(CLERK, "/topic/case/" + ownedCase.id()));
        assertDoesNotThrow(() -> authorizer.authorize(ADMIN, "/topic/case/" + ownedCase.id()));
    }

    @Test
    void nonOwnerWithoutAssignmentIsDenied() {
        AuthenticatedPrincipal stranger =
                new AuthenticatedPrincipal(7L, "bob", "IO", Set.of("NOTIFICATION_READ"));
        assertThrows(AuthorizationException.class,
                () -> authorizer.authorize(stranger, "/topic/case/" + ownedCase.id()));
    }

    @Test
    void assignedParticipantMaySubscribeToAssignedCase() {
        participants.save(CaseParticipant.assign(
                ownedCase.id(), 9L, ParticipantRole.SLSA, null, 2L, Instant.now()));
        assertDoesNotThrow(() -> authorizer.authorize(SLSA, "/topic/case/" + ownedCase.id()));
    }

    @Test
    void revokedParticipantIsDenied() {
        CaseParticipant link = participants.save(CaseParticipant.assign(
                ownedCase.id(), 9L, ParticipantRole.SLSA, null, 2L, Instant.now()));
        link.revoke(Instant.now());
        participants.save(link);
        assertThrows(AuthorizationException.class,
                () -> authorizer.authorize(SLSA, "/topic/case/" + ownedCase.id()));
    }

    @Test
    void unknownCaseIsDenied() {
        assertThrows(ResourceNotFoundException.class,
                () -> authorizer.authorize(ADMIN, "/topic/case/" + (ownedCase.id() + 1000)));
    }

    @Test
    void malformedCaseDestinationsAreDenied() {
        for (String destination : new String[] {
                "/topic/case/", "/topic/case/abc", "/topic/case/12/extra",
                "/topic/case/0", "/topic/case/-1"}) {
            assertThrows(AuthorizationException.class,
                    () -> authorizer.authorize(ADMIN, destination), destination);
        }
    }

    // --------------------------------------------------------- global topics

    @Test
    void globalTopicsAllowOversightOnly() {
        for (String destination : new String[] {"/topic/awards", "/topic/tribunal-updates"}) {
            assertDoesNotThrow(() -> authorizer.authorize(CLERK, destination), destination);
            assertDoesNotThrow(() -> authorizer.authorize(ADMIN, destination), destination);
            assertThrows(AuthorizationException.class, () -> authorizer.authorize(IO, destination), destination);
            assertThrows(AuthorizationException.class,
                    () -> authorizer.authorize(INSURER, destination), destination);
        }
    }

    // ------------------------------------------------------------- defaults

    @Test
    void unknownDestinationsAreDeniedByDefault() {
        for (String destination : new String[] {
                "/topic/secret", "/topic/case", "/app/foo", "/user/queue/alerts"}) {
            assertThrows(AuthorizationException.class,
                    () -> authorizer.authorize(ADMIN, destination), destination);
        }
        assertThrows(AuthorizationException.class, () -> authorizer.authorize(ADMIN, "  "));
        assertThrows(AuthorizationException.class, () -> authorizer.authorize(ADMIN, null));
    }

    @Test
    void missingPrincipalIsDenied() {
        assertThrows(AuthenticationException.class,
                () -> authorizer.authorize(null, "/topic/case/" + ownedCase.id()));
    }

    @Test
    void notificationPermissionIsRequiredEvenForOversight() {
        var withoutGrant = new AuthenticatedPrincipal(3L, "root", "ADMIN", Set.of());
        for (String destination : new String[] {"/topic/case/" + ownedCase.id(),
                "/topic/awards", "/topic/tribunal-updates"}) {
            assertThrows(AuthorizationException.class, () -> authorizer.authorize(withoutGrant, destination));
        }
    }

    @Test
    void caseAuthorizationRestoresTheCallingSecurityContextAfterSuccessAndDenial() {
        TestPrincipals.authenticate("caller", "ADMIN");
        var previous = org.springframework.security.core.context.SecurityContextHolder.getContext();
        var authentication = previous.getAuthentication();
        authorizer.authorize(IO, "/topic/case/" + ownedCase.id());
        assertThrows(AuthorizationException.class,
                () -> authorizer.authorize(INSURER, "/topic/case/" + ownedCase.id()));
        assertSame(previous, org.springframework.security.core.context.SecurityContextHolder.getContext());
        assertSame(authentication, previous.getAuthentication());
    }

    // ------------------------------------------------------------ interceptor

    @Test
    void connectWithoutBearerTokenIsRejected() {
        StompAuthenticationInterceptor interceptor =
                new StompAuthenticationInterceptor(mock(AccessTokenService.class),
                        authorizer);
        Message<byte[]> connect = message(StompCommand.CONNECT, null, null);
        assertThrows(AuthenticationException.class, () -> interceptor.preSend(connect, null));
    }

    @Test
    void connectBindsVerifiedPrincipalToSession() {
        AccessTokenService tokens = mock(AccessTokenService.class);
        when(tokens.verify("valid")).thenReturn(IO);
        StompAuthenticationInterceptor interceptor = new StompAuthenticationInterceptor(tokens, authorizer);

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        accessor.setSessionId("session");
        accessor.setNativeHeader("Authorization", "Bearer valid");
        interceptor.preSend(MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders()), null);

        assertTrue(accessor.getUser() instanceof StompPrincipal);
        assertEquals("alice", accessor.getUser().getName());
        assertNull(accessor.getFirstNativeHeader("Authorization"));
    }

    @Test
    void subscribeRevalidatesTokenInsteadOfTrustingTheConnectPrincipal() {
        AccessTokenService tokens = mock(AccessTokenService.class);
        when(tokens.verify("valid")).thenReturn(IO);
        var interceptor = new StompAuthenticationInterceptor(tokens, authorizer);
        interceptor.preSend(message(StompCommand.CONNECT, null, "valid"), null);

        var subscribe = message(StompCommand.SUBSCRIBE, "/topic/case/" + ownedCase.id(), null);
        assertDoesNotThrow(() -> interceptor.preSend(subscribe, null));
        when(tokens.verify("valid")).thenReturn(
                new AuthenticatedPrincipal(1L, "alice", "INSURANCE_OFFICER", Set.of("NOTIFICATION_READ")));
        assertThrows(AuthorizationException.class, () -> interceptor.preSend(
                subscribe, null));
        when(tokens.verify("valid")).thenThrow(new AuthenticationException("Account is no longer active"));
        assertThrows(AuthenticationException.class, () -> interceptor.preSend(subscribe, null));
        verify(tokens, times(4)).verify("valid");
    }

    @Test
    void subscribeWithoutAuthenticatedSessionIsRejected() {
        StompAuthenticationInterceptor interceptor =
                new StompAuthenticationInterceptor(mock(AccessTokenService.class), authorizer);
        Message<byte[]> subscribe = message(StompCommand.SUBSCRIBE, "/topic/case/1", null);
        assertThrows(AuthenticationException.class, () -> interceptor.preSend(subscribe, null));
    }

    @Test
    void aPrincipalWithoutValidatedConnectCannotGrantSubscriptionAccess() {
        var interceptor = new StompAuthenticationInterceptor(mock(AccessTokenService.class), authorizer);
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setSessionId("session");
        accessor.setDestination("/topic/case/" + ownedCase.id());
        accessor.setUser(new StompPrincipal(ADMIN));
        assertThrows(AuthenticationException.class, () -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders()), null));
    }

    @Test
    void duplicateConnectCannotReplaceTheSessionIdentity() {
        AccessTokenService tokens = mock(AccessTokenService.class);
        when(tokens.verify("valid")).thenReturn(IO);
        when(tokens.verify("other")).thenReturn(ADMIN);
        var interceptor = new StompAuthenticationInterceptor(tokens, authorizer);
        interceptor.preSend(message(StompCommand.CONNECT, null, "valid"), null);
        assertThrows(AuthenticationException.class,
                () -> interceptor.preSend(message(StompCommand.CONNECT, null, "other"), null));
        assertEquals(IO, interceptor.revalidateSession("session"));
    }

    private static Message<byte[]> message(StompCommand command, String destination, String token) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setLeaveMutable(true);
        accessor.setSessionId("session");
        if (destination != null) {
            accessor.setDestination(destination);
        }
        if (token != null) {
            accessor.setNativeHeader("Authorization", "Bearer " + token);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}

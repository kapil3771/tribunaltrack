package com.tribunaltrack.notification.infra.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseStakeholderRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryPersonRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.identity.infra.security.JwtAccessTokenService;
import com.tribunaltrack.identity.infra.security.JwtProperties;
import com.tribunaltrack.identity.infra.security.RsaKeyProvider;
import com.tribunaltrack.shared.exception.AuthenticationException;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ExecutorSubscribableChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/** Real simple-broker fan-out and queued outbound handling, using signed test JWTs. */
class NotificationDeliveryAuthorizationTest {

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private final InMemoryCaseParticipantRepository participants = new InMemoryCaseParticipantRepository();
    private final InMemoryPersonRepository persons = new InMemoryPersonRepository();
    private final InMemoryCaseStakeholderRepository stakeholders = new InMemoryCaseStakeholderRepository();
    private final UserRepository users = mock(UserRepository.class);
    private final ArrayDeque<Runnable> queued = new ArrayDeque<>();
    private final List<Message<?>> delivered = new ArrayList<>();
    private final ExecutorSubscribableChannel inbound = new ExecutorSubscribableChannel();
    private final ExecutorSubscribableChannel outbound = new ExecutorSubscribableChannel(queued::addLast);
    private final ExecutorSubscribableChannel brokerChannel = new ExecutorSubscribableChannel();
    private final SimpleBrokerMessageHandler broker =
            new SimpleBrokerMessageHandler(inbound, outbound, brokerChannel, List.of("/topic"));

    private JwtAccessTokenService tokens;
    private StompAuthenticationInterceptor sessions;
    private User recipient;
    private Case caseOne;
    private Case caseTwo;
    private CaseParticipant assignment;

    @BeforeEach
    void setUp() {
        var properties = new JwtProperties("tribunaltrack", Duration.ofMinutes(15), Duration.ofDays(7),
                "classpath:keys/test-private.pem", "classpath:keys/test-public.pem");
        tokens = new JwtAccessTokenService(new RsaKeyProvider(properties, new DefaultResourceLoader()),
                properties, users);
        var authorizer = new NotificationSubscriptionAuthorizer(
                new CaseAccessService(cases, participants, persons, stakeholders));
        sessions = new StompAuthenticationInterceptor(tokens, authorizer);
        inbound.addInterceptor(sessions);
        outbound.addInterceptor(new NotificationDeliveryAuthorizationInterceptor(sessions, authorizer));
        outbound.subscribe(delivered::add);
        broker.start();
        TestPrincipals.authenticate("alice", "IO");
        caseOne = newCase("ONE");
        caseTwo = newCase("TWO");
        TestPrincipals.clear();
        recipient = user(9L, "slsa", "SLSA_REP");
        assignment = participants.save(CaseParticipant.assign(
                caseOne.id(), recipient.id(), ParticipantRole.SLSA, null, 1L, Instant.now()));
    }

    @AfterEach
    void tearDown() {
        broker.stop();
        TestPrincipals.clear();
    }

    @Test
    void legitimateCaseAndGlobalNotificationsReachTheCorrectSessions() {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        connectAndSubscribe("clerk", user(2L, "clerk", "TRIBUNAL_CLERK"), "/topic/awards");
        publish(topic(caseOne));
        publish(topic(caseTwo));
        publish("/topic/awards");
        drain();
        assertThat(delivered).hasSize(2);
        assertThat(delivered).extracting(m -> SimpMessageHeaderAccessor.getSessionId(m.getHeaders()))
                .containsExactly("recipient", "clerk");
        // Broker fan-out does not include a recipient principal; session lookup is essential.
        assertThat(SimpMessageHeaderAccessor.getUser(delivered.get(0).getHeaders())).isNull();
    }

    @Test
    void participantCannotSubscribeAcrossCasesOrUseTheGlobalTopics() {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        for (String destination : new String[] {topic(caseTwo), "/topic/awards", "/topic/tribunal-updates"}) {
            assertThatThrownBy(() -> inbound.send(frame(StompCommand.SUBSCRIBE, "recipient", destination, null)))
                    .hasRootCauseInstanceOf(AuthorizationException.class);
        }
        publish(topic(caseOne));
        publish(topic(caseTwo));
        drain();
        assertThat(delivered).hasSize(1);
    }

    @Test
    void queuedCaseUpdatesAreSuppressedAfterAssignmentRevocationWhileOtherDeliveryContinues() {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        connectAndSubscribe("clerk", user(2L, "clerk", "TRIBUNAL_CLERK"), topic(caseOne));
        publish(topic(caseOne)); // Both deliveries are now waiting in the outbound executor.
        assignment.revoke(Instant.now());
        participants.save(assignment);
        participants.save(CaseParticipant.assign(
                caseTwo.id(), recipient.id(), ParticipantRole.SLSA, null, 1L, Instant.now()));
        inbound.send(frame(StompCommand.SUBSCRIBE, "recipient", topic(caseTwo), null));
        publish(topic(caseTwo));
        drain();
        assertThat(delivered).hasSize(2);
        assertThat(delivered).filteredOn(m -> "recipient".equals(
                SimpMessageHeaderAccessor.getSessionId(m.getHeaders())))
                .extracting(m -> SimpMessageHeaderAccessor.getDestination(m.getHeaders()))
                .containsExactly(topic(caseTwo));
    }

    @Test
    void roleChangeWithReadPermissionStillHeldRevokesTheExistingCaseSubscription() {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        publish(topic(caseOne));
        recipient.assignRole(role("INSURANCE_OFFICER"));
        drain();
        assertThat(delivered).isEmpty();
        assertThatThrownBy(() -> inbound.send(frame(StompCommand.SUBSCRIBE, "recipient", topic(caseOne), null)))
                .hasRootCauseInstanceOf(AuthorizationException.class);
    }

    @Test
    void removingOversightRoleRevokesBothGlobalSubscriptions() {
        User clerk = user(2L, "clerk", "TRIBUNAL_CLERK");
        connectAndSubscribe("clerk", clerk, "/topic/awards");
        inbound.send(frame(StompCommand.SUBSCRIBE, "clerk", "/topic/tribunal-updates", null));
        publish("/topic/awards");
        publish("/topic/tribunal-updates");
        clerk.assignRole(role("SLSA_REP"));
        drain();
        assertThat(delivered).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void disabledOrPermanentlyLockedAccountCannotReceiveOrSubscribe(boolean lock) {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        publish(topic(caseOne));
        if (lock) recipient.lock(); else recipient.disable();
        drain();
        assertThat(delivered).isEmpty();
        assertThatThrownBy(() -> inbound.send(frame(StompCommand.SUBSCRIBE, "recipient", topic(caseOne), null)))
                .hasRootCauseInstanceOf(AuthenticationException.class);
    }

    @Test
    void removingNotificationPermissionSuppressesDataAndPreservesHeartbeatFrames() {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        publish(topic(caseOne));
        recipient.role().revoke(PermissionCode.of("NOTIFICATION_READ"));
        var heartbeat = SimpMessageHeaderAccessor.create(SimpMessageType.HEARTBEAT);
        heartbeat.setSessionId("recipient");
        outbound.send(MessageBuilder.createMessage(new byte[] {'\n'}, heartbeat.getMessageHeaders()));
        drain();
        assertThat(delivered).hasSize(1);
        assertThat(SimpMessageHeaderAccessor.getMessageType(delivered.get(0).getHeaders()))
                .isEqualTo(SimpMessageType.HEARTBEAT);
        assertThatThrownBy(() -> inbound.send(frame(StompCommand.SUBSCRIBE, "recipient", topic(caseOne), null)))
                .hasRootCauseInstanceOf(AuthorizationException.class);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void explicitAndTransportDisconnectDiscardSessionTokensAndQueuedData(boolean transport) {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        publish(topic(caseOne));
        var disconnect = frame(StompCommand.DISCONNECT, "recipient", null, null);
        if (transport) {
            var event = new SessionDisconnectEvent(this, disconnect, "recipient", CloseStatus.NORMAL);
            sessions.onDisconnect(event);
            sessions.onDisconnect(event); // Duplicate transport events must be harmless.
        } else {
            inbound.send(disconnect);
        }
        drain();
        assertThat(delivered).noneMatch(m ->
                SimpMessageHeaderAccessor.getMessageType(m.getHeaders()) == SimpMessageType.MESSAGE);
        assertThatThrownBy(() -> sessions.revalidateSession("recipient"))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void accountLookupFailureFailsClosedForQueuedDelivery() {
        connectAndSubscribe("recipient", recipient, topic(caseOne));
        publish(topic(caseOne));
        when(users.findById(recipient.id())).thenThrow(new IllegalStateException("Test lookup unavailable"));
        drain();
        assertThat(delivered).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void liveStakeholderVerificationOrRoleRemovalRevokesOwnerNotifications(boolean removeRole) {
        User owner = user(11L, "owner", "OWNER");
        Person person = persons.save(Person.record(caseOne.id(), PersonName.of("Test Owner"),
                null, null, null, null));
        person.verify(1L, Instant.now());
        persons.save(person);
        stakeholders.save(CaseStakeholder.of(caseOne.id(), person.id(), StakeholderRole.OWNER));
        participants.save(CaseParticipant.assign(caseOne.id(), owner.id(), ParticipantRole.OWNER, null,
                person.id(), VerificationStatus.VERIFIED, 1L, Instant.now()));
        connectAndSubscribe("owner", owner, topic(caseOne));
        publish(topic(caseOne));
        if (removeRole) {
            stakeholders.delete(caseOne.id(), person.id(), StakeholderRole.OWNER);
        } else {
            person.updateDetails(PersonName.of("Changed Owner"), null, null, null, null);
            persons.save(person);
        }
        drain();
        assertThat(delivered).isEmpty();
    }

    private Case newCase(String fir) {
        return cases.save(Case.register(FirIdentifier.of(fir, LocalDate.now(), "Test PS", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
    }

    private User user(long id, String name, String role) {
        User user = User.rehydrate(id, Username.of(name), HashedPassword.ofHash("$2a$test"),
                name, null, role(role), true, false, null);
        when(users.findById(id)).thenAnswer(call -> Optional.of(user));
        return user;
    }

    private Role role(String name) {
        return Role.rehydrate(1L, RoleName.of(name), name, Set.of(
                Permission.rehydrate(1L, PermissionCode.of("NOTIFICATION_READ"), "Read notifications")));
    }

    private void connectAndSubscribe(String session, User user, String destination) {
        inbound.send(frame(StompCommand.CONNECT, session, null, tokens.issue(user).value()));
        inbound.send(frame(StompCommand.SUBSCRIBE, session, destination, null));
        drain();
        assertThat(delivered).anyMatch(m ->
                SimpMessageHeaderAccessor.getMessageType(m.getHeaders()) == SimpMessageType.CONNECT_ACK);
        delivered.clear();
    }

    private Message<byte[]> frame(StompCommand command, String session, String destination, String token) {
        var headers = StompHeaderAccessor.create(command);
        headers.setSessionId(session);
        headers.setSubscriptionId(destination);
        headers.setDestination(destination);
        if (token != null) headers.setNativeHeader("Authorization", "Bearer " + token);
        headers.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    }

    private String topic(Case caseEntity) {
        return "/topic/case/" + caseEntity.id();
    }

    private void publish(String destination) {
        new SimpMessagingTemplate(brokerChannel).convertAndSend(destination, new byte[] {1});
    }

    private void drain() {
        while (!queued.isEmpty()) queued.removeFirst().run();
    }
}

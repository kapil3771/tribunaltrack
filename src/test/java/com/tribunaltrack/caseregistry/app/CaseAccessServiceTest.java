package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Record-scoped access-decision tests for {@link CaseAccessService} (TT-CRIT-002). */
class CaseAccessServiceTest {

    private InMemoryCaseRepository caseRepository;
    private CaseAccessService accessService;
    private Case aliceCase;

    @BeforeEach
    void setUp() {
        caseRepository = new InMemoryCaseRepository();
        accessService = new CaseAccessService(caseRepository);
        TestPrincipals.authenticate("alice", "IO");
        aliceCase = caseRepository.save(Case.register(
                FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void ownerCanAccessOwnCase() {
        TestPrincipals.authenticate("alice", "IO");
        assertEquals(aliceCase.id(), accessService.requireCase(aliceCase.id()).id());
    }

    @Test
    void nonOwnerCannotAccessAnotherCase() {
        TestPrincipals.authenticate("bob", "IO");
        assertThrows(AuthorizationException.class, () -> accessService.requireCase(aliceCase.id()));
    }

    @Test
    void oversightRoleCanAccessAnyCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(aliceCase.id(), accessService.requireCase(aliceCase.id()).id());

        TestPrincipals.authenticate("root", "ADMIN");
        assertEquals(aliceCase.id(), accessService.requireCase(aliceCase.id()).id());
    }

    @Test
    void unauthenticatedIsDenied() {
        TestPrincipals.clear();
        assertThrows(AuthorizationException.class, () -> accessService.requireCase(aliceCase.id()));
    }

    @Test
    void missingCaseIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> accessService.requireCase(999L));
    }

    @Test
    void unownedCaseIsNotPubliclyAccessible() {
        TestPrincipals.clear();
        Case unowned = caseRepository.save(Case.register(
                FirIdentifier.of("U/2024", LocalDate.now(), "PS-U", null),
                LocalDate.now(), null, null, null));

        TestPrincipals.authenticate("bob", "IO");
        assertThrows(AuthorizationException.class, () -> accessService.requireCase(unowned.id()));
    }

    @Test
    void listFiltersToOwnedCasesForNonOversightPrincipal() {
        TestPrincipals.authenticate("bob", "IO");
        caseRepository.save(Case.register(
                FirIdentifier.of("B/2024", LocalDate.now(), "PS-B", null),
                LocalDate.now(), null, null, null));

        TestPrincipals.authenticate("alice", "IO");
        List<Case> visible = accessService.filterAccessible(caseRepository.findAll());
        assertEquals(List.of(aliceCase.id()), visible.stream().map(Case::id).toList());

        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(2, accessService.filterAccessible(caseRepository.findAll()).size());
    }

    @Test
    void childInForeignCaseIsHidden() {
        assertThrows(ResourceNotFoundException.class,
                () -> accessService.requireChildInCase(1L, 2L, "Vehicle", 7L));
        assertDoesNotThrow(() -> accessService.requireChildInCase(1L, 1L, "Vehicle", 7L));
    }
}

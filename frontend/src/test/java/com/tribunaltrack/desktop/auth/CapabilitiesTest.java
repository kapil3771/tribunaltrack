package com.tribunaltrack.desktop.auth;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Centralized capability mapping. Authority sets mirror the backend RBAC grants
 * (V2/V3/V4/V5/V6/V7/V8/V11/V12/V16/V20/V21/V24). Roles are labels only: capabilities are
 * derived exclusively from authorities, so a role name alone never grants access.
 */
class CapabilitiesTest {
    @Test void awardFinalizationRequiresBothCurrentTribunalRoleAndPermission() {
        assertTrue(Capabilities.of(user("TRIBUNAL_CLERK", Set.of("AWARD_FINALIZE"))).canFinalizeAward());
        assertFalse(Capabilities.of(user("ADMIN", Set.of("AWARD_FINALIZE"))).canFinalizeAward());
        assertFalse(Capabilities.of(user("TRIBUNAL_CLERK", Set.of())).canFinalizeAward());
        assertFalse(Capabilities.none().canFinalizeAward());
    }

    /** TRIBUNAL_CLERK — the Presiding Officer: transition, deadline admin, extension decide. */
    private static final Set<String> CLERK = Set.of(
            "CASE_READ", "CASE_UPDATE", "STAKEHOLDER_READ", "VEHICLE_READ", "INSURANCE_READ",
            "INVESTIGATION_READ", "WORKFLOW_READ", "WORKFLOW_TRANSITION", "DEADLINE_READ",
            "DEADLINE_ADMIN", "EXTENSION_READ", "EXTENSION_DECIDE", "DOCUMENT_READ", "DOCUMENT_UPLOAD",
            "DOCUMENT_VERSION_UPLOAD", "FORM_READ", "FORM_SUBMIT", "FORM_PDF_READ",
            "FORM_COPY_READ", "FORM_COPY_MANAGE", "PARTICIPANT_ASSIGN", "STAKEHOLDER_VERIFY",
            "COMPENSATION_READ", "AWARD_READ");

    /** IO — Investigating Officer: extension request, investigation writes, no extension decide. */
    private static final Set<String> IO = Set.of(
            "CASE_READ", "CASE_CREATE", "CASE_UPDATE", "STAKEHOLDER_READ", "STAKEHOLDER_CREATE",
            "STAKEHOLDER_UPDATE", "STAKEHOLDER_DELETE", "VEHICLE_READ", "VEHICLE_CREATE",
            "VEHICLE_UPDATE", "INSURANCE_READ", "INSURANCE_CREATE", "INSURANCE_UPDATE",
            "INVESTIGATION_READ", "INVESTIGATION_WRITE", "INVESTIGATION_VERIFY", "WORKFLOW_READ",
            "DEADLINE_READ", "EXTENSION_READ", "EXTENSION_REQUEST", "DOCUMENT_READ", "DOCUMENT_UPLOAD",
            "DOCUMENT_VERSION_UPLOAD", "FORM_READ", "FORM_SUBMIT", "FORM_PDF_READ",
            "FORM_COPY_READ", "FORM_COPY_MANAGE", "COMPENSATION_READ", "AWARD_READ",
            "PARTICIPANT_ASSIGN", "STAKEHOLDER_VERIFY");

    private static AuthenticatedUser user(String role, Set<String> authorities) {
        return new AuthenticatedUser(1L, "user", role, authorities);
    }

    @Test
    void clerkCanDecideExtensionsButNotRequestThem() {
        Capabilities clerk = Capabilities.of(user("TRIBUNAL_CLERK", CLERK));

        assertTrue(clerk.canDecideExtension(), "clerk holds EXTENSION_DECIDE");
        assertTrue(clerk.canReadExtensions());
        assertFalse(clerk.canRequestExtension(), "clerk does not hold EXTENSION_REQUEST");
    }

    @Test
    void ioCanRequestExtensionsButNotDecideThem() {
        Capabilities io = Capabilities.of(user("IO", IO));

        assertTrue(io.canRequestExtension(), "IO holds EXTENSION_REQUEST");
        assertTrue(io.canReadExtensions());
        assertFalse(io.canDecideExtension(), "IO does not hold EXTENSION_DECIDE");
    }

    @Test
    void clerkPresidingOfficerWorkflowCapabilities() {
        Capabilities clerk = Capabilities.of(user("TRIBUNAL_CLERK", CLERK));

        assertTrue(clerk.canTransitionWorkflow());
        assertTrue(clerk.canAdministerDeadlines());
        assertTrue(clerk.canReadWorkflow());
        assertTrue(clerk.canReadDeadlines());
        assertFalse(clerk.canWriteInvestigation(), "registry oversight is read-only on investigation");
    }

    @Test
    void adminReflectsItsActualAuthorities() {
        Capabilities admin = Capabilities.of(user("ADMIN", Set.of(
                "CASE_READ", "CASE_CREATE", "WORKFLOW_READ", "WORKFLOW_TRANSITION", "DEADLINE_ADMIN",
                "EXTENSION_READ", "EXTENSION_REQUEST", "EXTENSION_DECIDE", "USER_READ", "ROLE_READ")));

        assertTrue(admin.canCreateCase());
        assertTrue(admin.canTransitionWorkflow());
        assertTrue(admin.canRequestExtension());
        assertTrue(admin.canDecideExtension());
        assertTrue(admin.canViewAdministration());
    }

    @Test
    void missingOrEmptyAuthoritiesDefaultToNoWriteAccess() {
        for (Capabilities caps : new Capabilities[] {
                Capabilities.none(),
                Capabilities.of(user("ADMIN", Set.of())),
                Capabilities.of(null),
                Capabilities.from(Optional.<Session>empty())}) {
            assertFalse(caps.canCreateCase());
            assertFalse(caps.canTransitionWorkflow());
            assertFalse(caps.canAdministerDeadlines());
            assertFalse(caps.canRequestExtension());
            assertFalse(caps.canDecideExtension());
            assertFalse(caps.canUploadDocuments());
            assertFalse(caps.canUploadDocumentVersions());
            assertFalse(caps.canSubmitForms());
            assertFalse(caps.canReadCase());
            assertFalse(caps.canReadWorkflow());
        }
    }

    @Test
    void roleNameAloneNeverGrantsAccess() {
        Capabilities impostor = Capabilities.of(user("ADMIN", Set.of()));

        assertFalse(impostor.canCreateCase());
        assertFalse(impostor.canTransitionWorkflow());
        assertFalse(impostor.canViewAdministration());
    }

    @Test
    void unknownAuthorityHasNoEffect() {
        Capabilities caps = Capabilities.of(user("IO", Set.of("SOME_UNKNOWN_AUTHORITY")));

        assertFalse(caps.has("SOME_UNKNOWN_AUTHORITY") && caps.canCreateCase());
        assertFalse(caps.canCreateCase());
        assertFalse(caps.canTransitionWorkflow());
        assertTrue(caps.has(null) == false);
    }

    @Test
    void readOnlyRolesRetainReadAccessWhereAuthorized() {
        Set<String> insurer = Set.of("CASE_READ", "STAKEHOLDER_READ", "VEHICLE_READ", "INSURANCE_READ",
                "INVESTIGATION_READ", "DOCUMENT_READ", "FORM_READ", "COMPENSATION_READ", "AWARD_READ");
        Capabilities caps = Capabilities.of(user("INSURANCE_OFFICER", insurer));

        assertTrue(caps.canReadCase());
        assertTrue(caps.canReadInvestigation());
        assertTrue(caps.canReadDocuments());
        assertTrue(caps.canReadForms());
        assertTrue(caps.canReadCompensationOrAwards());
        assertFalse(caps.canCreateCase());
        assertFalse(caps.canWriteInvestigation());
        assertFalse(caps.canUploadDocuments());
        assertFalse(caps.canSubmitForms());
    }

    @Test
    void navigationVisibilityFollowsAuthorities() {
        Capabilities clerk = Capabilities.of(user("TRIBUNAL_CLERK", CLERK));
        Capabilities io = Capabilities.of(user("IO", IO));
        Capabilities admin = Capabilities.of(user("ADMIN", Set.of("USER_READ")));

        assertTrue(clerk.canViewCaseRegistry());
        assertTrue(clerk.canViewWorkflow());
        assertTrue(clerk.canViewCompensation());
        assertFalse(clerk.canViewAdministration(), "clerk has no identity-management authority");

        assertTrue(io.canViewWorkflow());
        assertTrue(io.canViewCompensation());

        assertTrue(admin.canViewAdministration());
        assertFalse(admin.canViewCaseRegistry(), "no CASE_READ");
    }

    @Test
    void caseSectionHintsRespectExistingStaffAndPolicyRestrictions() {
        Set<String> reads = Set.of("CASE_READ", "INVESTIGATION_READ", "INSURANCE_READ");
        for (String role : Set.of("OWNER", "CLAIMANT", "SLSA_REP", "UNKNOWN")) {
            Capabilities participant = Capabilities.of(user(role, reads));
            assertFalse(participant.canReadCaseInvestigation());
            assertFalse(participant.canReadCaseInsurance());
        }
        Capabilities insurer = Capabilities.of(user("INSURANCE_OFFICER", reads));
        assertTrue(insurer.canReadCaseInsurance());
        assertFalse(insurer.canReadCaseInvestigation());
        for (String role : Set.of("IO", "TRIBUNAL_CLERK", "ADMIN")) {
            Capabilities staff = Capabilities.of(user(role, reads));
            assertTrue(staff.canReadCaseInvestigation());
            assertTrue(staff.canReadCaseInsurance());
            assertFalse(Capabilities.of(user(role, Set.of())).canReadCaseInvestigation());
            assertFalse(Capabilities.of(user(role, Set.of())).canReadCaseInsurance());
        }
        assertFalse(Capabilities.none().canReadCaseInvestigation());
        assertFalse(Capabilities.none().canReadCaseInsurance());
    }

    @Test
    void presidingOfficerIsLabelledFromRoleWithoutChangingAuthorities() {
        Capabilities clerk = Capabilities.of(user("TRIBUNAL_CLERK", CLERK));

        assertTrue(clerk.isPresidingOfficer());
        assertEquals("Presiding Officer (Tribunal Clerk)", Capabilities.displayRole("TRIBUNAL_CLERK"));
        assertEquals("Investigating Officer", Capabilities.displayRole("IO"));
        assertEquals("Insurance Officer", Capabilities.displayRole("INSURANCE_OFFICER"));
        assertEquals("SLSA Representative", Capabilities.displayRole("SLSA_REP"));
        assertEquals("Vehicle Owner / Insured", Capabilities.displayRole("OWNER"));
        assertEquals("Victim / Claimant", Capabilities.displayRole("CLAIMANT"));
        assertEquals("", Capabilities.displayRole(null));
        assertFalse(Capabilities.of(user("IO", IO)).isPresidingOfficer());
    }

    @Test
    void formCopyCapabilitiesFollowAuthoritiesOnly() {
        Capabilities manager = Capabilities.of(user("TRIBUNAL_CLERK",
                Set.of("FORM_READ", "FORM_COPY_READ", "FORM_COPY_MANAGE")));
        assertTrue(manager.canReadFormCopies());
        assertTrue(manager.canManageFormCopies());

        Capabilities recipient = Capabilities.of(user("OWNER",
                Set.of("FORM_READ", "FORM_COPY_READ")));
        assertTrue(recipient.canReadFormCopies());
        assertFalse(recipient.canManageFormCopies(), "a recipient may not route copies");
    }

    @Test
    void missingCopyAuthorityDefaultsToNoAccess() {
        Capabilities caps = Capabilities.of(user("IO", Set.of("FORM_READ")));
        assertFalse(caps.canReadFormCopies());
        assertFalse(caps.canManageFormCopies());

        Capabilities anonymous = Capabilities.none();
        assertFalse(anonymous.canReadFormCopies());
        assertFalse(anonymous.canManageFormCopies());
    }

    @Test
    void clerkAndIoCanAssignParticipantsWithThePersistedGrants() {
        assertTrue(Capabilities.of(user("TRIBUNAL_CLERK", CLERK)).canAssignParticipants());
        assertTrue(Capabilities.of(user("IO", IO)).canAssignParticipants());
        assertFalse(Capabilities.none().canAssignParticipants());
    }

    @Test
    void verificationIsAnExplicitCapabilityForIoAndOversight() {
        Capabilities io = Capabilities.of(user("IO", IO));
        assertTrue(io.canCreateStakeholders(), "IO records owner/claimant details");
        assertTrue(io.canUpdateStakeholders());
        assertTrue(io.canVerifyStakeholders(), "V31 grants the separate verification action");

        Capabilities clerk = Capabilities.of(user("TRIBUNAL_CLERK", CLERK));
        assertTrue(clerk.canVerifyStakeholders(), "registry oversight verifies identity");
        assertFalse(clerk.canCreateStakeholders(), "clerk does not hold STAKEHOLDER_CREATE");

        assertFalse(Capabilities.none().canCreateStakeholders());
        assertFalse(Capabilities.none().canVerifyStakeholders());
        assertFalse(Capabilities.of(user("ADMIN", Set.of())).canVerifyStakeholders(),
                "a role name alone never grants verification");
    }

    @Test
    void receivedCopiesViewRequiresCopyRead() {
        assertTrue(Capabilities.of(user("OWNER", Set.of("FORM_COPY_READ"))).canViewReceivedCopies());
        assertTrue(Capabilities.of(user("CLAIMANT", Set.of("FORM_COPY_READ"))).canViewReceivedCopies());
        assertFalse(Capabilities.of(user("OWNER", Set.of("FORM_READ"))).canViewReceivedCopies());
        assertFalse(Capabilities.none().canViewReceivedCopies());
    }
}

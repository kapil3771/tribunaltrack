package com.tribunaltrack.desktop.auth;

import java.util.Optional;
import java.util.Set;

/**
 * Central authorization facade for the desktop client, derived solely from the authenticated
 * identity's authorities (the {@code perms} claim mirrored by {@link AuthenticatedUser}). Every
 * check requires an explicit backend authority code. Case section hints also reflect role
 * restrictions enforced by the existing services; a role name alone never grants access.
 *
 * <p>These checks are usability controls (what to show or enable), not security boundaries: the
 * backend remains authoritative and re-validates every request. A missing, unknown or
 * unauthenticated permission therefore defaults to no access; in particular every write capability
 * is false for anonymous sessions or empty authority sets.
 */
public final class Capabilities {

    // ---- Authority identifiers (mirror the backend permission codes) ----
    public static final String CASE_READ = "CASE_READ";
    public static final String CASE_CREATE = "CASE_CREATE";
    public static final String CASE_UPDATE = "CASE_UPDATE";
    public static final String STAKEHOLDER_READ = "STAKEHOLDER_READ";
    public static final String STAKEHOLDER_CREATE = "STAKEHOLDER_CREATE";
    public static final String STAKEHOLDER_UPDATE = "STAKEHOLDER_UPDATE";
    public static final String STAKEHOLDER_VERIFY = "STAKEHOLDER_VERIFY";
    public static final String VEHICLE_READ = "VEHICLE_READ";
    public static final String VEHICLE_CREATE = "VEHICLE_CREATE";
    public static final String VEHICLE_UPDATE = "VEHICLE_UPDATE";
    public static final String INSURANCE_READ = "INSURANCE_READ";
    public static final String INSURANCE_CREATE = "INSURANCE_CREATE";
    public static final String INSURANCE_UPDATE = "INSURANCE_UPDATE";
    public static final String INVESTIGATION_READ = "INVESTIGATION_READ";
    public static final String INVESTIGATION_WRITE = "INVESTIGATION_WRITE";
    public static final String DOCUMENT_READ = "DOCUMENT_READ";
    public static final String DOCUMENT_UPLOAD = "DOCUMENT_UPLOAD";
    public static final String DOCUMENT_VERSION_UPLOAD = "DOCUMENT_VERSION_UPLOAD";
    public static final String FORM_READ = "FORM_READ";
    public static final String FORM_SUBMIT = "FORM_SUBMIT";
    public static final String FORM_PDF_READ = "FORM_PDF_READ";
    public static final String FORM_COPY_READ = "FORM_COPY_READ";
    public static final String FORM_COPY_MANAGE = "FORM_COPY_MANAGE";
    public static final String PARTICIPANT_ASSIGN = "PARTICIPANT_ASSIGN";
    public static final String WORKFLOW_READ = "WORKFLOW_READ";
    public static final String WORKFLOW_TRANSITION = "WORKFLOW_TRANSITION";
    public static final String DEADLINE_READ = "DEADLINE_READ";
    public static final String DEADLINE_ADMIN = "DEADLINE_ADMIN";
    public static final String EXTENSION_READ = "EXTENSION_READ";
    public static final String EXTENSION_REQUEST = "EXTENSION_REQUEST";
    public static final String EXTENSION_DECIDE = "EXTENSION_DECIDE";
    public static final String COMPENSATION_READ = "COMPENSATION_READ";
    public static final String AWARD_READ = "AWARD_READ";
    public static final String USER_READ = "USER_READ";
    public static final String ROLE_READ = "ROLE_READ";
    public static final String REFERENCE_READ = "REFERENCE_READ";

    private static final Capabilities NONE = new Capabilities(Set.of(), null);

    private final Set<String> authorities;
    private final String role;

    private Capabilities(Set<String> authorities, String role) {
        this.authorities = authorities == null ? Set.of() : Set.copyOf(authorities);
        this.role = role;
    }

    /** Capabilities for an unauthenticated or unknown principal: nothing is permitted. */
    public static Capabilities none() {
        return NONE;
    }

    public static Capabilities of(AuthenticatedUser user) {
        return user == null ? NONE : new Capabilities(user.permissions(), user.role());
    }

    public static Capabilities from(Optional<Session> session) {
        return session == null ? NONE : session.map(s -> of(s.user())).orElse(NONE);
    }

    public static Capabilities from(AuthService authService) {
        return authService == null ? NONE : from(authService.currentSession());
    }

    /** Whether the principal holds the given backend authority. */
    public boolean has(String authority) {
        return authority != null && authorities.contains(authority);
    }

    private boolean hasAny(String... codes) {
        for (String code : codes) {
            if (has(code)) {
                return true;
            }
        }
        return false;
    }

    // ---- Case Registry ----
    public boolean canReadCase() {
        return has(CASE_READ);
    }

    public boolean canCreateCase() {
        return has(CASE_CREATE);
    }

    // ---- Case detail sub-sections (reads) ----
    public boolean canReadParticipants() {
        return has(STAKEHOLDER_READ);
    }

    /** Whether the principal may record owner/claimant stakeholder details (IO/admin). */
    public boolean canCreateStakeholders() {
        return has(STAKEHOLDER_CREATE);
    }

    /** Whether the principal may amend pre-registered stakeholder details. */
    public boolean canUpdateStakeholders() {
        return has(STAKEHOLDER_UPDATE);
    }

    /** Separate identity/relationship verification by authorized investigating or oversight staff. */
    public boolean canVerifyStakeholders() {
        return has(STAKEHOLDER_VERIFY);
    }

    public boolean canReadVehicles() {
        return has(VEHICLE_READ);
    }

    public boolean canCreateVehicles() { return has(VEHICLE_CREATE); }
    public boolean canUpdateVehicles() { return has(VEHICLE_UPDATE); }
    public boolean canReadInsurance() { return has(INSURANCE_READ); }
    public boolean canCreateInsurance() { return has(INSURANCE_CREATE); }
    public boolean canUpdateInsurance() { return has(INSURANCE_UPDATE); }
    public boolean canReadHearings() { return has("HEARING_READ"); }
    public boolean canManageHearings() { return has("HEARING_MANAGE"); }
    public boolean canReadOrders() { return has("ORDER_READ"); }
    public boolean canManageOrders() { return has("ORDER_MANAGE"); }

    public boolean canReadInvestigation() {
        return has(INVESTIGATION_READ);
    }

    /** Investigation services admit the case's IO and oversight staff, not participant assignments. */
    public boolean canReadCaseInvestigation() {
        return canReadInvestigation() && hasCaseStaffRole();
    }

    /** Policy services admit case staff or policy-assigned insurers. The server checks the actual assignment. */
    public boolean canReadCaseInsurance() {
        return canReadInsurance() && (hasCaseStaffRole() || "INSURANCE_OFFICER".equals(role));
    }

    private boolean hasCaseStaffRole() {
        return role != null && Set.of("IO", "ADMIN", "TRIBUNAL_CLERK").contains(role);
    }

    public boolean canWriteInvestigation() {
        return has(INVESTIGATION_WRITE);
    }

    public boolean canReadDocuments() {
        return has(DOCUMENT_READ);
    }

    public boolean canUploadDocuments() {
        return has(DOCUMENT_UPLOAD);
    }

    public boolean canUploadDocumentVersions() {
        return has(DOCUMENT_VERSION_UPLOAD);
    }

    public boolean canReadForms() {
        return has(FORM_READ);
    }

    public boolean canSubmitForms() {
        return has(FORM_SUBMIT);
    }

    public boolean canReadFormPdf() {
        return has(FORM_PDF_READ);
    }

    /** Whether the principal may view statutory form copies addressed to them / on their cases. */
    public boolean canReadFormCopies() {
        return has(FORM_COPY_READ);
    }

    /** Whether the principal may route (record) statutory form copies. */
    public boolean canManageFormCopies() {
        return has(FORM_COPY_MANAGE);
    }

    /** Whether the principal may assign/revoke participants within their authorized case scope. */
    public boolean canAssignParticipants() {
        return has(PARTICIPANT_ASSIGN);
    }

    // ---- Workflow & deadlines ----
    public boolean canReadWorkflow() {
        return has(WORKFLOW_READ);
    }

    public boolean canReadCaseWorkflow() { return canReadWorkflow() && hasCaseStaffRole(); }

    public boolean canTransitionWorkflow() {
        return has(WORKFLOW_TRANSITION);
    }

    public boolean canReadDeadlines() {
        return has(DEADLINE_READ);
    }

    public boolean canAdministerDeadlines() {
        return has(DEADLINE_ADMIN);
    }

    public boolean canReadExtensions() {
        return has(EXTENSION_READ);
    }

    public boolean canRequestExtension() {
        return has(EXTENSION_REQUEST);
    }

    public boolean canDecideExtension() {
        return has(EXTENSION_DECIDE);
    }

    // ---- Compensation & awards ----
    public boolean canReadCompensationOrAwards() {
        return hasAny(COMPENSATION_READ, AWARD_READ);
    }
    /** Mirrors the existing compensation services' creator-or-oversight case scope. */
    public boolean canReadCompensationWorkspace() { return has(COMPENSATION_READ) && has(AWARD_READ) && hasCaseStaffRole(); }
    public boolean canCalculateCompensation() { return has("COMPENSATION_CALCULATE"); }
    public boolean canCreateAward() { return has("AWARD_CREATE"); }
    public boolean canFinalizeAward() { return has("AWARD_FINALIZE") && "TRIBUNAL_CLERK".equals(role); }

    // ---- Sidebar module visibility ----
    public boolean canViewOverview() {
        return true;
    }

    public boolean canViewCaseRegistry() {
        return canReadCase();
    }

    public boolean canViewInvestigation() {
        return canReadInvestigation();
    }

    public boolean canViewDocuments() {
        return canReadDocuments();
    }

    public boolean canViewForms() {
        return canReadForms();
    }

    /** Received-copies inbox is available to any principal that may read copies. */
    public boolean canViewReceivedCopies() {
        return canReadFormCopies();
    }

    public boolean canViewWorkflow() {
        return hasAny(WORKFLOW_READ, DEADLINE_READ);
    }

    public boolean canViewCompensation() {
        return canReadCompensationOrAwards();
    }

    public boolean canViewAdministration() {
        return hasAny(USER_READ, ROLE_READ, REFERENCE_READ);
    }

    /** Whether the principal is the Claims Tribunal clerk, presented as the Presiding Officer. */
    public boolean isPresidingOfficer() {
        return "TRIBUNAL_CLERK".equalsIgnoreCase(role);
    }

    /** Display-only role label; never used to grant access. */
    public static String displayRole(String role) {
        if (role == null || role.isBlank()) {
            return "";
        }
        return switch (role.trim().toUpperCase()) {
            case "TRIBUNAL_CLERK" -> "Presiding Officer (Tribunal Clerk)";
            case "IO" -> "Investigating Officer";
            case "INSURANCE_OFFICER" -> "Insurance Officer";
            case "SLSA_REP" -> "SLSA Representative";
            case "OWNER" -> "Vehicle Owner / Insured";
            case "CLAIMANT" -> "Victim / Claimant";
            case "ADMIN" -> "Administrator";
            default -> role.trim().replace('_', ' ');
        };
    }
}

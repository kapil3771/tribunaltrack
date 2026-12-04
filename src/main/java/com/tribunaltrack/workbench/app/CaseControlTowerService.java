package com.tribunaltrack.workbench.app;

import com.tribunaltrack.appeal.app.AppealService;
import com.tribunaltrack.audit.domain.repository.AuditLogRepository;
import com.tribunaltrack.audit.domain.repository.AuditSearchCriteria;
import com.tribunaltrack.caseregistry.api.dto.CaseResponse;
import com.tribunaltrack.caseregistry.app.*;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.*;
import com.tribunaltrack.compensation.api.dto.*;
import com.tribunaltrack.compensation.app.*;
import com.tribunaltrack.compensation.domain.vo.AwardStatus;
import com.tribunaltrack.documents.app.DocumentRetrievalService;
import com.tribunaltrack.forms.app.*;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.postaward.app.PostAwardObligationService;
import com.tribunaltrack.postaward.domain.vo.ObligationStatus;
import com.tribunaltrack.procedural.app.*;
import com.tribunaltrack.shared.exception.*;
import com.tribunaltrack.workbench.api.dto.WorkbenchDtos.*;
import com.tribunaltrack.workbench.app.WorkbenchAuthorization.Access;
import com.tribunaltrack.workflow.app.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Case-scoped composition of existing authorized services; does not advance workflow or write records. */
@Service
public class CaseControlTowerService {
    private static final Set<FormNumber> GUIDED = Collections.unmodifiableSet(EnumSet.of(
            FormNumber.I, FormNumber.II, FormNumber.III, FormNumber.IV, FormNumber.V, FormNumber.VI,
            FormNumber.VII, FormNumber.VIII, FormNumber.IX, FormNumber.X, FormNumber.XI, FormNumber.XII));
    private final WorkbenchAuthorization authorization;
    private final CaseAccessService access;
    private final CaseParticipantService participants;
    private final StakeholderService stakeholders;
    private final FormSubmissionService forms;
    private final FormCaptureService capture;
    private final FormSubmitterPolicy submitters;
    private final FormCopyService copies;
    private final DocumentRetrievalService documents;
    private final DeadlineQueryService deadlines;
    private final HearingService hearings;
    private final NoticeService notices;
    private final OrderService orders;
    private final AwardService awards;
    private final CompensationService computations;
    private final AwardWorkspaceService workspace;
    private final PostAwardObligationService obligations;
    private final SubmissionGateService gates;
    private final AppealService appeals;
    private final AuditLogRepository audit;

    public CaseControlTowerService(WorkbenchAuthorization authorization, CaseAccessService access,
            CaseParticipantService participants, StakeholderService stakeholders, FormSubmissionService forms,
            FormCaptureService capture, FormSubmitterPolicy submitters, FormCopyService copies,
            DocumentRetrievalService documents, DeadlineQueryService deadlines, HearingService hearings,
            NoticeService notices, OrderService orders, AwardService awards, CompensationService computations,
            AwardWorkspaceService workspace, PostAwardObligationService obligations, SubmissionGateService gates,
            AppealService appeals, AuditLogRepository audit) {
        this.authorization = authorization; this.access = access; this.participants = participants;
        this.stakeholders = stakeholders; this.forms = forms; this.capture = capture; this.submitters = submitters;
        this.copies = copies; this.documents = documents; this.deadlines = deadlines; this.hearings = hearings;
        this.notices = notices; this.orders = orders; this.awards = awards; this.computations = computations;
        this.workspace = workspace; this.obligations = obligations; this.gates = gates; this.appeals = appeals;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Tower load(Long caseId) {
        Access current = authorization.current();
        current.require("CASE_READ");
        Case entity = access.requireCaseRead(caseId);
        boolean staff = access.canAccess(entity);
        boolean closureReadable = staff && current.has("WORKFLOW_READ");
        List<Action> actions = new ArrayList<>();
        List<Section> sections = new ArrayList<>();
        List<TimelineEvent> timeline = new ArrayList<>();
        List<AwardView> awardViews = new ArrayList<>();
        List<String> stays = new ArrayList<>();
        List<String> limitations = new ArrayList<>(List.of(
                "Counts cover records visible to your current permissions and assignment, not legal completeness.",
                "Availability previews check recorded prerequisites; entered fields, evidence and transitions are revalidated on save.",
                "Timeline contains stored events only. UNKNOWN actors and date-only events retain their original precision."));

        String scope = staff ? "Registry oversight" : "Current participant assignment";
        if ("IO".equals(current.principal().roleName())) scope = "Registering Investigating Officer";
        if (current.has("STAKEHOLDER_READ")) {
            var links = participants.list(caseId);
            List<RecordRow> rows = new ArrayList<>();
            for (var p : links) {
                boolean active = access.isCurrentAssignment(p);
                var target = link(caseId, "ASSIGNMENTS", p.id());
                String detail = "Account #" + p.userId() + " · " + p.role()
                        + (p.insurancePolicyId() == null ? "" : " · policy #" + p.insurancePolicyId())
                        + (p.personId() == null ? "" : " · stakeholder #" + p.personId())
                        + " · verification " + p.verificationStatus();
                rows.add(row("ASSIGNMENT:" + p.id(), "ASSIGNMENT", p.role() + " assignment", active ? "CURRENT" : "INACTIVE",
                        detail, p.assignedAt(), p.assignedBy(), target));
                event(timeline, "ASSIGNMENT:" + p.id(), "Assigned " + p.role(), p.assignedAt(), null, actor(p.assignedBy()), detail, target);
                event(timeline, "REVOCATION:" + p.id(), "Assignment revoked", p.revokedAt(), null, "UNKNOWN", detail, target);
            }
            sections.add(new Section("PARTICIPANTS", "Assignments", null, List.copyOf(rows)));
            if (!staff) scope = links.stream().filter(access::isCurrentAssignment)
                    .map(p -> p.role() + (p.insurancePolicyId() == null ? "" : " · policy #" + p.insurancePolicyId()))
                    .reduce((a, b) -> a + "; " + b).orElse("Current participant assignment");
            if (staff) registryActions(caseId, current, actions);
        } else sections.add(unavailable("PARTICIPANTS", "Assignments", "STAKEHOLDER_READ"));

        List<com.tribunaltrack.forms.domain.model.FormSubmission> visibleForms = current.has("FORM_READ")
                ? forms.list(caseId) : List.of();
        if (current.has("FORM_READ")) {
            List<RecordRow> rows = new ArrayList<>();
            for (var f : visibleForms) {
                var target = new Link(caseId, "FORMS", f.id(), f.formNumber().name(), null, f.insurancePolicyId());
                String detail = "Immutable submission #" + f.id() + (f.insurancePolicyId() == null ? "" : " · policy #" + f.insurancePolicyId());
                rows.add(row("FORM:" + f.id(), "FORM", "Form " + f.formNumber(), f.status().name(), detail, f.submittedAt(), f.submittedBy(), target));
                event(timeline, "FORM:" + f.id(), "Form " + f.formNumber() + " submitted", f.submittedAt(), null, actor(f.submittedBy()), detail, target);
            }
            sections.add(new Section("FORMS", "Submitted forms", null, List.copyOf(rows)));
        } else sections.add(unavailable("FORMS", "Submitted forms", "FORM_READ"));

        if (current.has("FORM_COPY_READ")) {
            Map<Long, CopyView> visibleCopies = new LinkedHashMap<>();
            copies.listForRecipient().stream().filter(v -> caseId.equals(v.copy().caseId()))
                    .forEach(v -> visibleCopies.put(v.copy().id(), v));
            if (staff && current.has("FORM_READ")) for (var f : visibleForms)
                copies.listForSubmission(f.id()).forEach(v -> visibleCopies.put(v.copy().id(), v));
            List<RecordRow> rows = new ArrayList<>();
            for (var v : visibleCopies.values()) {
                var c = v.copy();
                boolean own = Objects.equals(c.recipientUserId(), current.principal().userId());
                var target = own ? link(caseId, "RECEIVED_COPIES", c.id())
                        : new Link(caseId, "FORMS", c.formSubmissionId(), v.formNumber(), null, null);
                String detail = "Form " + v.formNumber() + " · " + c.recipientKind() + " · " + c.recipientLabel()
                        + " · acknowledgement " + Objects.toString(c.acknowledgedAt(), "not recorded");
                rows.add(row("COPY:" + c.id(), own ? "RECEIVED_COPY" : "STATUTORY_COPY", "Copy #" + c.id(), c.status().name(),
                        detail, c.deliveredAt(), null, target));
                event(timeline, "COPY_DELIVERED:" + c.id(), "Copy delivery recorded", c.deliveredAt(), null, "UNKNOWN", detail, target);
                event(timeline, "COPY_ACK:" + c.id(), "Copy acknowledged", c.acknowledgedAt(), null, "UNKNOWN", detail, target);
                if (staff && current.has("FORM_COPY_MANAGE") && Set.of("FAILED", "PENDING").contains(c.status().name()))
                    actions.add(new Action("COPY:" + c.id(), "Copies", "Review unresolved copy #" + c.id(), "REVIEW_REQUIRED",
                            Objects.toString(c.lastError(), "Recorded copy is " + c.status() + "; check its recipient and stored delivery state"), null, target));
            }
            sections.add(new Section("COPIES", "Statutory and received copies", null, List.copyOf(rows)));
        } else sections.add(unavailable("COPIES", "Statutory and received copies", "FORM_COPY_READ"));

        if (current.has("DOCUMENT_READ")) {
            List<RecordRow> rows = new ArrayList<>();
            for (var d : documents.list(caseId)) for (var v : documents.versions(d.id())) {
                var target = new Link(caseId, "DOCUMENTS", d.id(), null, v.versionNumber(), d.insurancePolicyId());
                String detail = d.category() + " · " + d.visibility() + " · " + v.originalFilename() + " · SHA-256 " + v.contentHash().value();
                rows.add(row("DOCUMENT:" + d.id() + ":" + v.versionNumber(), "DOCUMENT_VERSION", d.title() + " · v" + v.versionNumber(),
                        d.status().name(), detail, v.uploadedAt(), v.uploadedBy(), target));
                event(timeline, "DOCUMENT:" + d.id() + ":" + v.versionNumber(), "Uploaded " + d.title() + " · v" + v.versionNumber(),
                        v.uploadedAt(), null, actor(v.uploadedBy()), detail, target);
            }
            sections.add(new Section("DOCUMENTS", "Document versions", null, List.copyOf(rows)));
            if (staff && current.has("DOCUMENT_UPLOAD") && rows.isEmpty())
                actions.add(new Action("EVIDENCE", "Investigation & evidence", "Upload case evidence", "AVAILABLE",
                        "No document versions are recorded on this case", null, link(caseId, "DOCUMENTS", null)));
        } else sections.add(unavailable("DOCUMENTS", "Document versions", "DOCUMENT_READ"));

        if (staff && current.has("DEADLINE_READ")) {
            List<RecordRow> rows = new ArrayList<>();
            for (var d : deadlines.list(caseId)) {
                boolean overdue = d.actualDate() == null && d.dueDate() != null && d.dueDate().isBefore(LocalDate.now());
                String state = d.actualDate() == null ? overdue ? "OVERDUE" : "OPEN" : "COMPLETED";
                var target = link(caseId, "WORKFLOW", d.id());
                String detail = "Due " + Objects.toString(d.dueDate(), "UNKNOWN") + " · " + d.basis() + " · " + d.legalReference()
                        + " · actual " + Objects.toString(d.actualDate(), "not recorded");
                rows.add(new RecordRow("DEADLINE:" + d.id(), "DEADLINE", d.milestone().name(), state, detail,
                        Objects.toString(d.dueDate(), null), "UNKNOWN", target));
                if (overdue) actions.add(new Action("DEADLINE:" + d.id(), "Deadlines", "Review overdue " + d.milestone(),
                        "REVIEW_REQUIRED", detail, d.dueDate(), target));
            }
            sections.add(new Section("DEADLINES", "Stored deadlines", null, List.copyOf(rows)));
        } else sections.add(new Section("DEADLINES", "Stored deadlines", "Requires DEADLINE_READ and registry staff case access", List.of()));
        if (staff && current.has("WORKFLOW_READ")) for (var log : deadlines.history(caseId))
            event(timeline, "MILESTONE:" + log.id(), "Recorded " + log.milestone(), log.recordedAt(), null, "UNKNOWN",
                    log.detail(), link(caseId, "WORKFLOW", null));

        proceedings(caseId, current, sections, timeline);
        if (staff && current.hasAll("WORKFLOW_TRANSITION", "WORKFLOW_READ") && entity.status() == CaseStatus.DAR_FILED)
            actions.add(new Action("DAR_REVIEW", "Tribunal", "Record Tribunal DAR review", "AVAILABLE",
                    "The case is DAR_FILED; the existing next transition is TRIBUNAL_REVIEW", null, link(caseId, "WORKFLOW", null)));

        if (staff && current.has("AWARD_READ")) {
            List<RecordRow> rows = new ArrayList<>();
            for (var award : awards.list(caseId)) {
                var target = link(caseId, "AWARD", award.id());
                var reviews = awards.reviews(award.id());
                var latest = reviews.stream().max(Comparator.comparing(r -> r.reviewedAt())).orElse(null);
                CompensationResponse calculation = current.has("COMPENSATION_READ") ? CompensationResponse.from(computations.get(award.computationId())) : null;
                var finance = current.hasAll("POST_AWARD_OBLIGATION_READ", "DOCUMENT_READ") ? workspace.finance(award.id()) : null;
                awardViews.add(new AwardView(AwardResponse.from(award), calculation, latest, finance));
                String detail = "Draft revision " + award.draftRevision() + " · computation #" + award.computationId()
                        + " · review " + (latest == null ? "not recorded" : latest.decision() + " of revision " + latest.draftRevision());
                rows.add(new RecordRow("AWARD:" + award.id(), "AWARD", "Award #" + award.id(), award.status().name(), detail,
                        Objects.toString(award.awardDate(), null), actor(award.finalizedBy()), target));
                for (var draft : awards.drafts(award.id())) event(timeline, "DRAFT:" + draft.id(), "Award draft revision " + draft.revision(),
                        draft.recordedAt(), null, actor(draft.recordedBy()), "Saved computation #" + draft.computationId(), target);
                for (var review : reviews) event(timeline, "REVIEW:" + review.id(), "Award review " + review.decision(), review.reviewedAt(), null,
                        actor(review.reviewedBy()), "Draft revision " + review.draftRevision() + " · " + review.reviewNote(), target);
                event(timeline, "AWARD_FINAL:" + award.id(), "Award finalized", null, award.awardDate(), actor(award.finalizedBy()), detail, target);
                if (award.status() == AwardStatus.DRAFT && current.has("AWARD_FINALIZE")
                        && "TRIBUNAL_CLERK".equals(current.principal().roleName()))
                    actions.add(new Action("AWARD_REVIEW:" + award.id(), "Award review", "Review award draft #" + award.id(), "AVAILABLE",
                            "Open revision " + award.draftRevision() + "; eligibility, evidence, review and finalization are checked by the award service", null, target));
                if (finance != null) {
                    if (award.status() != AwardStatus.DRAFT && (current.has("AWARD_DISBURSEMENT_ADMIN") || current.has("AWARD_DEPOSIT_ADMIN")))
                        for (int i = 0; i < finance.blockers().size(); i++) actions.add(new Action("FINANCE:" + award.id() + ":" + i,
                                "Finance exceptions", "Reconcile award #" + award.id(), "REVIEW_REQUIRED", finance.blockers().get(i), null,
                                link(caseId, "FINANCE", award.id())));
                    for (var d : finance.depositEntries()) event(timeline, "DEPOSIT:" + d.id(), "Deposit entered", d.recordedAt(), null,
                            actor(d.recordedBy()), "INR " + d.amount() + " · deposited on " + d.depositedOn(), link(caseId, "FINANCE", award.id()));
                    for (var p : finance.payments()) event(timeline, "PAYMENT:" + p.id(), "Payment reported", null, p.paidOn(), "UNKNOWN",
                            "INR " + p.amount() + " · " + p.status() + " · " + (p.evidence() == null ? "No pinned uploaded evidence" : "Pinned uploaded evidence"),
                            link(caseId, "FINANCE", award.id()));
                }
            }
            sections.add(new Section("AWARDS", "Saved awards and revisions", null, List.copyOf(rows)));
            if (rows.isEmpty() && entity.natureOfAccident() == NatureOfAccident.INJURY && current.hasAll("COMPENSATION_READ", "COMPENSATION_CALCULATE"))
                actions.add(new Action("SCENARIO", "Award preparation", "Prepare saved injury scenarios", "AVAILABLE",
                        "No award is recorded. Use entered amounts with explicit assumptions and document versions", null, link(caseId, "SCENARIOS", null)));
        } else sections.add(new Section("AWARDS", "Saved awards and revisions", "Requires AWARD_READ and registry staff case access", List.of()));

        if (staff && current.has("POST_AWARD_OBLIGATION_READ")) {
            List<RecordRow> rows = new ArrayList<>();
            for (var o : obligations.listByCase(caseId)) {
                var target = link(caseId, "COMPLIANCE", o.awardId());
                String detail = o.responsibleParty() + " · " + o.recipient() + " · due " + Objects.toString(o.dueDate(), "not set")
                        + " · source " + Objects.toString(o.dueDateSource(), "not recorded") + " · evidence " + Objects.toString(o.evidenceReference(), "not recorded");
                rows.add(new RecordRow("OBLIGATION:" + o.id(), "OBLIGATION", o.category().name(), o.status().name(), detail,
                        Objects.toString(o.dueDate(), null), "UNKNOWN", target));
                boolean open = o.status() == ObligationStatus.OPEN || o.status() == ObligationStatus.SUBMITTED;
                if (open && current.has("POST_AWARD_OBLIGATION_MANAGE") && o.awardId() != null)
                    actions.add(new Action("OBLIGATION:" + o.id(), "Compliance", "Review " + o.category(), "REVIEW_REQUIRED", detail, o.dueDate(), target));
                event(timeline, "OBLIGATION_SUBMITTED:" + o.id(), "Obligation submitted", null, o.submittedAt(), "UNKNOWN", detail, target);
                event(timeline, "OBLIGATION_COMPLETED:" + o.id(), "Obligation completed", null, o.completedAt(), "UNKNOWN", detail, target);
            }
            sections.add(new Section("OBLIGATIONS", "Sourced post-award obligations", null, List.copyOf(rows)));
        } else sections.add(new Section("OBLIGATIONS", "Sourced post-award obligations", "Requires POST_AWARD_OBLIGATION_READ and registry staff case access", List.of()));

        if (current.has("APPEAL_READ")) for (var appeal : appeals.listByCase(caseId)) {
            if (appeal.stayActive()) stays.add(appeal.forum() + " · " + appeal.appealNumber() + " · " + appeal.stayOrderReference());
            event(timeline, "APPEAL:" + appeal.id(), "Appeal filed " + appeal.appealNumber(), appeal.createdAt(), null,
                    actor(appeal.recordedBy()), appeal.status().name(), link(caseId, "TOWER", null));
        }
        if (staff && current.has("AUDIT_READ")) {
            var criteria = new AuditSearchCriteria(null, "cases", caseId.toString(), null, null, null, null);
            // Case-root records only; do not widen into unscoped global audit JSON.
            for (var log : audit.search(criteria, 0, 100)) event(timeline, "AUDIT:" + log.id(), "Audit " + log.action(), log.timestamp(), null,
                    actor(log.userId()), log.outcome().name(), link(caseId, "TOWER", null));
            if (audit.count(criteria) > 100) limitations.add("Timeline includes the most recent 100 case-root audit rows; full audit remains available in Administration");
        }
        if (closureReadable && entity.closedAt() != null) event(timeline, "CLOSURE", "Case closure recorded", entity.closedAt(), null, "UNKNOWN",
                Objects.toString(entity.closureBasis(), "UNKNOWN") + " · " + entity.closureEvidenceReference(), link(caseId, "WORKFLOW", null));
        if (closureReadable) event(timeline, "REVIVAL", "Case revival recorded", entity.revivedAt(), null, "UNKNOWN", entity.revivalOrderReference(), link(caseId, "WORKFLOW", null));
        if (entity.status() != CaseStatus.CLOSED && entity.natureOfAccident() == NatureOfAccident.INJURY
                && current.hasAll("FORM_READ", "FORM_SUBMIT", "DOCUMENT_READ")) formActions(caseId, current, visibleForms,
                        sections.stream().filter(s -> s.key().equals("DOCUMENTS")).flatMap(s -> s.records().stream()).anyMatch(r -> r.state().equals("AVAILABLE")), actions);
        if (staff && current.has("AWARD_CREATE")) {
            try { gates.validateAward(caseId); }
            catch (WorkflowGateException e) {
                actions.add(new Action("AWARD_GATE", "Award preparation", "Award prerequisite", "BLOCKED", e.getMessage(), null, link(caseId, "SCENARIOS", null)));
            }
        }

        timeline.sort(Comparator.comparing((TimelineEvent e) -> e.timestamp() == null ? e.date() : e.timestamp().atZone(ZoneOffset.UTC).toLocalDate())
                .reversed().thenComparing(TimelineEvent::timestamp, Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(TimelineEvent::key));
        List<Metric> metrics = new ArrayList<>();
        for (var section : sections) if (section.unavailableReason() == null)
            metrics.add(new Metric(section.label(), section.records().stream().map(RecordRow::key).toList()));
        if (!closureReadable) limitations.add("Closure basis and evidence require WORKFLOW_READ and registry staff case access");
        return new Tower(CaseResponse.from(entity), Objects.toString(entity.createdBy(), "UNKNOWN"), scope,
                closureReadable ? Objects.toString(entity.closureBasis(), null) : null, closureReadable ? entity.closedAt() : null,
                closureReadable ? entity.closureEvidenceReference() : null, List.copyOf(stays),
                List.copyOf(actions), List.copyOf(sections), List.copyOf(timeline), List.copyOf(metrics), List.copyOf(awardViews), Instant.now(), List.copyOf(limitations));
    }

    private void registryActions(Long caseId, Access current, List<Action> actions) {
        var roles = stakeholders.listStakeholders(caseId);
        if (roles.stream().filter(s -> s.role() == StakeholderRole.OWNER).count() > 1)
            actions.add(new Action("OWNER_DISCREPANCY", "Registry exceptions", "Review legacy Owner discrepancy", "BLOCKED",
                    "Multiple Owner roles are recorded. Preserve records and history; use the existing authorized reconciliation workflow", null, link(caseId, "PARTICIPANTS", null)));
        if (current.has("STAKEHOLDER_VERIFY")) for (var person : stakeholders.listPersons(caseId))
            if (person.verificationStatus() != VerificationStatus.VERIFIED)
                actions.add(new Action("VERIFY:" + person.id(), "Registry exceptions", "Verify " + person.name().value(), "REVIEW_REQUIRED",
                        "Stored stakeholder verification is " + person.verificationStatus(), null, link(caseId, "PARTICIPANTS", person.id())));
    }

    private void formActions(Long caseId, Access current, List<com.tribunaltrack.forms.domain.model.FormSubmission> visible, boolean evidenceAvailable, List<Action> actions) {
        for (var number : GUIDED.stream().sorted(Comparator.comparingInt(Enum::ordinal)).toList()) {
            if (!submitters.authorizedRoles(number).contains(current.principal().roleName())) continue;
            var policies = number == FormNumber.XI ? access.insurerPolicyScope(caseId) : Collections.<Long>singleton(null);
            for (Long policy : policies) {
                if (visible.stream().anyMatch(f -> f.formNumber() == number && (number != FormNumber.XI || Objects.equals(policy, f.insurancePolicyId())))) continue;
                String state = "AVAILABLE";
                String reason = "Open guided capture; fields and document evidence are validated before immutable submission";
                try {
                    forms.validateSubmissionPrerequisites(caseId, number, policy);
                    capture.validateWorkflowPrerequisites(caseId, number);
                } catch (AuthorizationException denied) { continue; }
                catch (FormLockedException locked) {
                    state = "BLOCKED";
                    reason = locked.getMessage() + "; no submission is visible for your account/policy. Staff must review the existing single-form-per-case constraint";
                } catch (WorkflowGateException | ValidationException blocked) { state = "BLOCKED"; reason = blocked.getMessage(); }
                if ("AVAILABLE".equals(state) && !evidenceAvailable) {
                    state = "BLOCKED";
                    reason = "Guided capture requires an available authorized case document version; upload or obtain permitted evidence first";
                }
                String queue = switch (current.principal().roleName()) {
                    case "OWNER", "CLAIMANT" -> "My forms";
                    case "INSURANCE_OFFICER" -> "Policy responses";
                    case "SLSA_REP" -> "SLSA";
                    default -> "Investigation & evidence";
                };
                actions.add(new Action("FORM:" + number + ":" + policy, queue, "Complete Form " + number
                        + (policy == null ? "" : " · assigned policy #" + policy), state, reason, null,
                        new Link(caseId, "FORMS", null, number.name(), null, policy)));
            }
        }
    }

    private void proceedings(Long caseId, Access current, List<Section> sections, List<TimelineEvent> timeline) {
        List<RecordRow> rows = new ArrayList<>();
        if (current.has("HEARING_READ")) for (var h : hearings.listByCase(caseId)) {
            var target = link(caseId, "HEARINGS", h.id());
            String detail = "Scheduled " + h.scheduledDate() + " " + Objects.toString(h.scheduledTime(), "") + " · " + Objects.toString(h.outcomeNotes(), "No outcome recorded");
            rows.add(new RecordRow("HEARING:" + h.id(), "HEARING", h.purpose().name(), h.status().name(), detail,
                    Objects.toString(h.heldOn() == null ? h.scheduledDate() : h.heldOn(), null), actor(h.lastUpdatedBy()), target));
            event(timeline, "HEARING_RECORDED:" + h.id(), "Hearing scheduled record", h.createdAt(), null, actor(h.recordedBy()), detail, target);
            event(timeline, "HEARING_HELD:" + h.id(), "Hearing held", null, h.heldOn(), "UNKNOWN", Objects.toString(h.outcomeNotes(), ""), target);
        }
        if (current.has("ORDER_READ")) for (var o : orders.listByCase(caseId)) {
            var target = link(caseId, "ORDERS", o.id());
            String detail = o.orderType() + " · " + o.title() + " · certified document " + Objects.toString(o.certifiedCopyDocumentId(), "not attached");
            rows.add(new RecordRow("ORDER:" + o.id(), "ORDER", Objects.toString(o.orderNumber(), o.title()), o.status().name(), detail,
                    Objects.toString(o.orderDate(), null), actor(o.recordedBy()), target));
            event(timeline, "ORDER_DRAFT:" + o.id(), "Order drafted", o.createdAt(), null, actor(o.recordedBy()), detail, target);
            event(timeline, "ORDER_PRONOUNCED:" + o.id(), "Order pronounced", null, o.pronouncedDate(), Objects.toString(o.pronouncedBy(), "UNKNOWN"), detail, target);
        }
        if (current.has("NOTICE_READ")) for (var n : notices.listByCase(caseId)) {
            var target = link(caseId, "NOTICES", n.id());
            String detail = n.addressee() + " · " + n.serviceMethod() + " · proof " + Objects.toString(n.proofReference(), "not recorded")
                    + " · acknowledgement " + Objects.toString(n.acknowledgementReference(), "not recorded");
            rows.add(new RecordRow("NOTICE:" + n.id(), "NOTICE", n.noticeType().name(), n.status().name(), detail,
                    Objects.toString(n.servedDate() == null ? n.issuedDate() : n.servedDate(), null), actor(n.lastUpdatedBy()), target));
            event(timeline, "NOTICE:" + n.id(), "Notice recorded", n.createdAt(), null, actor(n.recordedBy()), detail, target);
            event(timeline, "NOTICE_SERVED:" + n.id(), "Notice service recorded", null, n.servedDate(), "UNKNOWN", detail, target);
            event(timeline, "NOTICE_ACK:" + n.id(), "Notice acknowledgement recorded", null, n.acknowledgementDate(), "UNKNOWN", detail, target);
        }
        sections.add(new Section("PROCEEDINGS", "Proceedings, directions and service", current.has("HEARING_READ") || current.has("ORDER_READ") || current.has("NOTICE_READ")
                ? null : "Requires HEARING_READ, ORDER_READ or NOTICE_READ", List.copyOf(rows)));
    }

    public static Link link(Long caseId, String section, Long resourceId) { return new Link(caseId, section, resourceId, null, null, null); }
    private static Section unavailable(String key, String label, String permission) { return new Section(key, label, "Requires " + permission, List.of()); }
    private static String actor(Long id) { return id == null ? "UNKNOWN" : "Account #" + id; }
    private static RecordRow row(String key, String kind, String label, String state, String detail, Instant at, Long actor, Link link) {
        return new RecordRow(key, kind, label, state, detail, at == null ? null : at.toString(), actor(actor), link);
    }
    private static void event(List<TimelineEvent> into, String key, String label, Instant at, LocalDate date, String actor, String detail, Link link) {
        if (at != null || date != null) into.add(new TimelineEvent(key, label, at, date, actor, detail, link));
    }
}

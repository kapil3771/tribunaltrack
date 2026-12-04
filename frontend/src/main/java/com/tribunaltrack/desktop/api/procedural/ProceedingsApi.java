package com.tribunaltrack.desktop.api.procedural;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Typed adapters for existing hearings and reasoned orders. No case transitions are inferred here. */
public final class ProceedingsApi {
    public record Hearing(Long id, Long caseId, String purpose, String status, LocalDate scheduledDate,
            String scheduledTime, String location, String outcomeNotes, LocalDate heldOn,
            String adjournmentReason, LocalDate nextHearingDate) {}
    public record Schedule(String purpose, LocalDate scheduledDate, String scheduledTime, String location) {}
    public record Held(LocalDate heldOn, String outcomeNotes) {}
    public record Adjourn(String reason, LocalDate nextHearingDate) {}
    public record Order(Long id, Long caseId, Long hearingId, String orderType, String orderNumber,
            String title, LocalDate orderDate, String reasonedText, String status, LocalDate pronouncedDate,
            String pronouncedBy, Long certifiedCopyDocumentId) {}
    public record Draft(Long hearingId, String orderType, String orderNumber, String title,
            LocalDate orderDate, String reasonedText) {}
    public record Pronounce(LocalDate pronouncedDate, String pronouncedBy) {}
    public record CertifiedCopy(Long documentId) {}
    public record Notice(Long id, Long caseId, Long hearingId, Long orderId, String noticeType, String addressee,
            String serviceMethod, String status, LocalDate issuedDate, LocalDate servedDate, LocalDate acknowledgementDate,
            String proofReference, String acknowledgementReference, String failureReason, String remarks) {}
    private final ApiClient client;
    public ProceedingsApi(ApiClient client) { this.client = client; }
    public List<Hearing> hearings(long caseId, String token) throws ApiException {
        Hearing[] result = client.getJson("/api/v1/cases/" + caseId + "/hearings", Hearing[].class, token);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
    public Hearing schedule(long caseId, Schedule request, String token) throws ApiException {
        return client.postJson("/api/v1/cases/" + caseId + "/hearings", request, Hearing.class, token);
    }
    public Hearing held(long id, Held request, String token) throws ApiException {
        return client.patchJson("/api/v1/hearings/" + id + "/held", request, Hearing.class, token);
    }
    public Hearing adjourn(long id, Adjourn request, String token) throws ApiException {
        return client.patchJson("/api/v1/hearings/" + id + "/adjourn", request, Hearing.class, token);
    }
    public List<Order> orders(long caseId, String token) throws ApiException {
        Order[] result = client.getJson("/api/v1/cases/" + caseId + "/orders", Order[].class, token);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
    public Order draft(long caseId, Draft request, String token) throws ApiException {
        return client.postJson("/api/v1/cases/" + caseId + "/orders", request, Order.class, token);
    }
    public Order pronounce(long id, Pronounce request, String token) throws ApiException {
        return client.patchJson("/api/v1/orders/" + id + "/pronounce", request, Order.class, token);
    }
    public Order certify(long id, long documentId, String token) throws ApiException {
        return client.patchJson("/api/v1/orders/" + id + "/certified-copy", new CertifiedCopy(documentId), Order.class, token);
    }
    public List<Notice> notices(long caseId, String token) throws ApiException {
        Notice[] result = client.getJson("/api/v1/cases/" + caseId + "/notices", Notice[].class, token);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
}

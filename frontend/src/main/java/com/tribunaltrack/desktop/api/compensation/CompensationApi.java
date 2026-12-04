package com.tribunaltrack.desktop.api.compensation;

import com.tribunaltrack.desktop.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Typed adapters for existing compensation, award, payment and compliance contracts. */
public final class CompensationApi {
    public record Option(Long id,String label) { @Override public String toString(){return label;} }
    public record EvidenceOption(Long documentId,int versionNumber,String title,String category,String contentHash,boolean operativeAward) {
        @Override public String toString(){return title+" · v"+versionNumber+" · "+category;}
    }
    public record Context(String natureOfAccident,String caseStatus,String firNumber,List<Option> claimants,
            List<EvidenceOption> evidence,List<String> heads,List<String> blockers) {}
    public record Input(String head,BigDecimal amount,String basis,String explanation,Long documentId,Integer versionNumber,String contentHash) {}
    public record InputRequest(String head,BigDecimal amount,String basis,String explanation,Long documentId,Integer versionNumber) {}
    public record Scenario(String name,int revision,Long previousComputationId,String methodNote,List<Input> inputs) {}
    public record Computation(Long id,Long caseId,Long victimPersonId,String caseType,Map<String,BigDecimal> items,
            BigDecimal total,Instant calculatedAt,boolean finalized,Scenario scenario) {
        @Override public String toString(){return (scenario==null?"Legacy calculation":scenario.name()+" · revision "+scenario.revision())
                +" · INR "+total+" · #"+id+(finalized?" · locked":"");}
    }
    public record SaveScenario(String name,Long victimPersonId,Long previousComputationId,String methodNote,List<InputRequest> inputs) {}
    public record Award(Long id,Long caseId,Long computationId,String basis,BigDecimal amount,BigDecimal interest,
            String status,LocalDate awardDate,String reasons,int draftRevision,Long draftedBy,Long finalizedBy) {}
    public record Draft(Long computationId,String basis,String reasons) {}
    public record Revise(Integer expectedDraftRevision,Long computationId,String basis,String reasons) {}
    public record ReviewRequest(Integer expectedDraftRevision,String decision,String reviewNote,String assumptionsDecision,
            BigDecimal interestAmount,String interestExplanation,Long orderDocumentId,Integer orderVersionNumber) {}
    public record Review(Long id,Long awardId,int draftRevision,Long computationId,String decision,String reviewNote,
            String assumptionsDecision,BigDecimal interestAmount,String interestExplanation,Long orderDocumentId,
            Integer orderVersionNumber,String orderContentHash,Long reviewedBy,Instant reviewedAt) {}
    public record DraftHistory(Long id,Long awardId,int revision,Long computationId,String basis,BigDecimal principalAmount,
            String reasons,Long recordedBy,Instant recordedAt) {}
    public record Finalize(LocalDate awardDate,BigDecimal interestAmount,Integer expectedDraftRevision,Long reviewId) {}
    public record Deposit(BigDecimal amount,LocalDate depositedAt) {}
    public record Protection(BigDecimal protectedAmount,String instrument) {}
    public record AllocationRequest(Long claimantPersonId,BigDecimal releasedAmount,BigDecimal protectedAmount) {}
    public record Allocation(Long claimantPersonId,String claimantName,BigDecimal released,BigDecimal protectedAmount) {}
    public record PaymentRequest(Long recipientPersonId,String recipientName,BigDecimal amount,LocalDate paidOn,
            String payer,String paymentMethod,String paymentReference,Long evidenceDocumentId,Integer evidenceVersionNumber) {}
    public record Evidence(Long documentId,int versionNumber,String contentHash) {}
    public record Payment(Long id,Long recipientPersonId,String recipientName,BigDecimal amount,LocalDate paidOn,
            String payer,String method,String paymentReference,String status,String reconciliationNote,Evidence evidence) {}
    public record DepositEntry(Long id,Long awardId,BigDecimal amount,LocalDate depositedOn,Long recordedBy,Instant recordedAt) {}
    public record Obligation(Long id,Long caseId,Long awardId,String category,String responsibleParty,boolean tribunalControlled,
            String recipient,LocalDate dueDate,String dueDateSource,String status,LocalDate submittedAt,LocalDate completedAt,
            String evidenceReference,String outcome,String cancellationReason) {}
    public record CreateObligation(String category,Long awardId,String recipient,LocalDate dueDate,String dueDateSource) {}
    public record SubmitObligation(LocalDate submittedAt,String evidenceReference) {}
    public record CompleteObligation(LocalDate completedAt,String evidenceReference,String outcome) {}
    public record Finance(BigDecimal principal,BigDecimal orderInterest,BigDecimal payable,BigDecimal deposited,
            String depositStatus,BigDecimal allocated,BigDecimal released,BigDecimal protectedAmount,BigDecimal protectionConfigured,
            BigDecimal protectedInstrumentRecorded,BigDecimal reportedPaid,BigDecimal evidencedPaid,BigDecimal remainingRelease,
            List<Allocation> allocations,List<Payment> payments,List<DepositEntry> depositEntries,List<Obligation> obligations,List<String> blockers) {}
    public record Reconciliation(BigDecimal expectedReleased,BigDecimal totalPaid,BigDecimal evidencedPaid,
            int unmatchedCount,int matchedCount,int partialCount,int overpaidCount) {}
    public record Term(Integer sequenceNo,LocalDate dueDate,BigDecimal amount,String description) {}
    public record Instrument(String orderReference,String instrument,BigDecimal principalAmount,LocalDate openedOn,List<Term> terms) {}
    public record WrittenSubmission(String recordedOn,String summary,Long evidenceDocumentId,Integer evidenceVersionNumber,String evidenceContentHash) {}
    private final ApiClient client;
    public CompensationApi(ApiClient client){this.client=client;}
    public Context context(long id,String token)throws ApiException{return client.getJson("/api/v1/cases/"+id+"/compensation/context",Context.class,token);}
    public List<Computation> computations(long id,String token)throws ApiException{return list("/api/v1/cases/"+id+"/compensation",Computation[].class,token);}
    public Computation saveScenario(long id,SaveScenario request,String token)throws ApiException{return client.postJson("/api/v1/cases/"+id+"/compensation/scenarios",request,Computation.class,token);}
    public List<Award> awards(long id,String token)throws ApiException{return list("/api/v1/cases/"+id+"/awards",Award[].class,token);}
    public Award draft(long id,Draft request,String token)throws ApiException{return client.postJson("/api/v1/cases/"+id+"/awards",request,Award.class,token);}
    public Award revise(long id,Revise request,String token)throws ApiException{return client.patchJson("/api/v1/awards/"+id+"/draft",request,Award.class,token);}
    public Review review(long id,ReviewRequest request,String token)throws ApiException{return client.postJson("/api/v1/awards/"+id+"/reviews",request,Review.class,token);}
    public List<Review> reviews(long id,String token)throws ApiException{return list("/api/v1/awards/"+id+"/reviews",Review[].class,token);}
    public List<DraftHistory> history(long id,String token)throws ApiException{return list("/api/v1/awards/"+id+"/draft-history",DraftHistory[].class,token);}
    public Award finalizeAward(long id,Finalize request,String token)throws ApiException{return client.patchJson("/api/v1/awards/"+id+"/finalize",request,Award.class,token);}
    public Finance finance(long id,String token)throws ApiException{return client.getJson("/api/v1/awards/"+id+"/finance",Finance.class,token);}
    public void deposit(long id,Deposit request,String token)throws ApiException{client.postJson("/api/v1/awards/"+id+"/deposit",request,Object.class,token);}
    public void protection(long id,Protection request,String token)throws ApiException{client.postJson("/api/v1/awards/"+id+"/protection",request,Object.class,token);}
    public void allocate(long id,List<AllocationRequest> request,String token)throws ApiException{client.postJson("/api/v1/awards/"+id+"/disbursement",request,Object.class,token);}
    public Payment payment(long id,PaymentRequest request,String token)throws ApiException{return client.postJson("/api/v1/awards/"+id+"/payments",request,Payment.class,token);}
    public Reconciliation reconcile(long id,String token)throws ApiException{return client.postJson("/api/v1/awards/"+id+"/reconcile",Map.of(),Reconciliation.class,token);}
    public void instrument(long id,Instrument request,String token)throws ApiException{client.postJson("/api/v1/awards/"+id+"/macad-instruments",request,Object.class,token);}
    public Obligation obligation(long id,CreateObligation request,String token)throws ApiException{return client.postJson("/api/v1/cases/"+id+"/post-award-obligations",request,Obligation.class,token);}
    public Obligation submitObligation(long id,SubmitObligation request,String token)throws ApiException{return client.patchJson("/api/v1/post-award-obligations/"+id+"/submit",request,Obligation.class,token);}
    public Obligation completeObligation(long id,CompleteObligation request,String token)throws ApiException{return client.patchJson("/api/v1/post-award-obligations/"+id+"/complete",request,Obligation.class,token);}
    public void writtenSubmission(long id,WrittenSubmission request,String token)throws ApiException{client.postJson("/api/v1/cases/"+id+"/forms/XIV",Map.of("payload",request),Object.class,token);}
    public void summary(long id,String number,String token)throws ApiException{client.postJson("/api/v1/awards/"+id+"/summaries/"+number,Map.of(),Object.class,token);}
    public DownloadedFile computationReport(long id,String format,String token)throws ApiException{return client.getBinary("/api/v1/compensation/"+id+"/report?format="+format,token);}
    public DownloadedFile awardReport(long id,String kind,String format,String token)throws ApiException{return client.getBinary("/api/v1/awards/"+id+"/report?kind="+kind+"&format="+format,token);}
    private <T> List<T> list(String path,Class<T[]> type,String token)throws ApiException{T[] values=client.getJson(path,type,token);return values==null?List.of():List.copyOf(Arrays.asList(values));}
}

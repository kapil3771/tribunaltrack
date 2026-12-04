package com.tribunaltrack.compensation.app;

import com.tribunaltrack.compensation.api.dto.CompensationResponse;
import com.tribunaltrack.compensation.domain.model.CompensationComputation;
import com.tribunaltrack.forms.app.FormSubmissionService;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.forms.infra.pdf.PdfBoxFormRenderer;
import com.tribunaltrack.shared.exception.ValidationException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Saved-version reports and immutable statutory-summary submissions through the existing form path. */
@Service
public class AwardReportService {
    public record Report(String title,List<String> lines) {}
    private final CompensationService computations;
    private final AwardService awards;
    private final AwardWorkspaceService workspace;
    private final CompensationAuthorization authorization;
    private final FormSubmissionService forms;
    private final PdfBoxFormRenderer pdf;
    private final ObjectMapper mapper;
    public AwardReportService(CompensationService computations,AwardService awards,AwardWorkspaceService workspace,
            CompensationAuthorization authorization,FormSubmissionService forms,PdfBoxFormRenderer pdf,ObjectMapper mapper) {
        this.computations=computations;this.awards=awards;this.workspace=workspace;this.authorization=authorization;
        this.forms=forms;this.pdf=pdf;this.mapper=mapper;
    }
    @Transactional(readOnly=true)
    public Report computation(Long id) {
        authorization.require("COMPENSATION_READ");
        var c=computations.get(id);
        List<String> lines=new ArrayList<>(); computationLines(c,lines);
        return new Report("TribunalTrack - saved injury computation #"+id,lines);
    }
    @Transactional(readOnly=true)
    public Report award(Long id,boolean compliance) {
        authorization.require("AWARD_READ");
        authorization.require("COMPENSATION_READ");
        var a=awards.get(id);var c=computations.get(a.computationId());
        List<String> lines=new ArrayList<>();
        lines.add("Award #"+a.id()+" | case #"+a.caseId()+" | draft revision "+a.draftRevision()+" | "+a.status());
        lines.add("Basis: "+a.basis()+" | award date: "+Objects.toString(a.awardDate(),"Not finalized"));
        lines.add("Principal INR "+a.awardedAmount().amount()+" | order-entered interest INR "+a.interest().amount()
                +" | payable INR "+a.payableAmount().amount());
        lines.add("Drafted by account: "+a.draftedBy()+" | finalized by account: "+a.finalizedBy());
        lines.add("Reasons:");lines.add(a.reasons());
        computationLines(c,lines);
        for(var review:awards.reviews(id)) {
            lines.add("Review #"+review.id()+" | revision "+review.draftRevision()+" | computation #"+review.computationId()
                    +" | "+review.decision()+" | account "+review.reviewedBy()+" | "+review.reviewedAt());
            lines.add(review.reviewNote()); lines.add("Assumptions decision: "+review.assumptionsDecision());
            lines.add("Entered interest INR "+review.interestAmount()+"; "+review.interestExplanation());
            lines.add("Operative order document #"+review.orderDocumentId()+" version "+review.orderVersionNumber()
                    +" SHA-256 "+review.orderContentHash());
        }
        for(var draft:awards.drafts(id)) {
            lines.add("Historical draft revision "+draft.revision()+" | computation #"+draft.computationId()+" | "+draft.recordedAt());
            lines.add(draft.reasons());
        }
        if(compliance) {
            lines.add("Compliance snapshot generated at "+Instant.now()+"; records below reflect this generation time.");
            var finance=workspace.finance(id);
            Map<String,Object> values=new LinkedHashMap<>();
            values.put("Finance",finance); flatten("",mapper.convertValue(values,Map.class),lines);
        }
        lines.add("Supporting record-keeping report. Applicability and full statutory schemas require domain validation.");
        return new Report("TribunalTrack - "+(compliance?"award compliance":"reasoned award")+" #"+id,lines);
    }
    @Transactional
    public FormSubmission submitSummary(Long awardId,String number) {
        var actor=authorization.requireTribunal("FORM_SUBMIT");
        authorization.require("AWARD_READ");
        FormNumber form=FormNumber.from(number);
        if(form!=FormNumber.XVI && form!=FormNumber.XVII)
            throw new ValidationException("Select the injury computation XVI or compliance XVII summary");
        var a=awards.get(awardId);
        if(a.status()==com.tribunaltrack.compensation.domain.vo.AwardStatus.DRAFT)
            throw new ValidationException("Finalize the reviewed award before recording its summary");
        var c=computations.get(a.computationId());
        Map<String,Object> payload=new LinkedHashMap<>();
        payload.put("summaryVersion","injury-award-v1");payload.put("generatedAt",Instant.now().toString());
        payload.put("awardId",a.id());payload.put("draftRevision",a.draftRevision());payload.put("computation",CompensationResponse.from(c));
        payload.put("principal",a.awardedAmount().amount());payload.put("orderEnteredInterest",a.interest().amount());
        payload.put("payable",a.payableAmount().amount());payload.put("reasons",a.reasons());payload.put("reviews",awards.reviews(a.id()));
        if(form==FormNumber.XVII)payload.put("finance",workspace.finance(a.id()));
        payload.put("legalSchemaStatus","Supporting saved particulars; full statutory schema and applicability require domain validation");
        // Serialization materializes nested records for existing projection/PDF and immutable-copy services.
        @SuppressWarnings("unchecked") Map<String,Object> snapshot=mapper.convertValue(payload,Map.class);
        return forms.submit(a.caseId(),form,snapshot,actor.userId());
    }
    public byte[] pdf(Report report) { return pdf.renderReport(report.title(),report.lines()); }
    public byte[] html(Report report) {
        StringBuilder out=new StringBuilder("<!doctype html><html lang=\"en\"><meta charset=\"utf-8\"><title>");
        out.append(escape(report.title())).append("</title><style>body{font:15px/1.6 system-ui;max-width:950px;margin:2rem auto;color:#172b4d}p{white-space:pre-wrap;overflow-wrap:anywhere}h1{font-size:24px}@media print{body{margin:0}p{orphans:3;widows:3}}</style><body><h1>");
        out.append(escape(report.title())).append("</h1>");
        report.lines().forEach(line -> out.append("<p>").append(escape(Objects.toString(line,""))).append("</p>"));
        return out.append("</body></html>").toString().getBytes(StandardCharsets.UTF_8);
    }
    private static String escape(String value) { return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
    private static void computationLines(CompensationComputation c,List<String> lines) {
        lines.add("Saved computation #"+c.id()+" | case #"+c.caseId()+" | claimant #"+c.victimPersonId()+" | "+c.calculatedAt()+" | finalized: "+c.finalized());
        lines.add("Calculation: sum of the entered injury heads, INR rounded to two decimal places. No statutory formula is applied.");
        c.items().forEach(i -> lines.add(i.head()+": INR "+i.amount().amount()));lines.add("Principal total: INR "+c.total().amount());
        if(c.scenario()==null)lines.add("Legacy computation: input evidence and assumptions were not recorded.");
        else {
            var s=c.scenario();lines.add("Scenario: "+s.name()+" revision "+s.revision()+"; previous computation #"+s.previousComputationId());
            lines.add("Method and rule decisions: "+s.methodNote());
            s.inputs().forEach(i -> { lines.add(i.head()+" | "+i.basis()+" | INR "+i.amount());lines.add(i.explanation());
                if(i.documentId()!=null)lines.add("Source document #"+i.documentId()+" version "+i.versionNumber()+" SHA-256 "+i.contentHash()); });
        }
        lines.add("Evidence-linked means a supplied source was linked; it does not assert independent verification. Assumptions are entered decisions.");
    }
    private static void flatten(String path,Object value,List<String> lines) {
        if(value instanceof Map<?,?> map)map.forEach((k,v)->flatten(path.isEmpty()?k.toString():path+"."+k,v,lines));
        else if(value instanceof List<?> list)for(int i=0;i<list.size();i++)flatten(path+"["+i+"]",list.get(i),lines);
        else lines.add(path+": "+Objects.toString(value,"Not recorded"));
    }
}

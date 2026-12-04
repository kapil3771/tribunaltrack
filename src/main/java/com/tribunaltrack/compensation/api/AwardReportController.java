package com.tribunaltrack.compensation.api;

import com.tribunaltrack.compensation.app.AwardReportService;
import com.tribunaltrack.forms.api.dto.FormResponse;
import com.tribunaltrack.shared.exception.ValidationException;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1")
public class AwardReportController {
    private final AwardReportService reports;
    public AwardReportController(AwardReportService reports) { this.reports=reports; }
    @GetMapping("/compensation/{id}/report") @PreAuthorize("hasAuthority('COMPENSATION_READ')")
    public ResponseEntity<byte[]> computation(@PathVariable Long id,@RequestParam(defaultValue="pdf") String format) {
        return response(reports.computation(id),"computation-"+id,format);
    }
    @GetMapping("/awards/{id}/report") @PreAuthorize("hasAuthority('AWARD_READ')")
    public ResponseEntity<byte[]> award(@PathVariable Long id,@RequestParam(defaultValue="award") String kind,
            @RequestParam(defaultValue="pdf") String format) {
        if(!kind.equals("award") && !kind.equals("compliance"))throw new ValidationException("Select award or compliance report");
        return response(reports.award(id,kind.equals("compliance")),"award-"+id+"-"+kind,format);
    }
    @PostMapping("/awards/{id}/summaries/{number}") @PreAuthorize("hasAuthority('FORM_SUBMIT') and hasAuthority('AWARD_READ')")
    @ResponseStatus(HttpStatus.CREATED)
    public FormResponse submit(@PathVariable Long id,@PathVariable String number) { return FormResponse.from(reports.submitSummary(id,number)); }
    private ResponseEntity<byte[]> response(AwardReportService.Report report,String name,String format) {
        if(!format.equals("pdf") && !format.equals("html"))throw new ValidationException("Select PDF or UTF-8 HTML");
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(name+"."+format).build().toString())
                .contentType(format.equals("pdf")?MediaType.APPLICATION_PDF:new MediaType("text","html",java.nio.charset.StandardCharsets.UTF_8))
                .body(format.equals("pdf")?reports.pdf(report):reports.html(report));
    }
}

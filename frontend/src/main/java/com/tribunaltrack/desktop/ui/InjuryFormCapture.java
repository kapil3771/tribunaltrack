package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.forms.dto.FormCaptureContext;
import java.util.*;
import static com.tribunaltrack.desktop.ui.CaptureDialog.Field.*;

/** Focused capture for the existing adult injury journey. Signed source documents supply the full statutory details. */
final class InjuryFormCapture {
    static final Set<String> SUPPORTED = Set.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII");
    private static final Map<String, List<String>> REQUIRED = Map.ofEntries(
            Map.entry("I", List.of()), Map.entry("II", List.of("I")), Map.entry("III", List.of("I")),
            Map.entry("IV", List.of("I")), Map.entry("V", List.of("I", "III", "IV")),
            Map.entry("VI", List.of("I")), Map.entry("VIII", List.of("I")), Map.entry("IX", List.of("I")),
            Map.entry("X", List.of("III", "IV")),
            Map.entry("VII", List.of("II", "III", "IV", "V", "VI", "VIII", "IX", "X")),
            Map.entry("XI", List.of("VII")), Map.entry("XII", List.of("VI")));
    private InjuryFormCapture() {}
    static List<String> available(List<String> allowed, List<String> submitted) {
        return allowed.stream().filter(SUPPORTED::contains).filter(f -> !submitted.contains(f))
                .filter(f -> submitted.containsAll(REQUIRED.get(f))).toList();
    }
    static List<String> available(List<String> allowed, FormCaptureContext context) {
        String status = Objects.toString(context.caseFields().get("caseStatus"), "");
        Map<String,String> stages = Map.of("I", "REGISTERED", "II", "FAR_FILED", "IV", "RIGHTS_DELIVERED",
                "V", "FORMS_COLLECTED", "VI", "IAR_FILED", "VII", "VICTIM_FORMS_COLLECTED", "XI", "TRIBUNAL_REVIEW");
        return available(allowed, context.submittedForms()).stream()
                .filter(f -> !stages.containsKey(f) || stages.get(f).equals(status))
                .filter(f -> !"IV".equals(f) || context.submittedForms().contains("III")).toList();
    }
    static List<CaptureDialog.Field> fields(String number, FormCaptureContext context) {
        List<CaptureDialog.Field> fields = new ArrayList<>();
        fields.add(date("recordedOn", "Recorded date", true));
        if (Set.of("II", "VI", "XII").contains(number))
            fields.add(choice("claimantPersonId", "Injured claimant", true, options(context.claimants())));
        if (Set.of("III", "IV", "IX", "X").contains(number))
            fields.add(choice("vehicleId", "Involved vehicle", true, options(context.vehicles())));
        if (Set.of("IV", "XI").contains(number))
            fields.add(choice("insurancePolicyId", "Insurance policy", "XI".equals(number), options(context.policies())));
        switch (number) {
            case "I" -> { fields.add(area("accidentCircumstances", "Accident circumstances", true)); }
            case "II" -> { fields.add(date("rightsDeliveredOn", "Rights notice delivered on", true));
                fields.add(text("deliveredBy", "Officer who delivered notice", true)); }
            case "III" -> { fields.add(text("driverName", "Driver name", true));
                fields.add(text("drivingLicenceNumber", "Driving licence number", false)); }
            case "IV" -> { fields.add(text("ownerName", "Owner / insured name", true));
                fields.add(text("registrationCertificateReference", "Registration certificate reference", false)); }
            case "V" -> { fields.add(area("investigationProgress", "Investigation progress", true)); }
            case "VI" -> { fields.add(integer("age", "Injured person's age", true));
                fields.add(text("occupation", "Occupation", false));
                fields.add(money("monthlyIncome", "Monthly income stated (₹)", false));
                fields.add(area("injuryDetails", "Injury and treatment details", true));
                fields.add(money("medicalExpenses", "Medical expenses stated (₹)", false)); }
            case "VIII" -> { fields.add(area("sceneFindings", "Scene and road findings", true)); }
            case "IX" -> { fields.add(text("inspectorName", "Mechanical inspector", true));
                fields.add(area("mechanicalFindings", "Mechanical findings", true)); }
            case "X" -> { fields.add(area("verificationMethod", "Verification source / method", true));
                fields.add(area("verificationFindings", "Verification findings", true)); }
            case "VII" -> { fields.add(area("investigationConclusion", "DAR investigation conclusion", true)); }
            case "XI" -> { fields.add(choice("decision", "Insurer decision", true, List.of(
                        new CaptureDialog.Choice("OFFER", "Offer compensation"), new CaptureDialog.Choice("CONTEST", "Contest with reasons"))));
                fields.add(money("offeredAmount", "Offered amount (₹, if any)", false));
                fields.add(area("reasons", "Reasoned offer / grounds of defence", true)); }
            case "XII" -> { fields.add(area("victimImpact", "Recorded victim impact", true));
                fields.add(area("recommendations", "SLSA recommendations", true)); }
            default -> throw new IllegalArgumentException("Unsupported guided form: " + number);
        }
        fields.add(choice("evidenceDocumentId", "Signed form / supporting document", true, options(context.documents())));
        fields.add(area("summary", "Reviewed record summary", true));
        return List.copyOf(fields);
    }
    static List<CaptureDialog.Choice> options(List<FormCaptureContext.Option> options) {
        return options.stream().map(o -> new CaptureDialog.Choice(o.id(), o.label())).toList();
    }
    static Map<String,Object> initial(FormCaptureContext context) {
        Map<String,Object> values = new LinkedHashMap<>(context.caseFields());
        values.put("captureVersion", "injury-v1"); values.put("recordedOn", java.time.LocalDate.now());
        return values;
    }
    static String title(String number) {
        return "Form " + number + " — " + switch (number) {
            case "I" -> "First Accident Report"; case "II" -> "Rights notice";
            case "III" -> "Driver particulars"; case "IV" -> "Owner particulars";
            case "V" -> "Interim Accident Report"; case "VI" -> "Injured claimant particulars";
            case "VII" -> "Detailed Accident Report"; case "VIII" -> "Site plan";
            case "IX" -> "Mechanical inspection"; case "X" -> "Verification report";
            case "XI" -> "Insurance decision"; case "XII" -> "Victim impact report";
            default -> number;
        };
    }
}

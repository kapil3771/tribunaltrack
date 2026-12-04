package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.StakeholderLink;
import com.tribunaltrack.desktop.api.cases.dto.VehicleRecord;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.investigation.dto.*;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.stage.Window;
import java.time.LocalDate;
import java.util.*;
import static com.tribunaltrack.desktop.ui.CaptureDialog.Field.*;

/** Capture using the existing investigation APIs; earlier inspection/treatment records are never replaced. */
final class InvestigationCapture {
    private InvestigationCapture() {}

    static void accident(Window owner, InvestigationApi api, AuthService auth, Navigator nav, long caseId,
                         AccidentDetailRecord record, Runnable refresh) {
        if (!Capabilities.from(auth).canWriteInvestigation()) return;
        var fields = List.of(text("severity", "Recorded severity", true), text("collisionType", "Collision type", true),
                text("collisionNature", "Collision nature", false), area("initialObservation", "Initial observations", true),
                text("weatherCondition", "Weather", false), text("lightCondition", "Lighting", false),
                text("accidentSpot", "Accident spot", true), text("visibility", "Visibility", false),
                text("loadCondition1", "Vehicle 1 load", false), text("loadCondition2", "Vehicle 2 load", false),
                text("roadClassification", "Road classification", false), text("localBody", "Local authority", false));
        new CaptureDialog(owner, "Accident circumstances", fields, CaptureDialog.snapshot(record),
                "Record observed circumstances. Evidence belongs in Documents; existing fields are retained on update.")
                .saveWith(values -> api.saveAccident(caseId, CaptureDialog.convert(values, InvestigationRequests.Accident.class),
                        auth.accessToken().orElse(null)), saved -> refresh.run(), e -> logout(auth, nav));
    }

    static void scene(Window owner, InvestigationApi api, AuthService auth, Navigator nav, long caseId,
                      SitePlanRecord record, Runnable refresh) {
        if (!Capabilities.from(auth).canWriteInvestigation()) return;
        var fields = List.of(date("preparationDate", "Preparation date", true),
                text("collisionFromType", "Collision direction", false), text("roadDirection", "Road direction", false),
                integer("numberOfLanes", "Number of lanes", false), text("roadWidth", "Road width", false),
                text("areaType", "Area type", false), text("roadOwningAgency", "Road authority", false),
                text("structureType", "Structure type", false), text("roadSurfaceType", "Road surface", false),
                text("surfaceCondition", "Surface condition", false), text("carriagewayType", "Carriageway", false),
                text("accidentLocation", "Accident location", true), text("horizontalCurve", "Horizontal curve", false),
                text("verticalCurve", "Vertical curve", false), text("junctionType", "Junction type", false),
                text("junctionControl", "Junction control", false), text("sightDistance", "Sight distance", false),
                text("speedLimit", "Posted speed limit", false), text("roadMargins", "Road margins", false),
                text("terrainType", "Terrain", false), text("surfaceGradientType", "Gradient", false),
                flag("physicalDividerBarrier", "Physical divider"), text("medianType", "Median", false),
                text("pedestrianInfrastructure", "Pedestrian infrastructure", false), flag("ongoingRoadWork", "Road work"),
                text("roadMarkings", "Road markings", false), text("roadSignBoard", "Road signs", false),
                area("roadAccidentFactors", "Observed contributing factors", false), area("detailedSitePlan", "Scene description / sketch reference", true));
        Map<String,Object> initial = CaptureDialog.snapshot(record);
        if (record == null) initial.put("preparationDate", LocalDate.now());
        new CaptureDialog(owner, "Site plan", fields, initial,
                "Describe the scene and upload the sketch as SITE_PLAN_IMAGE in Documents. Blank optional answers stay unrecorded.")
                .saveWith(values -> api.saveSitePlan(caseId, CaptureDialog.convert(values, InvestigationRequests.Scene.class),
                        auth.accessToken().orElse(null)), saved -> refresh.run(), e -> logout(auth, nav));
    }

    static void inspection(Window owner, Button source, CaseApi cases, InvestigationApi api, AuthService auth,
                           Navigator nav, long caseId, Runnable refresh) {
        if (!Capabilities.from(auth).canWriteInvestigation()) return;
        Task<List<VehicleRecord>> task = new Task<>() {
            @Override protected List<VehicleRecord> call() throws Exception {
                String token = auth.accessToken().orElse(null);
                Set<Long> inspected = new HashSet<>();
                api.listMechanicalInspections(caseId, token).forEach(i -> inspected.add(i.vehicleId()));
                return cases.listVehicles(caseId, token).stream().filter(v -> !inspected.contains(v.id())).toList();
            }
        };
        source.setDisable(true);
        task.setOnSucceeded(e -> {
            source.setDisable(false);
            if (task.getValue().isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.INFORMATION,
                        "Register a vehicle first, or view its existing inspection. One inspection per vehicle is supported; revised signed reports belong in Documents.");
                alert.initOwner(owner); alert.showAndWait(); return;
            }
            var fields = List.of(choice("vehicleId", "Vehicle", true, WorkflowChoices.vehicles(task.getValue())),
                    date("inspectionDate", "Inspection date", true), text("inspectorName", "Inspector", true),
                    text("inspectorRegistrationNo", "Inspector registration", false), date("signatureDate", "Signature date", false),
                    text("inspectionLocation", "Inspection location", true), flag("paintTransferFound", "Paint transfer found"),
                    text("paintTransferColour", "Transferred paint colour", false), text("paintTransferLocation", "Paint location", false),
                    text("scratchType", "Scratch type", false), text("scratchLocation", "Scratch location", false),
                    text("pointOfImpact", "Point of impact", true), text("steeringCondition", "Steering condition", false),
                    text("wheelsCondition", "Wheels condition", false), area("damageDescription", "Damage description", true),
                    area("findingsJson", "Additional findings", false));
            new CaptureDialog(owner, "Record mechanical inspection", fields, Map.of("inspectionDate", LocalDate.now()),
                    "One inspection per vehicle is supported. Original records remain; upload signed reports and their revisions as MECH_INSP_REPORT.")
                    .saveWith(values -> {
                        InvestigationFindings.encode(values, "findingsJson");
                        return api.createInspection(caseId, CaptureDialog.convert(values, InvestigationRequests.Mechanical.class),
                                auth.accessToken().orElse(null));
                    }, saved -> refresh.run(), ex -> logout(auth, nav));
        });
        task.setOnFailed(e -> { source.setDisable(false); failure(owner, task.getException(), auth, nav); });
        start(task);
    }

    static void treatment(Window owner, Button source, CaseApi cases, InvestigationApi api, AuthService auth,
                          Navigator nav, long caseId, Runnable refresh) {
        if (!Capabilities.from(auth).canWriteInvestigation()) return;
        Task<TreatmentChoices> task = new Task<>() {
            @Override protected TreatmentChoices call() throws Exception {
                String token = auth.accessToken().orElse(null);
                return new TreatmentChoices(cases.listPersons(caseId, token), cases.listStakeholders(caseId, token), api.listHospitals(token));
            }
        };
        source.setDisable(true);
        task.setOnSucceeded(e -> {
            source.setDisable(false); TreatmentChoices data = task.getValue();
            var fields = List.of(choice("personId", "Injured person", true,
                            WorkflowChoices.persons(data.persons(), data.roles(), Set.of("VICTIM", "CLAIMANT"))),
                    choice("hospitalId", "Hospital", false, data.hospitals().stream()
                            .map(h -> new CaptureDialog.Choice(h.id(), h.name())).toList()),
                    text("patientType", "Patient type", false), text("patientName", "Patient name on medical record", true),
                    integer("patientAge", "Age", false), text("gender", "Gender on medical record", false),
                    text("accidentRegisterNumber", "Accident register number", false), text("injurySeverity", "Recorded injury severity", true),
                    date("treatmentDate", "Treatment date", true), area("clinicalFindingsJson", "Clinical findings", false),
                    area("injuryHistory", "Injury history", false), area("injuryDetails", "Injury details", true),
                    text("doctorName", "Treating doctor", true), text("doctorRegistrationNo", "Doctor registration", false),
                    text("conditionAtAdmission", "Condition at admission", false), area("treatmentGiven", "Treatment given", true),
                    text("conditionAtDischarge", "Condition at discharge", false), area("dischargeAdvice", "Discharge advice", false),
                    area("remarks", "Remarks", false));
            new CaptureDialog(owner, "Record injury treatment", fields, Map.of("treatmentDate", LocalDate.now()),
                    "Select the person registered on this case. This creates a new treatment record; earlier records remain. "
                    + "Upload supporting medical records in Documents.")
                    .saveWith(values -> {
                        InvestigationFindings.encode(values, "clinicalFindingsJson");
                        return api.createTreatment(caseId, CaptureDialog.convert(values, InvestigationRequests.Treatment.class),
                                auth.accessToken().orElse(null));
                    }, saved -> refresh.run(), ex -> logout(auth, nav));
        });
        task.setOnFailed(e -> { source.setDisable(false); failure(owner, task.getException(), auth, nav); });
        start(task);
    }

    static void hospital(Window owner, InvestigationApi api, AuthService auth, Navigator nav, Runnable refresh) {
        if (!Capabilities.from(auth).canWriteInvestigation()) return;
        new CaptureDialog(owner, "Register hospital", List.of(text("name", "Hospital name", true),
                area("address", "Address", false), text("doctorName", "Doctor", false), flag("pmjayEmpanelled", "PM-JAY empanelled"),
                text("state", "State", false), text("district", "District", false), text("pincode", "Pincode", false)), Map.of(),
                "Creates a facility in the existing hospital register for selection on treatment records.")
                .saveWith(values -> api.createHospital(CaptureDialog.convert(values, InvestigationRequests.HospitalDetails.class),
                        auth.accessToken().orElse(null)), saved -> refresh.run(), ex -> logout(auth, nav));
    }
    private static void failure(Window owner, Throwable cause, AuthService auth, Navigator nav) {
        if (cause instanceof com.tribunaltrack.desktop.api.ApiException api && api.isUnauthorized()) { logout(auth, nav); return; }
        Alert alert = new Alert(Alert.AlertType.ERROR, cause instanceof com.tribunaltrack.desktop.api.ApiException api
                ? api.userMessage() : "Could not load capture choices. Please retry.");
        alert.initOwner(owner); alert.showAndWait();
    }
    private static void logout(AuthService auth, Navigator nav) { auth.invalidateSession(); nav.showLogin(); }
    private static void start(Task<?> task) { Thread worker = new Thread(task, "tribunaltrack-investigation-choices"); worker.setDaemon(true); worker.start(); }
    private record TreatmentChoices(List<PersonRecord> persons, List<StakeholderLink> roles, List<HospitalRecord> hospitals) {}
}

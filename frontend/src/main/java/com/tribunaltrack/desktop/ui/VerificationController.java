package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.cases.dto.VehicleRecord;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.investigation.dto.*;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.List;
import java.util.Map;
import static com.tribunaltrack.desktop.ui.CaptureDialog.Field.*;

/** Appends observed verification findings; no VAHAN or other external integration is assumed. */
public final class VerificationController {
    private final CaseApi cases;
    private final InvestigationApi api;
    private final AuthService auth;
    private final Navigator nav;
    private final long caseId;
    private List<VehicleRecord> vehicles = List.of();
    @FXML private TableView<VerificationRecord> verificationTable;
    @FXML private TableColumn<VerificationRecord,String> vehicleColumn, licenceColumn, licenceRemarksColumn, fitnessColumn, fitnessRemarksColumn;
    @FXML private Button addButton, refreshButton;
    @FXML private Label feedbackLabel;
    public VerificationController(CaseApi cases, InvestigationApi api, AuthService auth, Navigator nav, long caseId) {
        this.cases=cases; this.api=api; this.auth=auth; this.nav=nav; this.caseId=caseId;
    }
    @FXML private void initialize() {
        boolean write = Capabilities.from(auth).has("INVESTIGATION_VERIFY");
        addButton.setVisible(write); addButton.setManaged(write);
        vehicleColumn.setCellValueFactory(c -> value(vehicles.stream().filter(v -> v.id().equals(c.getValue().vehicleId()))
                .map(VehicleRecord::registrationNumber).findFirst().orElse("Unlinked")));
        licenceColumn.setCellValueFactory(c -> value(c.getValue().licenceVerified()));
        licenceRemarksColumn.setCellValueFactory(c -> value(c.getValue().licenceVerificationRemarks()));
        fitnessColumn.setCellValueFactory(c -> value(c.getValue().permitFitnessVerified()));
        fitnessRemarksColumn.setCellValueFactory(c -> value(c.getValue().permitFitnessRemarks()));
        refresh();
    }
    @FXML private void onRefresh() { refresh(); }
    void refresh() {
        addButton.setDisable(true); refreshButton.setDisable(true); feedbackLabel.setText("Loading verification findings…");
        Task<Loaded> task = new Task<>() {
            @Override protected Loaded call() throws Exception {
                String token=auth.accessToken().orElse(null);
                return new Loaded(api.listVerifications(caseId,token),cases.listVehicles(caseId,token));
            }
        };
        task.setOnSucceeded(e -> {
            vehicles=task.getValue().vehicles(); verificationTable.getItems().setAll(task.getValue().reports());
            addButton.setDisable(false); refreshButton.setDisable(false);
            feedbackLabel.setText(verificationTable.getItems().isEmpty() ? "No verification findings recorded." : "Verification records reloaded.");
        });
        task.setOnFailed(e -> {
            refreshButton.setDisable(false);
            if(task.getException() instanceof ApiException api && api.isUnauthorized()) { auth.invalidateSession();nav.showLogin(); }
            else feedbackLabel.setText(task.getException() instanceof ApiException api ? api.userMessage() : "Could not load verification records.");
        });
        Thread t=new Thread(task,"tribunaltrack-verification");t.setDaemon(true);t.start();
    }
    @FXML private void onAdd() {
        if(!Capabilities.from(auth).has("INVESTIGATION_VERIFY")) return;
        var fields=List.of(choice("vehicleId","Vehicle",true,WorkflowChoices.vehicles(vehicles)),
                flag("licenceVerified","Licence verified"),area("licenceVerificationRemarks","Licence verification source and findings",true),
                flag("licenceSuspendedCancelled","Licence suspended / cancelled"),area("licenceSuspensionDetails","Suspension details",false),
                flag("driverInjured","Driver injured"),area("driverInjuryDetails","Driver injury details",false),
                text("vehicleDrivenBy","Person driving",false),flag("driverUnderInfluence","Under influence"),
                area("influenceDetails","Scientific report details",false),flag("driverPreviouslyInvolved","Prior case involvement"),
                area("priorCaseDetails","Prior FIR / MACT details",false),flag("permitFitnessVerified","Permit and fitness verified"),
                area("permitFitnessRemarks","Permit / fitness source and findings",true),flag("ownerReportedToInsurer","Owner reported to insurer"),
                date("ownerReportedDate","Reported date",false),area("injuryDetails","Other findings",false));
        new CaptureDialog(refreshButton.getScene().getWindow(),"Record verification findings",fields,Map.of(),
                "Record checks actually performed and their sources. Upload supporting evidence in Documents. "
                + "This app does not perform external VAHAN verification; earlier reports remain.")
                .saveWith(v -> api.createVerification(caseId,CaptureDialog.convert(v,InvestigationRequests.Verification.class),auth.accessToken().orElse(null)),
                        saved -> refresh(),ex -> {auth.invalidateSession();nav.showLogin();});
    }
    private static SimpleStringProperty value(Object v) {return new SimpleStringProperty(v==null?"Not recorded":v.toString());}
    private record Loaded(List<VerificationRecord> reports,List<VehicleRecord> vehicles) {}
}

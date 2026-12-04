package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.cases.dto.*;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.List;

/** Case policy register. Read scope and all writes remain controlled by InsuranceService. */
public final class InsuranceController {
    private final CaseApi api;
    private final AuthService auth;
    private final Navigator navigator;
    private final long caseId;
    private List<VehicleRecord> vehicles = List.of();
    private boolean ready;
    private LoadState state;
    @FXML private Button addButton, editButton, refreshButton, retryButton;
    @FXML private TableView<InsurancePolicyRecord> policyTable;
    @FXML private TableColumn<InsurancePolicyRecord, String> numberColumn, insurerColumn, periodColumn, vehicleColumn;
    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle, stateMessage;

    public InsuranceController(CaseApi api, AuthService auth, Navigator navigator, long caseId) {
        this.api = api; this.auth = auth; this.navigator = navigator; this.caseId = caseId;
    }
    @FXML private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);
        numberColumn.setCellValueFactory(c -> text(c.getValue().policyNumber()));
        insurerColumn.setCellValueFactory(c -> text(c.getValue().insurerName()));
        periodColumn.setCellValueFactory(c -> text(c.getValue().period()));
        vehicleColumn.setCellValueFactory(c -> text(vehicles.stream()
                .filter(v -> v.id().equals(c.getValue().vehicleId())).map(VehicleRecord::registrationNumber)
                .findFirst().orElse("Unlinked")));
        Capabilities caps = Capabilities.from(auth);
        addButton.setVisible(caps.canCreateInsurance()); addButton.setManaged(caps.canCreateInsurance());
        editButton.setVisible(caps.canUpdateInsurance()); editButton.setManaged(caps.canUpdateInsurance());
        policyTable.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> actions());
        refresh();
    }
    @FXML private void onRefresh() { refresh(); }
    @FXML private void onRetry() { refresh(); }
    @FXML private void onAdd() { capture(null); }
    @FXML private void onEdit() { capture(policyTable.getSelectionModel().getSelectedItem()); }
    private void actions() {
        addButton.setDisable(!ready);
        editButton.setDisable(!ready || policyTable.getSelectionModel().getSelectedItem() == null);
    }
    void refresh() {
        ready = false; actions(); refreshButton.setDisable(true);
        state.showLoading("Loading case policies…");
        Task<Loaded> task = new Task<>() {
            @Override protected Loaded call() throws Exception {
                String token = auth.accessToken().orElse(null);
                return new Loaded(api.listInsurancePolicies(caseId, token), api.listVehicles(caseId, token));
            }
        };
        task.setOnSucceeded(e -> {
            vehicles = task.getValue().vehicles(); policyTable.getItems().setAll(task.getValue().policies());
            ready = true; actions(); refreshButton.setDisable(false);
            if (policyTable.getItems().isEmpty()) state.showMessage("No policies recorded",
                    "Add the policy for the involved vehicle, then assign the insurer from Parties.", false);
            else state.hide();
        });
        task.setOnFailed(e -> {
            refreshButton.setDisable(false);
            if (task.getException() instanceof ApiException api && api.isUnauthorized()) {
                auth.invalidateSession(); navigator.showLogin();
            } else state.showMessage("Could not load policies", task.getException() instanceof ApiException api
                    ? api.userMessage() : "Could not load. Please retry.", true);
        });
        Thread worker = new Thread(task, "tribunaltrack-insurance"); worker.setDaemon(true); worker.start();
    }
    private void capture(InsurancePolicyRecord policy) {
        Capabilities caps = Capabilities.from(auth);
        if (!ready || (policy == null ? !caps.canCreateInsurance() : !caps.canUpdateInsurance())) return;
        var fields = List.of(CaptureDialog.Field.text("policyNumber", "Policy number", true),
                CaptureDialog.Field.choice("vehicleId", "Insured vehicle", false, WorkflowChoices.vehicles(vehicles)),
                CaptureDialog.Field.text("period", "Coverage period", true),
                CaptureDialog.Field.text("insurerName", "Insurance company", true),
                CaptureDialog.Field.area("insurerAddress", "Insurer address", false));
        new CaptureDialog(policyTable.getScene().getWindow(), policy == null ? "Add policy" : "Update policy",
                fields, CaptureDialog.snapshot(policy), "Record the period as shown on the policy. "
                + "This records policy particulars; it does not determine coverage or liability.")
                .saveWith(values -> api.savePolicy(caseId, policy == null ? null : policy.id(),
                                CaptureDialog.convert(values, PolicyDetails.class), auth.accessToken().orElse(null)),
                        saved -> refresh(), cause -> { auth.invalidateSession(); navigator.showLogin(); });
    }
    private static SimpleStringProperty text(String value) { return new SimpleStringProperty(value == null ? "—" : value); }
    private record Loaded(List<InsurancePolicyRecord> policies, List<VehicleRecord> vehicles) {}
}

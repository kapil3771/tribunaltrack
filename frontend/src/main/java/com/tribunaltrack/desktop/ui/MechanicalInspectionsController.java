package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.investigation.dto.MechanicalInspectionRecord;
import com.tribunaltrack.desktop.auth.AuthService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Mechanical Inspections section of the case detail. Loads the case's inspection
 * records (a collection) and displays every field returned by the backend.
 */
public final class MechanicalInspectionsController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final InvestigationApi investigationApi;
    private final com.tribunaltrack.desktop.api.cases.CaseApi caseApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState state;

    @FXML private Button refreshButton;
    @FXML private Button addButton;
    @FXML private TableView<MechanicalInspectionRecord> inspectionTable;
    @FXML private TableColumn<MechanicalInspectionRecord, String> idColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> vehicleColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> inspectionDateColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> inspectorColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> inspectorRegColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> signatureDateColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> locationColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> paintFoundColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> paintColourColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> paintLocationColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> scratchTypeColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> scratchLocationColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> pointOfImpactColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> steeringColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> wheelsColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> damageColumn;
    @FXML private TableColumn<MechanicalInspectionRecord, String> findingsColumn;
    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public MechanicalInspectionsController(InvestigationApi investigationApi, com.tribunaltrack.desktop.api.cases.CaseApi caseApi, AuthService authService,
                                           Navigator navigator, long caseId) {
        this.investigationApi = investigationApi;
        this.caseApi = caseApi;
        this.authService = authService;
        this.navigator = navigator;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);
        boolean writable = com.tribunaltrack.desktop.auth.Capabilities.from(authService).canWriteInvestigation();
        addButton.setVisible(writable); addButton.setManaged(writable);

        idColumn.setCellValueFactory(c -> text(str(c.getValue().id())));
        vehicleColumn.setCellValueFactory(c -> text(str(c.getValue().vehicleId())));
        inspectionDateColumn.setCellValueFactory(c -> text(date(c.getValue().inspectionDate())));
        inspectorColumn.setCellValueFactory(c -> text(c.getValue().inspectorName()));
        inspectorRegColumn.setCellValueFactory(c -> text(c.getValue().inspectorRegistrationNo()));
        signatureDateColumn.setCellValueFactory(c -> text(date(c.getValue().signatureDate())));
        locationColumn.setCellValueFactory(c -> text(c.getValue().inspectionLocation()));
        paintFoundColumn.setCellValueFactory(c -> text(flag(c.getValue().paintTransferFound())));
        paintColourColumn.setCellValueFactory(c -> text(c.getValue().paintTransferColour()));
        paintLocationColumn.setCellValueFactory(c -> text(c.getValue().paintTransferLocation()));
        scratchTypeColumn.setCellValueFactory(c -> text(c.getValue().scratchType()));
        scratchLocationColumn.setCellValueFactory(c -> text(c.getValue().scratchLocation()));
        pointOfImpactColumn.setCellValueFactory(c -> text(c.getValue().pointOfImpact()));
        steeringColumn.setCellValueFactory(c -> text(c.getValue().steeringCondition()));
        wheelsColumn.setCellValueFactory(c -> text(c.getValue().wheelsCondition()));
        damageColumn.setCellValueFactory(c -> text(c.getValue().damageDescription()));
        findingsColumn.setCellValueFactory(c -> text(InvestigationFindings.display(c.getValue().findingsJson())));

        load();
    }

    @FXML
    private void onRefresh() {
        load();
    }

    @FXML
    private void onRetry() {
        load();
    }

    void refresh() {
        load();
    }

    @FXML private void onAdd() {
        InvestigationCapture.inspection(refreshButton.getScene().getWindow(), addButton, caseApi,
                investigationApi, authService, navigator, caseId, this::load);
    }

    private void load() {
        state.showLoading("Loading mechanical inspections…");
        inspectionTable.setVisible(false);
        inspectionTable.setManaged(false);
        refreshButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<List<MechanicalInspectionRecord>> task = new Task<>() {
            @Override
            protected List<MechanicalInspectionRecord> call() throws Exception {
                return investigationApi.listMechanicalInspections(caseId, token);
            }
        };
        task.setOnSucceeded(event -> {
            refreshButton.setDisable(false);
            List<MechanicalInspectionRecord> rows = task.getValue();
            inspectionTable.setItems(FXCollections.observableArrayList(rows));
            if (rows.isEmpty()) {
                state.showMessage("No mechanical inspections recorded",
                        "No vehicle mechanical inspections have been recorded for this case yet.", false);
            } else {
                state.hide();
                inspectionTable.setVisible(true);
                inspectionTable.setManaged(true);
            }
        });
        task.setOnFailed(event -> {
            refreshButton.setDisable(false);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            String message = cause instanceof ApiException api
                    ? api.userMessage()
                    : "An unexpected error occurred. Please try again.";
            state.showMessage("Could not load mechanical inspections", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-mechanical-inspections");
        worker.setDaemon(true);
        worker.start();
    }

    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String date(LocalDate value) {
        return value == null ? null : DATE.format(value);
    }

    private static String flag(Boolean value) {
        return value == null ? null : (value ? "Yes" : "No");
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }
}

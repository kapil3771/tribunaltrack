package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.investigation.dto.TreatmentRecordDto;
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
 * Read-only Treatments section of the case detail. Loads the case's treatment records (a
 * collection) and displays every field returned by the backend.
 */
public final class TreatmentsController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final InvestigationApi investigationApi;
    private final com.tribunaltrack.desktop.api.cases.CaseApi caseApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState state;

    @FXML private Button refreshButton;
    @FXML private Button addButton;
    @FXML private Button hospitalButton;
    @FXML private TableView<TreatmentRecordDto> treatmentTable;
    @FXML private TableColumn<TreatmentRecordDto, String> idColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> personColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> hospitalColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> patientTypeColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> patientNameColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> patientAgeColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> genderColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> accidentRegisterColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> injurySeverityColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> treatmentDateColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> doctorColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> doctorRegColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> admissionColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> treatmentGivenColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> dischargeColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> dischargeAdviceColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> injuryHistoryColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> injuryDetailsColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> clinicalFindingsColumn;
    @FXML private TableColumn<TreatmentRecordDto, String> remarksColumn;
    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public TreatmentsController(InvestigationApi investigationApi, com.tribunaltrack.desktop.api.cases.CaseApi caseApi, AuthService authService,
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
        hospitalButton.setVisible(writable); hospitalButton.setManaged(writable);

        idColumn.setCellValueFactory(c -> text(str(c.getValue().id())));
        personColumn.setCellValueFactory(c -> text(str(c.getValue().personId())));
        hospitalColumn.setCellValueFactory(c -> text(str(c.getValue().hospitalId())));
        patientTypeColumn.setCellValueFactory(c -> text(c.getValue().patientType()));
        patientNameColumn.setCellValueFactory(c -> text(c.getValue().patientName()));
        patientAgeColumn.setCellValueFactory(c -> text(str(c.getValue().patientAge())));
        genderColumn.setCellValueFactory(c -> text(c.getValue().gender()));
        accidentRegisterColumn.setCellValueFactory(c -> text(c.getValue().accidentRegisterNumber()));
        injurySeverityColumn.setCellValueFactory(c -> text(c.getValue().injurySeverity()));
        treatmentDateColumn.setCellValueFactory(c -> text(date(c.getValue().treatmentDate())));
        doctorColumn.setCellValueFactory(c -> text(c.getValue().doctorName()));
        doctorRegColumn.setCellValueFactory(c -> text(c.getValue().doctorRegistrationNo()));
        admissionColumn.setCellValueFactory(c -> text(c.getValue().conditionAtAdmission()));
        treatmentGivenColumn.setCellValueFactory(c -> text(c.getValue().treatmentGiven()));
        dischargeColumn.setCellValueFactory(c -> text(c.getValue().conditionAtDischarge()));
        dischargeAdviceColumn.setCellValueFactory(c -> text(c.getValue().dischargeAdvice()));
        injuryHistoryColumn.setCellValueFactory(c -> text(c.getValue().injuryHistory()));
        injuryDetailsColumn.setCellValueFactory(c -> text(c.getValue().injuryDetails()));
        clinicalFindingsColumn.setCellValueFactory(c -> text(InvestigationFindings.display(c.getValue().clinicalFindingsJson())));
        remarksColumn.setCellValueFactory(c -> text(c.getValue().remarks()));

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
        InvestigationCapture.treatment(refreshButton.getScene().getWindow(), addButton, caseApi,
                investigationApi, authService, navigator, caseId, this::load);
    }
    @FXML private void onHospital() {
        InvestigationCapture.hospital(refreshButton.getScene().getWindow(), investigationApi,
                authService, navigator, this::load);
    }

    private void load() {
        state.showLoading("Loading treatment records…");
        treatmentTable.setVisible(false);
        treatmentTable.setManaged(false);
        refreshButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<List<TreatmentRecordDto>> task = new Task<>() {
            @Override
            protected List<TreatmentRecordDto> call() throws Exception {
                return investigationApi.listTreatments(caseId, token);
            }
        };
        task.setOnSucceeded(event -> {
            refreshButton.setDisable(false);
            List<TreatmentRecordDto> rows = task.getValue();
            treatmentTable.setItems(FXCollections.observableArrayList(rows));
            if (rows.isEmpty()) {
                state.showMessage("No treatment records",
                        "No treatment records have been recorded for this case yet.", false);
            } else {
                state.hide();
                treatmentTable.setVisible(true);
                treatmentTable.setManaged(true);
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
            state.showMessage("Could not load treatment records", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-treatments");
        worker.setDaemon(true);
        worker.start();
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String date(LocalDate value) {
        return value == null ? null : DATE.format(value);
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }
}

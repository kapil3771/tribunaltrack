package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.investigation.dto.AccidentDetailRecord;
import com.tribunaltrack.desktop.auth.AuthService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;

import java.util.Optional;

/**
 * Read-only Accident Details section of the case detail. Loads the case's accident
 * circumstances from the backend; an absent record (HTTP 404) is shown as an empty state.
 */
public final class AccidentDetailsController {

    private final InvestigationApi investigationApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState state;

    @FXML private Button refreshButton;
    @FXML private Button editButton;
    private AccidentDetailRecord current;
    @FXML private VBox detailPane;

    @FXML private Label idValue;
    @FXML private Label severityValue;
    @FXML private Label collisionTypeValue;
    @FXML private Label collisionNatureValue;
    @FXML private Label weatherValue;
    @FXML private Label lightValue;
    @FXML private Label visibilityValue;
    @FXML private Label spotValue;
    @FXML private Label roadClassValue;
    @FXML private Label localBodyValue;
    @FXML private Label load1Value;
    @FXML private Label load2Value;
    @FXML private Label observationValue;

    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public AccidentDetailsController(InvestigationApi investigationApi, AuthService authService,
                                     Navigator navigator, long caseId) {
        this.investigationApi = investigationApi;
        this.authService = authService;
        this.navigator = navigator;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);
        boolean writable = com.tribunaltrack.desktop.auth.Capabilities.from(authService).canWriteInvestigation();
        editButton.setVisible(writable); editButton.setManaged(writable);
        load();
    }

    @FXML private void onEdit() {
        InvestigationCapture.accident(refreshButton.getScene().getWindow(), investigationApi, authService,
                navigator, caseId, current, this::load);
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

    private void load() {
        state.showLoading("Loading accident details…");
        detailPane.setVisible(false);
        detailPane.setManaged(false);
        refreshButton.setDisable(true);
        editButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<Optional<AccidentDetailRecord>> task = new Task<>() {
            @Override
            protected Optional<AccidentDetailRecord> call() throws Exception {
                return investigationApi.getAccidentDetails(caseId, token);
            }
        };
        task.setOnSucceeded(event -> {
            refreshButton.setDisable(false);
            Optional<AccidentDetailRecord> record = task.getValue();
            current = record.orElse(null);
            editButton.setDisable(false);
            if (record.isEmpty()) {
                state.showMessage("No accident details recorded",
                        "The investigation has not recorded accident circumstances for this case yet.", false);
            } else {
                render(record.get());
                state.hide();
                detailPane.setVisible(true);
                detailPane.setManaged(true);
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
            state.showMessage("Could not load accident details", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-accident-details");
        worker.setDaemon(true);
        worker.start();
    }

    private void render(AccidentDetailRecord record) {
        idValue.setText(text(record.id() == null ? null : String.valueOf(record.id())));
        severityValue.setText(text(record.severity()));
        collisionTypeValue.setText(text(record.collisionType()));
        collisionNatureValue.setText(text(record.collisionNature()));
        weatherValue.setText(text(record.weatherCondition()));
        lightValue.setText(text(record.lightCondition()));
        visibilityValue.setText(text(record.visibility()));
        spotValue.setText(text(record.accidentSpot()));
        roadClassValue.setText(text(record.roadClassification()));
        localBodyValue.setText(text(record.localBody()));
        load1Value.setText(text(record.loadCondition1()));
        load2Value.setText(text(record.loadCondition2()));
        observationValue.setText(text(record.initialObservation()));
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}

package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.forms.FormCopyApi;
import com.tribunaltrack.desktop.api.forms.dto.CopyRecord;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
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
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Received statutory form copies inbox. Lists only the copies addressed to the authenticated
 * recipient ({@code GET /api/v1/copies/me}) and lets the recipient acknowledge their own copies.
 * PDF opening uses the copy-scoped endpoint and grants no general form or case access.
 */
public final class ReceivedCopiesController {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    private final FormCopyApi formCopyApi;
    private final AuthService authService;
    private final Navigator navigator;

    private LoadState state;
    private boolean busy;

    @FXML private Label feedbackLabel;
    @FXML private ProgressIndicator busyIndicator;
    @FXML private Button refreshButton;
    @FXML private Button acknowledgeButton;
    @FXML private Button openPdfButton;
    @FXML private TableView<CopyRecord> copyTable;
    @FXML private TableColumn<CopyRecord, String> formNumberColumn;
    @FXML private TableColumn<CopyRecord, String> caseReferenceColumn;
    @FXML private TableColumn<CopyRecord, String> submittedByColumn;
    @FXML private TableColumn<CopyRecord, String> recipientColumn;
    @FXML private TableColumn<CopyRecord, String> statusColumn;
    @FXML private TableColumn<CopyRecord, String> deliveredColumn;
    @FXML private TableColumn<CopyRecord, String> acknowledgedColumn;
    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public ReceivedCopiesController(FormCopyApi formCopyApi, AuthService authService,
                                    Navigator navigator) {
        this.formCopyApi = formCopyApi;
        this.authService = authService;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);
        formNumberColumn.setCellValueFactory(c -> text(c.getValue().formNumber()));
        caseReferenceColumn.setCellValueFactory(c -> text(c.getValue().caseReference()));
        submittedByColumn.setCellValueFactory(c -> text(userRef(c.getValue().submittedBy())));
        recipientColumn.setCellValueFactory(c -> text(c.getValue().recipientLabel()));
        statusColumn.setCellValueFactory(c -> text(c.getValue().status()));
        deliveredColumn.setCellValueFactory(c -> text(dateTime(c.getValue().deliveredAt())));
        acknowledgedColumn.setCellValueFactory(c -> text(dateTime(c.getValue().acknowledgedAt())));

        copyTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> updateSelectionState());
        updateSelectionState();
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

    private void load() {
        state.showLoading("Loading received copies…");
        copyTable.setVisible(false);
        copyTable.setManaged(false);
        refreshButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<List<CopyRecord>> task = new Task<>() {
            @Override
            protected List<CopyRecord> call() throws Exception {
                return formCopyApi.listMine(token);
            }
        };
        task.setOnSucceeded(event -> {
            refreshButton.setDisable(false);
            List<CopyRecord> rows = task.getValue();
            if (rows.isEmpty()) {
                copyTable.setItems(FXCollections.observableArrayList());
                copyTable.setVisible(false);
                copyTable.setManaged(false);
                state.showMessage("No received copies",
                        "No statutory form copies have been addressed to you.", false);
            } else {
                state.hide();
                copyTable.setItems(FXCollections.observableArrayList(rows));
                copyTable.setVisible(true);
                copyTable.setManaged(true);
            }
            updateSelectionState();
            focusCopy();
        });
        task.setOnFailed(event -> {
            refreshButton.setDisable(false);
            fail(task.getException(), "Could not load received copies");
        });

        start(task, "tribunaltrack-received-copies");
    }

    private Long pendingCopyId;
    void refresh() { load(); }
    void openRecord(Long id) { pendingCopyId = id; focusCopy(); }
    private void focusCopy() {
        if (pendingCopyId == null) return;
        copyTable.getItems().stream().filter(c -> pendingCopyId.equals(c.id())).findFirst().ifPresent(c -> {
            copyTable.getSelectionModel().select(c); copyTable.scrollTo(c); pendingCopyId = null;
        });
    }

    @FXML
    private void onAcknowledge() {
        CopyRecord copy = copyTable.getSelectionModel().getSelectedItem();
        if (copy == null) {
            error("Select a copy first.");
            return;
        }
        if (isAcknowledged(copy)) {
            error("This copy has already been acknowledged.");
            return;
        }
        setBusy(true, "Acknowledging copy…");
        String token = authService.accessToken().orElse(null);
        Task<CopyRecord> task = new Task<>() {
            @Override
            protected CopyRecord call() throws Exception {
                return formCopyApi.acknowledge(copy.id(), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            info("Copy " + copy.id() + " acknowledged.");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), "Could not acknowledge copy");
        });
        start(task, "tribunaltrack-copy-acknowledge");
    }

    @FXML
    private void onOpenPdf() {
        CopyRecord copy = copyTable.getSelectionModel().getSelectedItem();
        if (copy == null || copy.formSubmissionId() == null) {
            error("Select a copy first.");
            return;
        }
        FileChooser save = new FileChooser();
        save.setTitle("Save received copy PDF");
        save.setInitialFileName("form-" + (copy.formNumber() == null ? "copy" : copy.formNumber())
                + "-" + copy.formSubmissionId() + ".pdf");
        save.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF document", "*.pdf"));
        Window window = copyTable.getScene() == null ? null : copyTable.getScene().getWindow();
        File target = save.showSaveDialog(window);
        if (target == null) {
            return;
        }
        setBusy(true, "Downloading copy PDF…");
        String token = authService.accessToken().orElse(null);
        Task<DownloadedFile> task = new Task<>() {
            @Override
            protected DownloadedFile call() throws Exception {
                return formCopyApi.getPdf(copy.id(), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            try {
                AtomicFiles.writeAtomically(target.toPath(), task.getValue().content());
                info("Saved copy PDF to " + target.getName() + ".");
            } catch (IOException e) {
                error("Downloaded but could not write file: " + e.getMessage());
            }
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), "Could not download copy PDF");
        });
        start(task, "tribunaltrack-copy-pdf");
    }

    private void fail(Throwable cause, String context) {
        if (cause instanceof ApiException api && api.isUnauthorized()) {
            authService.invalidateSession();
            navigator.showLogin();
            return;
        }
        String message;
        if (cause instanceof ApiException api) {
            if (api.statusCode() == 403) {
                message = "You are not authorized to access this copy. Only its named recipient may open it.";
            } else {
                message = api.userMessage();
            }
        } else {
            message = "An unexpected error occurred. Please try again.";
        }
        error(context + ": " + message);
        state.showMessage(context, message, true);
    }

    private void updateSelectionState() {
        CopyRecord selected = copyTable.getSelectionModel().getSelectedItem();
        boolean hasSelection = selected != null;
        boolean delivered = hasSelection && "DELIVERED".equalsIgnoreCase(selected.status());
        boolean downloadable = delivered || (hasSelection && isAcknowledged(selected));
        refreshButton.setDisable(busy);
        openPdfButton.setDisable(busy || !downloadable
                || !Capabilities.from(authService).canReadFormPdf());
        acknowledgeButton.setDisable(busy || !delivered);
    }

    private static boolean isAcknowledged(CopyRecord copy) {
        return copy.acknowledgedAt() != null
                || "ACKNOWLEDGED".equalsIgnoreCase(copy.status());
    }

    private void setBusy(boolean value, String message) {
        busy = value;
        busyIndicator.setVisible(value);
        busyIndicator.setManaged(value);
        updateSelectionState();
        if (value && message != null) {
            info(message);
        }
    }

    private void info(String message) {
        reportStatus("info", message);
    }

    private void error(String message) {
        reportStatus("error", message);
    }

    private void reportStatus(String kind, String message) {
        feedbackLabel.setText(message);
        feedbackLabel.getStyleClass().setAll("status-label", "status-" + kind);
        feedbackLabel.setVisible(true);
        feedbackLabel.setManaged(true);
    }

    private static void start(Task<?> task, String name) {
        Thread worker = new Thread(task, name);
        worker.setDaemon(true);
        worker.start();
    }

    private static String userRef(Long userId) {
        return userId == null ? null : "User #" + userId;
    }

    private static String dateTime(Instant value) {
        return value == null ? null : DATE_TIME.format(value);
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }
}

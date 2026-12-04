package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.forms.FormApi;
import com.tribunaltrack.desktop.api.forms.FormCopyApi;
import com.tribunaltrack.desktop.api.forms.FormPayload;
import com.tribunaltrack.desktop.api.forms.InvalidFormPayloadException;
import com.tribunaltrack.desktop.api.forms.dto.CopyRecord;
import com.tribunaltrack.desktop.api.forms.dto.CreateCopyRequest;
import com.tribunaltrack.desktop.api.forms.dto.FormRecord;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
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
import java.util.Map;

/**
 * Statutory-forms section of the case workspace: list submissions, inspect a submission's
 * metadata ({@code GET /api/v1/forms/{id}}), submit a form with a free-form JSON payload, and
 * save the server-rendered PDF. The backend does not expose submission payloads, so only the
 * documented metadata is shown; all payload/prerequisite validation stays server-side.
 */
public final class FormsController {

    /** Statutory Annexure XIII form numbers, mirroring {@code forms.domain.vo.FormNumber}. */
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    private final FormApi formApi;
    private final FormCopyApi formCopyApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState listState;
    private LoadState detailState;
    private LoadState copiesState;
    private boolean busy;
    private boolean canSubmitForms;
    private boolean canSavePdf;
    private boolean canReadCopies;
    private boolean canManageCopies;
    private List<String> submittableForms = List.of();

    @FXML private Label feedbackLabel;
    @FXML private ProgressIndicator busyIndicator;
    @FXML private Button submitButton;
    @FXML private Button legacySubmitButton;
    @FXML private Button viewContentButton;
    @FXML private Button refreshFormsButton;
    @FXML private Button savePdfButton;

    @FXML private VBox copiesSection;
    @FXML private Button routeCopyButton;
    @FXML private Button acknowledgeCopyButton;
    @FXML private Button refreshCopiesButton;
    @FXML private TableView<CopyRecord> copyTable;
    @FXML private TableColumn<CopyRecord, String> copyKindColumn;
    @FXML private TableColumn<CopyRecord, String> copyRecipientColumn;
    @FXML private TableColumn<CopyRecord, String> copyStatusColumn;
    @FXML private TableColumn<CopyRecord, String> copyDeliveredColumn;
    @FXML private TableColumn<CopyRecord, String> copyAcknowledgedColumn;
    @FXML private VBox copiesStatePane;
    @FXML private ProgressIndicator copiesSpinner;
    @FXML private Label copiesStateTitle;
    @FXML private Label copiesStateMessage;
    @FXML private Button copiesRetryButton;

    @FXML private TableView<FormRecord> formTable;
    @FXML private TableColumn<FormRecord, String> submissionIdColumn;
    @FXML private TableColumn<FormRecord, String> formNumberColumn;
    @FXML private TableColumn<FormRecord, String> statusColumn;
    @FXML private TableColumn<FormRecord, String> submittedByColumn;
    @FXML private TableColumn<FormRecord, String> submittedAtColumn;
    @FXML private TableColumn<FormRecord, String> lockedAtColumn;
    @FXML private TableColumn<FormRecord, String> policyColumn;
    @FXML private VBox listStatePane;
    @FXML private ProgressIndicator listSpinner;
    @FXML private Label listStateTitle;
    @FXML private Label listStateMessage;
    @FXML private Button listRetryButton;

    @FXML private VBox detailPane;
    @FXML private Label detailIdValue;
    @FXML private Label detailFormNumberValue;
    @FXML private Label detailStatusValue;
    @FXML private Label detailSubmittedByValue;
    @FXML private Label detailSubmittedAtValue;
    @FXML private Label detailLockedAtValue;
    @FXML private Label detailPolicyValue;
    @FXML private VBox detailStatePane;
    @FXML private ProgressIndicator detailSpinner;
    @FXML private Label detailStateTitle;
    @FXML private Label detailStateMessage;
    @FXML private Button detailRetryButton;

    public FormsController(FormApi formApi, FormCopyApi formCopyApi, AuthService authService,
                           Navigator navigator, long caseId) {
        this.formApi = formApi;
        this.formCopyApi = formCopyApi;
        this.authService = authService;
        this.navigator = navigator;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        listState = new LoadState(listStatePane, listSpinner, listStateTitle, listStateMessage, listRetryButton);
        detailState = new LoadState(detailStatePane, detailSpinner, detailStateTitle, detailStateMessage,
                detailRetryButton);
        copiesState = new LoadState(copiesStatePane, copiesSpinner, copiesStateTitle, copiesStateMessage,
                copiesRetryButton);

        Capabilities capabilities = Capabilities.from(authService);
        canSubmitForms = capabilities.canSubmitForms();
        legacySubmitButton.setVisible(canSubmitForms); legacySubmitButton.setManaged(canSubmitForms);
        canSavePdf = capabilities.canReadFormPdf();
        canReadCopies = capabilities.canReadFormCopies();
        canManageCopies = capabilities.canManageFormCopies();
        submittableForms = canSubmitForms
                ? FormEligibility.submittableFormNumbers(currentRole())
                : List.of();

        buildColumns();
        buildCopyColumns();
        applyCopyVisibility();

        formTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> loadDetail(selected));
        copyTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> updateSelectionState());
        updateSelectionState();

        detailPane.setVisible(false);
        detailPane.setManaged(false);
        detailState.showMessage("No submission selected",
                "Select a submission to inspect its recorded metadata.", false);

        listState.showLoading("Loading forms…");
        loadForms(null);
    }

    private String currentRole() {
        return authService.currentSession().map(s -> s.user().role()).orElse(null);
    }

    private Long pendingSubmissionId;
    private String preferredForm;
    void openRecord(Long id, String formNumber) {
        pendingSubmissionId = id; preferredForm = formNumber;
        if (id != null) selectForm(id);
        else if (formNumber != null) info("Selected work: Form " + formNumber + ". Use guided capture; current prerequisites are rechecked.");
    }

    private void applyCopyVisibility() {
        copiesSection.setVisible(canReadCopies);
        copiesSection.setManaged(canReadCopies);
        routeCopyButton.setVisible(canManageCopies);
        routeCopyButton.setManaged(canManageCopies);
        if (!canReadCopies) {
            return;
        }
        copiesState.showMessage("No submission selected",
                "Select a submission to view its statutory copies.", false);
    }

    private void buildColumns() {
        submissionIdColumn.setCellValueFactory(c -> text(str(c.getValue().id())));
        formNumberColumn.setCellValueFactory(c -> text(c.getValue().formNumber()));
        statusColumn.setCellValueFactory(c -> text(c.getValue().status()));
        submittedByColumn.setCellValueFactory(c -> text(str(c.getValue().submittedBy())));
        submittedAtColumn.setCellValueFactory(c -> text(dateTime(c.getValue().submittedAt())));
        lockedAtColumn.setCellValueFactory(c -> text(dateTime(c.getValue().lockedAt())));
        policyColumn.setCellValueFactory(c -> text(str(c.getValue().insurancePolicyId())));
    }

    private void buildCopyColumns() {
        copyKindColumn.setCellValueFactory(c -> text(str(c.getValue().recipientKind())));
        copyRecipientColumn.setCellValueFactory(c -> text(str(c.getValue().recipientLabel())));
        copyStatusColumn.setCellValueFactory(c -> text(c.getValue().status()));
        copyDeliveredColumn.setCellValueFactory(c -> text(dateTime(c.getValue().deliveredAt())));
        copyAcknowledgedColumn.setCellValueFactory(c -> text(dateTime(c.getValue().acknowledgedAt())));
    }

    // ---------- listing ----------

    @FXML
    private void onRefreshForms() {
        FormRecord selected = formTable.getSelectionModel().getSelectedItem();
        loadForms(selected == null ? null : selected.id());
    }

    @FXML
    private void onRetryForms() {
        onRefreshForms();
    }

    @FXML
    private void onRetryDetail() {
        loadDetail(formTable.getSelectionModel().getSelectedItem());
    }

    /** Reloads the submission list, preserving the current selection where possible. */
    void refresh() {
        onRefreshForms();
    }

    private void loadForms(Long selectIdAfterLoad) {
        listState.showLoading("Loading forms…");
        formTable.setVisible(false);
        formTable.setManaged(false);
        refreshFormsButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<List<FormRecord>> task = new Task<>() {
            @Override
            protected List<FormRecord> call() throws Exception {
                return formApi.listForms(caseId, token);
            }
        };
        task.setOnSucceeded(event -> {
            refreshFormsButton.setDisable(false);
            List<FormRecord> rows = task.getValue();
            formTable.setItems(FXCollections.observableArrayList(rows));
            if (rows.isEmpty()) {
                listState.showMessage("No forms submitted",
                        "No statutory forms have been submitted for this case yet.", false);
                formTable.setVisible(false);
                formTable.setManaged(false);
                detailPane.setVisible(false);
                detailPane.setManaged(false);
                detailState.showMessage("No submission selected",
                        "Select a submission to inspect its recorded metadata.", false);
                clearCopies();
            } else {
                listState.hide();
                formTable.setVisible(true);
                formTable.setManaged(true);
            }
            updateSelectionState();
            Long target = pendingSubmissionId == null ? selectIdAfterLoad : pendingSubmissionId;
            if (target != null) {
                selectForm(target);
                pendingSubmissionId = null;
            }
        });
        task.setOnFailed(event -> {
            refreshFormsButton.setDisable(false);
            fail(task.getException(), listState, "Could not load forms");
        });

        start(task, "tribunaltrack-forms-list");
    }

    private void loadDetail(FormRecord record) {
        if (record == null) {
            detailPane.setVisible(false);
            detailPane.setManaged(false);
            detailState.showMessage("No submission selected",
                    "Select a submission to inspect its recorded metadata.", false);
            clearCopies();
            updateSelectionState();
            return;
        }
        detailState.showLoading("Loading submission…");
        detailPane.setVisible(false);
        detailPane.setManaged(false);
        String token = authService.accessToken().orElse(null);

        Task<FormRecord> task = new Task<>() {
            @Override
            protected FormRecord call() throws Exception {
                return formApi.getForm(record.id(), token);
            }
        };
        task.setOnSucceeded(event -> {
            FormRecord loaded = task.getValue();
            detailIdValue.setText(str(loaded.id()));
            detailFormNumberValue.setText(value(loaded.formNumber()));
            detailStatusValue.setText(value(loaded.status()));
            detailSubmittedByValue.setText(str(loaded.submittedBy()));
            detailSubmittedAtValue.setText(value(dateTime(loaded.submittedAt())));
            detailLockedAtValue.setText(value(dateTime(loaded.lockedAt())));
            detailPolicyValue.setText(str(loaded.insurancePolicyId()));
            detailState.hide();
            detailPane.setVisible(true);
            detailPane.setManaged(true);
            updateSelectionState();
            loadCopies(loaded.id());
        });
        task.setOnFailed(event -> fail(task.getException(), detailState, "Could not load submission"));

        start(task, "tribunaltrack-form-detail");
    }

    // ---------- submission ----------

    @FXML
    private void onSubmitForm() {
        if (submittableForms.isEmpty()) { error("You are not authorized to submit a statutory form."); return; }
        setBusy(true, "Loading current form scope and prerequisites…");
        Task<com.tribunaltrack.desktop.api.forms.dto.FormCaptureContext> task = new Task<>() {
            @Override protected com.tribunaltrack.desktop.api.forms.dto.FormCaptureContext call() throws Exception {
                return formApi.captureContext(caseId, authService.accessToken().orElse(null));
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false, null);
            var context = task.getValue();
            if (!"INJURY".equals(context.natureOfAccident())) { legacySubmission(); return; }
            List<String> available = InjuryFormCapture.available(submittableForms, context);
            if (available.isEmpty()) {
                info("No guided injury forms are ready for your role. Review submitted forms, prerequisites and assignments."); return;
            }
            javafx.scene.control.ChoiceDialog<String> choice = new javafx.scene.control.ChoiceDialog<>(
                    available.contains(preferredForm) ? preferredForm : available.get(0), available);
            choice.initOwner(window()); choice.setTitle("Capture injury form");
            choice.setHeaderText("Choose the next form for your role");
            choice.setContentText("Form");
            choice.showAndWait().ifPresent(number -> new CaptureDialog(window(), InjuryFormCapture.title(number),
                    InjuryFormCapture.fields(number, context), InjuryFormCapture.initial(context),
                    "Review the signed source form and linked evidence before submitting. This guided record captures "
                    + "key particulars; the signed source supplies the full statutory details. Submission is immutable. "
                    + ("III".equals(number) ? "The existing workflow accepts driver particulars from the assigned Owner. " : "")
                    + ("XII".equals(number) ? "Form XII routing and deadlines require domain confirmation; this action records the report only. " : ""))
                    .saveWith(values -> formApi.submit(caseId, number, values,
                                    "XI".equals(number) ? ((Number) values.get("insurancePolicyId")).longValue() : null,
                                    authService.accessToken().orElse(null)),
                            saved -> { FormRecord form = (FormRecord) saved;
                                info("Form " + form.formNumber() + " saved and locked. Copies are recorded by the server."); loadForms(form.id()); },
                            ex -> { authService.invalidateSession(); navigator.showLogin(); }));
        });
        task.setOnFailed(e -> { setBusy(false, null); fail(task.getException(), listState, "Could not load form capture scope"); });
        start(task, "tribunaltrack-form-capture-context");
    }

    @FXML private void onLegacySubmit() { legacySubmission(); }

    private void legacySubmission() {
        if (submittableForms.isEmpty()) {
            error("You are not authorized to submit any statutory form.");
            return;
        }
        SubmitInput input = promptForSubmission();
        if (input == null) {
            return;
        }
        setBusy(true, null);
        info("Submitting Form " + input.formNumber() + "…");
        String token = authService.accessToken().orElse(null);

        Task<FormRecord> task = new Task<>() {
            @Override
            protected FormRecord call() throws Exception {
                return formApi.submit(caseId, input.formNumber(), input.payload(),
                        input.insurancePolicyId(), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            FormRecord saved = task.getValue();
            info("Form " + saved.formNumber() + " submitted (submission " + saved.id() + ").");
            loadForms(saved.id());
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), listState, "Form submission failed");
        });
        start(task, "tribunaltrack-form-submit");
    }

    @FXML private void onViewContent() {
        FormRecord form = formTable.getSelectionModel().getSelectedItem();
        if (form == null) { error("Select a submitted form first."); return; }
        setBusy(true, "Loading immutable submitted fields…");
        Task<Map<String,Object>> task = new Task<>() {
            @Override protected Map<String,Object> call() throws Exception {
                return formApi.content(form.id(), authService.accessToken().orElse(null));
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false, null);
            Dialog<Void> view = new Dialog<>(); view.initOwner(window());
            view.setTitle("Submitted Form " + form.formNumber()); view.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            GridPane grid = new GridPane(); grid.setHgap(16); grid.setVgap(10); grid.setPadding(new Insets(16));
            int row = 0;
            for (var entry : task.getValue().entrySet()) {
                Label value = new Label(entry.getValue() == null ? "Not recorded" : entry.getValue().toString());
                value.setWrapText(true); value.setMaxWidth(490);
                grid.addRow(row++, new Label(entry.getKey().replaceAll("([a-z])([A-Z])", "$1 $2")), value);
            }
            javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(grid); scroll.setFitToWidth(true);
            scroll.setPrefViewportHeight(450); view.getDialogPane().setContent(scroll); view.getDialogPane().setPrefWidth(720);
            view.showAndWait();
        });
        task.setOnFailed(e -> { setBusy(false, null); fail(task.getException(), detailState, "Could not load submitted fields"); });
        start(task, "tribunaltrack-form-content");
    }

    // ---------- PDF ----------

    @FXML
    private void onSavePdf() {
        FormRecord record = formTable.getSelectionModel().getSelectedItem();
        if (record == null) {
            error("Select a submission first.");
            return;
        }
        FileChooser save = new FileChooser();
        save.setTitle("Save form PDF");
        save.setInitialFileName(suggestedPdfName(record));
        save.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF document", "*.pdf"));
        File target = save.showSaveDialog(window());
        if (target == null) {
            return;
        }
        setBusy(true, "Downloading PDF…");
        info("Downloading PDF for submission " + record.id() + "…");
        String token = authService.accessToken().orElse(null);

        Task<DownloadedFile> task = new Task<>() {
            @Override
            protected DownloadedFile call() throws Exception {
                return formApi.getPdf(record.id(), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            DownloadedFile pdf = task.getValue();
            try {
                AtomicFiles.writeAtomically(target.toPath(), pdf.content());
                info("Saved PDF (" + pdf.content().length + " bytes) to " + target.getName() + ".");
            } catch (IOException e) {
                error("Downloaded but could not write file: " + e.getMessage());
            }
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), listState, "Could not download PDF");
        });
        start(task, "tribunaltrack-form-pdf");
    }

    private String suggestedPdfName(FormRecord record) {
        String number = record.formNumber() == null ? "form" : record.formNumber();
        return "form-" + number + "-" + record.id() + ".pdf";
    }

    // ---------- dialog ----------

    // ---------- statutory form copies ----------

    private void clearCopies() {
        if (copyTable == null) {
            return;
        }
        copyTable.setItems(FXCollections.observableArrayList());
        copyTable.setVisible(false);
        copyTable.setManaged(false);
        copiesState.showMessage("No submission selected",
                "Select a submission to view its statutory copies.", false);
        updateSelectionState();
    }

    private void loadCopies(long submissionId) {
        if (!canReadCopies) {
            return;
        }
        copiesState.showLoading("Loading copies…");
        copyTable.setVisible(false);
        copyTable.setManaged(false);
        String token = authService.accessToken().orElse(null);

        Task<List<CopyRecord>> task = new Task<>() {
            @Override
            protected List<CopyRecord> call() throws Exception {
                return formCopyApi.listForSubmission(submissionId, token);
            }
        };
        task.setOnSucceeded(event -> {
            List<CopyRecord> rows = task.getValue();
            if (rows.isEmpty()) {
                copiesState.showMessage("No copies recorded",
                        "No statutory copies have been recorded for this submission.", false);
                copyTable.setVisible(false);
                copyTable.setManaged(false);
            } else {
                copiesState.hide();
                copyTable.setItems(FXCollections.observableArrayList(rows));
                copyTable.setVisible(true);
                copyTable.setManaged(true);
            }
            updateSelectionState();
        });
        task.setOnFailed(event -> fail(task.getException(), copiesState, "Could not load copies"));

        start(task, "tribunaltrack-form-copies-list");
    }

    @FXML
    private void onRefreshCopies() {
        FormRecord selected = formTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            error("Select a submission first.");
            return;
        }
        loadCopies(selected.id());
    }

    @FXML
    private void onAcknowledgeCopy() {
        CopyRecord copy = copyTable.getSelectionModel().getSelectedItem();
        if (copy == null) {
            error("Select a copy to acknowledge.");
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
            FormRecord selected = formTable.getSelectionModel().getSelectedItem();
            if (selected != null) {
                loadCopies(selected.id());
            }
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), copiesState, "Could not acknowledge copy");
        });
        start(task, "tribunaltrack-form-copy-ack");
    }

    @FXML
    private void onRouteCopy() {
        FormRecord submission = formTable.getSelectionModel().getSelectedItem();
        if (submission == null) {
            error("Select a submission first.");
            return;
        }
        CopyInput input = promptForCopy(submission);
        if (input == null) {
            return;
        }
        setBusy(true, "Recording copy…");
        String token = authService.accessToken().orElse(null);
        Task<CopyRecord> task = new Task<>() {
            @Override
            protected CopyRecord call() throws Exception {
                return formCopyApi.route(submission.id(), input.request(), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            info("Copy recorded for " + input.request().recipientLabel() + ".");
            loadCopies(submission.id());
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), copiesState, "Could not record copy");
        });
        start(task, "tribunaltrack-form-copy-route");
    }

    private CopyInput promptForCopy(FormRecord submission) {
        Dialog<CopyInput> dialog = new Dialog<>();
        dialog.setTitle("Record statutory form copy");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> kind = new ComboBox<>(FXCollections.observableArrayList(
                "INTERNAL_USER", "EXTERNAL_PARTY"));
        kind.setValue("INTERNAL_USER");
        kind.setMaxWidth(Double.MAX_VALUE);
        TextField recipientUser = new TextField();
        recipientUser.setPromptText("Recipient user ID (internal copy only)");
        TextField label = new TextField();
        label.setPromptText("Recipient name / description");
        label.setMaxWidth(Double.MAX_VALUE);
        // Pre-fill the documented statutory recipients for this form.
        List<String> suggested = StatutoryCopies.recipients(submission.formNumber());
        if (!suggested.isEmpty()) {
            label.setText(suggested.get(0));
        }

        Label hint = new Label("Internal copies go to an authenticated user; external copies record "
                + "a statutory recipient who has no account yet (no delivery channel). "
                + (suggested.isEmpty() ? "" : "Documented recipients for Form " + submission.formNumber()
                        + ": " + String.join(", ", suggested) + "."));
        hint.getStyleClass().add("module-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(460);
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(460);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Recipient kind"), kind);
        grid.addRow(1, new Label("Recipient user ID"), recipientUser);
        grid.addRow(2, new Label("Recipient label"), label);
        grid.add(hint, 1, 3);
        grid.add(error, 1, 4);
        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String validation = validateCopy(kind.getValue(), recipientUser.getText(), label.getText());
            if (validation != null) {
                showDialogError(error, validation);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            String trimmedLabel = label.getText() == null ? "" : label.getText().trim();
            if ("INTERNAL_USER".equals(kind.getValue())) {
                return new CopyInput(CreateCopyRequest.internal(Long.valueOf(recipientUser.getText().trim()),
                        trimmedLabel));
            }
            return new CopyInput(CreateCopyRequest.external(trimmedLabel));
        });

        return dialog.showAndWait().orElse(null);
    }

    private static String validateCopy(String kind, String recipientUser, String label) {
        if (label == null || label.isBlank()) {
            return "A recipient label is required.";
        }
        if (label.trim().length() > 200) {
            return "The recipient label must be at most 200 characters.";
        }
        if ("INTERNAL_USER".equals(kind)) {
            if (recipientUser == null || recipientUser.isBlank()) {
                return "An internal copy requires the recipient's user ID.";
            }
            try {
                Long.valueOf(recipientUser.trim());
            } catch (NumberFormatException e) {
                return "Recipient user ID must be a whole number.";
            }
        }
        return null;
    }

    private SubmitInput promptForSubmission() {
        Dialog<SubmitInput> dialog = new Dialog<>();
        dialog.setTitle("Submit statutory form");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> formNumber = new ComboBox<>(FXCollections.observableArrayList(submittableForms));
        formNumber.setValue(submittableForms.get(0));
        formNumber.setMaxWidth(Double.MAX_VALUE);
        TextField policy = new TextField();
        policy.setPromptText("Required for Form XI only");
        TextArea payload = new TextArea("{}");
        payload.setPrefRowCount(12);
        payload.setPrefColumnCount(52);
        payload.setWrapText(false);

        Label hint = new Label("Payload is the statutory form body as a JSON object; "
                + "the backend validates its fields and prerequisites.");
        hint.getStyleClass().add("module-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(420);
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(420);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Form number"), formNumber);
        grid.addRow(1, new Label("Insurance policy ID"), policy);
        grid.addRow(2, new Label("Payload (JSON)"), payload);
        grid.add(hint, 1, 3);
        grid.add(error, 1, 4);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            try {
                FormPayload.parseObject(payload.getText());
            } catch (InvalidFormPayloadException e) {
                showDialogError(error, e.getMessage());
                event.consume();
                return;
            }
            if ("XI".equals(formNumber.getValue())) {
                Long policyId = parsePolicy(policy.getText(), error);
                if (policyId == null && !isBlank(policy.getText())) {
                    event.consume();
                }
            }
        });

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            try {
                Map<String, Object> parsed = FormPayload.parseObject(payload.getText());
                Long policyId = "XI".equals(formNumber.getValue()) ? parsePolicy(policy.getText(), error) : null;
                return new SubmitInput(formNumber.getValue(), parsed, policyId);
            } catch (InvalidFormPayloadException e) {
                return null;
            }
        });

        return dialog.showAndWait().orElse(null);
    }

    private Long parsePolicy(String text, Label error) {
        if (isBlank(text)) {
            return null;
        }
        try {
            return Long.valueOf(text.trim());
        } catch (NumberFormatException e) {
            showDialogError(error, "Insurance policy ID must be a whole number.");
            return null;
        }
    }

    private static void showDialogError(Label error, String message) {
        error.setText(message);
        error.setVisible(true);
        error.setManaged(true);
    }

    // ---------- helpers ----------

    private void updateSelectionState() {
        boolean hasSelection = formTable.getSelectionModel().getSelectedItem() != null;
        savePdfButton.setDisable(busy || !hasSelection || !canSavePdf);
        submitButton.setDisable(busy || !canSubmitForms || submittableForms.isEmpty());
        legacySubmitButton.setDisable(busy || !canSubmitForms || submittableForms.isEmpty());
        viewContentButton.setDisable(busy || !hasSelection);
        refreshFormsButton.setDisable(busy);
        if (routeCopyButton != null) {
            boolean hasCopySelection = copyTable.getSelectionModel().getSelectedItem() != null;
            routeCopyButton.setDisable(busy || !canManageCopies || !hasSelection);
            acknowledgeCopyButton.setDisable(busy || !hasCopySelection);
            refreshCopiesButton.setDisable(busy || !hasSelection);
        }
    }

    private void selectForm(Long id) {
        if (id == null) {
            return;
        }
        for (FormRecord record : formTable.getItems()) {
            if (id.equals(record.id())) {
                formTable.getSelectionModel().select(record);
                return;
            }
        }
    }

    private void fail(Throwable cause, LoadState state, String context) {
        if (cause instanceof ApiException api && api.isUnauthorized()) {
            authService.invalidateSession();
            navigator.showLogin();
            return;
        }
        String message;
        if (cause instanceof ApiException api) {
            message = api.userMessage();
            if (api.problem() != null && !api.problem().errors().isEmpty()) {
                StringBuilder builder = new StringBuilder(message);
                api.problem().errors().forEach((field, detail) ->
                        builder.append("\n• ").append(field).append(": ").append(detail));
                message = builder.toString();
            }
        } else {
            message = "An unexpected error occurred. Please try again.";
        }
        reportStatus("error", context + ": " + message);
        if (state != null) {
            state.showMessage(context, message, true);
        }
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

    private Window window() {
        return formTable.getScene() == null ? null : formTable.getScene().getWindow();
    }

    private void start(Task<?> task, String name) {
        Thread worker = new Thread(task, name);
        worker.setDaemon(true);
        worker.start();
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String dateTime(Instant value) {
        return value == null ? null : DATE_TIME.format(value);
    }

    private static String value(String raw) {
        return isBlank(raw) ? null : raw;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(isBlank(value) ? "—" : value);
    }

    private record SubmitInput(String formNumber, Map<String, Object> payload, Long insurancePolicyId) {
    }

    private record CopyInput(CreateCopyRequest request) {
    }
}

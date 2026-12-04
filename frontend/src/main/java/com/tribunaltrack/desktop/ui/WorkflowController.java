package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.workflow.WorkflowApi;
import com.tribunaltrack.desktop.api.workflow.dto.CloseCaseRequest;
import com.tribunaltrack.desktop.api.workflow.dto.ComplianceRecord;
import com.tribunaltrack.desktop.api.workflow.dto.CreateExtensionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.DeadlineRecord;
import com.tribunaltrack.desktop.api.workflow.dto.DecideExtensionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.ExtensionRecord;
import com.tribunaltrack.desktop.api.workflow.dto.ReviveCaseRequest;
import com.tribunaltrack.desktop.api.workflow.dto.TransitionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.WorkflowStatusRecord;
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
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Workflow &amp; Deadlines section of the case detail. Shows the current case status, statutory
 * deadlines with their urgency/due dates, and the compliance history, and (for principals with
 * {@code WORKFLOW_TRANSITION}) advances the case to a legal successor status. All displayed
 * values are exactly as returned by the backend; the successor list is advisory and the backend
 * remains authoritative.
 */
public final class WorkflowController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.ENGLISH);

    private final WorkflowApi workflowApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState state;
    private boolean canTransition;
    private boolean canRecordMilestone;
    private boolean canRequestExtension;
    private boolean canDecideExtension;
    private boolean canReadExtensions;
    private boolean busy;
    private String currentStatus;
    private List<DeadlineRecord> deadlines = List.of();

    @FXML private Button refreshButton;
    @FXML private Button advanceButton;
    @FXML private Button milestoneButton;
    @FXML private Button requestExtensionButton;
    @FXML private Button decideExtensionButton;
    @FXML private Button closeCaseButton;
    @FXML private Button reviveCaseButton;
    @FXML private Label feedbackLabel;
    @FXML private VBox contentPane;
    @FXML private Label statusValue;
    @FXML private Label statusChip;

    @FXML private TableView<DeadlineRecord> deadlineTable;
    @FXML private TableColumn<DeadlineRecord, String> deadlineIdColumn;
    @FXML private TableColumn<DeadlineRecord, String> milestoneColumn;
    @FXML private TableColumn<DeadlineRecord, String> basisColumn;
    @FXML private TableColumn<DeadlineRecord, String> legalReferenceColumn;
    @FXML private TableColumn<DeadlineRecord, String> originalDueColumn;
    @FXML private TableColumn<DeadlineRecord, String> dueColumn;
    @FXML private TableColumn<DeadlineRecord, String> actualColumn;
    @FXML private TableColumn<DeadlineRecord, String> delayStatusColumn;
    @FXML private TableColumn<DeadlineRecord, String> urgencyColumn;
    @FXML private Label deadlinesEmpty;

    @FXML private TableView<ComplianceRecord> complianceTable;
    @FXML private TableColumn<ComplianceRecord, String> complianceIdColumn;
    @FXML private TableColumn<ComplianceRecord, String> complianceMilestoneColumn;
    @FXML private TableColumn<ComplianceRecord, String> complianceDelayStatusColumn;
    @FXML private TableColumn<ComplianceRecord, String> complianceDetailColumn;
    @FXML private TableColumn<ComplianceRecord, String> complianceRecordedAtColumn;
    @FXML private Label complianceEmpty;

    @FXML private TableView<ExtensionRecord> extensionTable;
    @FXML private TableColumn<ExtensionRecord, String> extensionIdColumn;
    @FXML private TableColumn<ExtensionRecord, String> extensionMilestoneColumn;
    @FXML private TableColumn<ExtensionRecord, String> extensionRequestedDateColumn;
    @FXML private TableColumn<ExtensionRecord, String> extensionStatusColumn;
    @FXML private TableColumn<ExtensionRecord, String> extensionJustificationColumn;
    @FXML private TableColumn<ExtensionRecord, String> extensionDecisionColumn;
    @FXML private Label extensionsEmpty;

    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public WorkflowController(WorkflowApi workflowApi, AuthService authService,
                              Navigator navigator, long caseId) {
        this.workflowApi = workflowApi;
        this.authService = authService;
        this.navigator = navigator;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);

        deadlineIdColumn.setCellValueFactory(c -> text(str(c.getValue().id())));
        milestoneColumn.setCellValueFactory(c -> text(c.getValue().milestone()));
        basisColumn.setCellValueFactory(c -> text(c.getValue().basis()));
        legalReferenceColumn.setCellValueFactory(c -> text(c.getValue().legalReference()));
        originalDueColumn.setCellValueFactory(c -> text(formatDate(c.getValue().originalDueDate())));
        dueColumn.setCellValueFactory(c -> text(formatDate(c.getValue().dueDate())));
        actualColumn.setCellValueFactory(c -> text(formatDate(c.getValue().actualDate())));
        delayStatusColumn.setCellValueFactory(
                c -> text(DeadlineStatus.completionLabel(c.getValue().delayStatus())));
        urgencyColumn.setCellValueFactory(
                c -> new SimpleStringProperty(c.getValue().urgency()));
        urgencyColumn.setCellFactory(column -> new UrgencyCell());

        complianceIdColumn.setCellValueFactory(c -> text(str(c.getValue().id())));
        complianceMilestoneColumn.setCellValueFactory(c -> text(c.getValue().milestone()));
        complianceDelayStatusColumn.setCellValueFactory(c -> text(c.getValue().delayStatus()));
        complianceDetailColumn.setCellValueFactory(c -> text(c.getValue().detail()));
        complianceRecordedAtColumn.setCellValueFactory(c -> text(formatInstant(c.getValue().recordedAt())));

        extensionIdColumn.setCellValueFactory(c -> text(str(c.getValue().id())));
        extensionMilestoneColumn.setCellValueFactory(c -> text(c.getValue().milestone()));
        extensionRequestedDateColumn.setCellValueFactory(c -> text(formatDate(c.getValue().requestedDate())));
        extensionStatusColumn.setCellValueFactory(c -> text(c.getValue().status()));
        extensionJustificationColumn.setCellValueFactory(c -> text(c.getValue().justification()));
        extensionDecisionColumn.setCellValueFactory(c -> text(c.getValue().decisionReason()));
        extensionTable.getSelectionModel().selectedItemProperty()
                .addListener((observable, previous, selected) -> updateActionStates());

        Capabilities capabilities = Capabilities.from(authService);
        canTransition = capabilities.canTransitionWorkflow();
        canRecordMilestone = capabilities.canAdministerDeadlines();
        milestoneButton.setVisible(canRecordMilestone); milestoneButton.setManaged(canRecordMilestone);
        canRequestExtension = capabilities.canRequestExtension();
        canDecideExtension = capabilities.canDecideExtension();
        canReadExtensions = capabilities.canReadExtensions();
        advanceButton.setDisable(true);
        requestExtensionButton.setDisable(true);
        decideExtensionButton.setDisable(true);
        closeCaseButton.setDisable(true);
        reviveCaseButton.setDisable(true);
        hideAction(closeCaseButton);
        hideAction(reviveCaseButton);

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

    // ---------- closure and revival ----------

    @FXML
    private void onCloseCase() {
        if (busy || !canTransition) {
            return;
        }
        List<String> eligible = WorkflowClosures.eligibleBases(currentStatus);
        if (eligible.isEmpty()) {
            error("Closing a case is not available from status " + value(currentStatus) + ".");
            return;
        }
        ClosureInput input = promptForClosure(eligible);
        if (input != null) {
            submitClosure(input);
        }
    }

    @FXML
    private void onReviveCase() {
        if (busy || !canTransition) {
            return;
        }
        if (!WorkflowClosures.canRevive(currentStatus)) {
            error("Only a closed case can be revived.");
            return;
        }
        ReviveInput input = promptForRevival();
        if (input != null) {
            submitRevival(input);
        }
    }

    /** Client-side validation for a closure request, or {@code null} when acceptable. */
    static String validateClosure(String basis, String evidenceReference, String reason) {
        return WorkflowClosures.closureError(basis, evidenceReference, reason);
    }

    /** Client-side validation for a revival request, or {@code null} when acceptable. */
    static String validateRevival(String orderReference) {
        return WorkflowClosures.revivalError(orderReference);
    }

    private ClosureInput promptForClosure(List<String> eligibleBases) {
        Dialog<ClosureInput> dialog = new Dialog<>();
        dialog.setTitle("Close case");
        dialog.setHeaderText("Close this case from " + value(currentStatus));
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Close case");

        ComboBox<String> basis =
                new ComboBox<>(FXCollections.observableArrayList(eligibleBases));
        basis.setPromptText("Select closure basis");
        basis.setMaxWidth(Double.MAX_VALUE);
        TextField evidence = new TextField();
        evidence.setPromptText("Evidence or order reference (required)");
        TextArea reason = new TextArea();
        reason.setPromptText("Reason (optional)");
        reason.setPrefRowCount(3);
        reason.setPrefColumnCount(40);
        reason.setWrapText(true);

        Label hint = new Label("Closure is a reasoned, evidenced action. For COMPLIANCE_COMPLETED the "
                + "case must be COMPLIANCE_VERIFIED with no active stay; STAYED_ON_APPEAL requires a "
                + "post-award status. The backend re-validates and remains authoritative.");
        hint.getStyleClass().add("module-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(440);
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(440);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Current status"), new Label(value(currentStatus)));
        grid.addRow(1, new Label("Basis *"), basis);
        grid.addRow(2, new Label("Evidence / order *"), evidence);
        grid.addRow(3, new Label("Reason"), reason);
        grid.add(hint, 0, 4, 2, 1);
        grid.add(error, 0, 5, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String validation = validateClosure(
                    basis.getValue(), evidence.getText(), reason.getText());
            if (validation != null) {
                showDialogError(error, validation);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new ClosureInput(basis.getValue(), evidence.getText(), reason.getText())
                : null);

        return dialog.showAndWait().orElse(null);
    }

    private ReviveInput promptForRevival() {
        Dialog<ReviveInput> dialog = new Dialog<>();
        dialog.setTitle("Revive case");
        dialog.setHeaderText("Revive this closed case");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Revive case");

        TextField orderReference = new TextField();
        orderReference.setPromptText("Revival order reference (required)");

        Label hint = new Label("Revival restores the case to its exact pre-closure status and records "
                + "the authorising order. It is not a generic workflow transition.");
        hint.getStyleClass().add("module-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(440);
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(440);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Order reference *"), orderReference);
        grid.add(hint, 0, 1, 2, 1);
        grid.add(error, 0, 2, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String validation = validateRevival(orderReference.getText());
            if (validation != null) {
                showDialogError(error, validation);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new ReviveInput(orderReference.getText())
                : null);

        return dialog.showAndWait().orElse(null);
    }

    private void submitClosure(ClosureInput input) {
        setBusy(true);
        clearFeedback();
        info("Closing case…");
        String token = authService.accessToken().orElse(null);
        CloseCaseRequest request = new CloseCaseRequest(input.basis(), input.evidenceReference(), input.reason());

        Task<WorkflowStatusRecord> task = new Task<>() {
            @Override
            protected WorkflowStatusRecord call() throws Exception {
                return workflowApi.closeCase(caseId, request, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            info("Case closed for basis " + input.basis() + ".");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            error(cause instanceof ApiException api
                    ? api.userMessage()
                    : "Could not close the case. Please try again.");
        });

        Thread worker = new Thread(task, "tribunaltrack-workflow-closure");
        worker.setDaemon(true);
        worker.start();
    }

    private void submitRevival(ReviveInput input) {
        setBusy(true);
        clearFeedback();
        info("Reviving case…");
        String token = authService.accessToken().orElse(null);
        ReviveCaseRequest request = new ReviveCaseRequest(input.orderReference());

        Task<WorkflowStatusRecord> task = new Task<>() {
            @Override
            protected WorkflowStatusRecord call() throws Exception {
                return workflowApi.reviveCase(caseId, request, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            info("Case revived to " + advancedStatus(task.getValue(), "its pre-closure status") + ".");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            error(cause instanceof ApiException api
                    ? api.userMessage()
                    : "Could not revive the case. Please try again.");
        });

        Thread worker = new Thread(task, "tribunaltrack-workflow-revival");
        worker.setDaemon(true);
        worker.start();
    }

    // ---------- deadline extensions ----------

    @FXML
    private void onRequestExtension() {
        if (busy || !canRequestExtension) {
            return;
        }
        List<DeadlineRecord> eligible = WorkflowExtensions.eligibleDeadlines(deadlines);
        if (eligible.isEmpty()) {
            error("No IAR or DAR deadline is currently eligible for an extension.");
            return;
        }
        ExtensionRequestInput input = promptForExtensionRequest(eligible);
        if (input != null) {
            submitExtensionRequest(input);
        }
    }

    @FXML
    private void onDecideExtension() {
        if (busy || !canDecideExtension) {
            return;
        }
        ExtensionRecord selected = extensionTable.getSelectionModel().getSelectedItem();
        if (!WorkflowExtensions.isPending(selected)) {
            error("Select a pending extension request to decide.");
            return;
        }
        DecisionInput input = promptForExtensionDecision(selected);
        if (input != null) {
            submitExtensionDecision(selected, input);
        }
    }

    /** Client-side validation for a new extension request, or {@code null} when acceptable. */
    static String validateExtensionRequest(DeadlineRecord deadline, LocalDate requestedDate,
                                           String justification) {
        if (deadline == null) {
            return "Select a deadline to extend.";
        }
        return WorkflowExtensions.requestError(requestedDate, deadline.dueDate(), justification);
    }

    /** Client-side validation for an extension decision, or {@code null} when acceptable. */
    static String validateExtensionDecision(String status, String decisionReason) {
        if (!WorkflowExtensions.isPending(status)) {
            return "Select a pending extension request to decide.";
        }
        return WorkflowExtensions.decisionError(decisionReason);
    }

    private ExtensionRequestInput promptForExtensionRequest(List<DeadlineRecord> eligible) {
        Dialog<ExtensionRequestInput> dialog = new Dialog<>();
        dialog.setTitle("Request deadline extension");
        dialog.setHeaderText("Request an extension for an IAR or DAR deadline");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Request");

        ComboBox<DeadlineRecord> deadline = new ComboBox<>(FXCollections.observableArrayList(eligible));
        deadline.setPromptText("Select deadline");
        deadline.setMaxWidth(Double.MAX_VALUE);
        deadline.setConverter(new StringConverter<>() {
            @Override
            public String toString(DeadlineRecord value) {
                return value == null ? "" : deadlineLabel(value);
            }

            @Override
            public DeadlineRecord fromString(String string) {
                return null;
            }
        });

        Label currentDue = new Label("—");
        currentDue.getStyleClass().add("module-title");
        deadline.valueProperty().addListener((observable, previous, selected) ->
                currentDue.setText(selected == null ? "—" : formatDate(selected.dueDate())));

        DatePicker requested = new DatePicker();
        requested.setPromptText("Requested date");
        requested.setMaxWidth(Double.MAX_VALUE);
        TextArea justification = new TextArea();
        justification.setPromptText("Justification (required)");
        justification.setPrefRowCount(3);
        justification.setPrefColumnCount(40);
        justification.setWrapText(true);

        Label hint = new Label("Only IAR and DAR deadlines may be extended. The requested date must be "
                + "later than both today's date and the selected deadline's current due date; "
                + "retrospective extensions are not supported. The backend re-validates and remains "
                + "authoritative. This does not complete the deadline.");
        hint.getStyleClass().add("module-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(440);
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(440);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Deadline *"), deadline);
        grid.addRow(1, new Label("Current due date"), currentDue);
        grid.addRow(2, new Label("Today"), new Label(formatDate(LocalDate.now())));
        grid.addRow(3, new Label("Requested date *"), requested);
        grid.addRow(4, new Label("Justification *"), justification);
        grid.add(hint, 0, 5, 2, 1);
        grid.add(error, 0, 6, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String validation = validateExtensionRequest(
                    deadline.getValue(), requested.getValue(), justification.getText());
            if (validation != null) {
                showDialogError(error, validation);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new ExtensionRequestInput(deadline.getValue(), requested.getValue(), justification.getText())
                : null);

        return dialog.showAndWait().orElse(null);
    }

    private DecisionInput promptForExtensionDecision(ExtensionRecord extension) {
        Dialog<DecisionInput> dialog = new Dialog<>();
        dialog.setTitle("Decide extension request");
        dialog.setHeaderText("Record the Tribunal's decision");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Record decision");

        ToggleGroup decision = new ToggleGroup();
        RadioButton approve = new RadioButton("Approve");
        approve.setToggleGroup(decision);
        RadioButton refuse = new RadioButton("Refuse");
        refuse.setToggleGroup(decision);
        javafx.scene.layout.HBox choice = new javafx.scene.layout.HBox(10, approve, refuse);

        TextArea reason = new TextArea();
        reason.setPromptText("Decision reason (required)");
        reason.setPrefRowCount(3);
        reason.setPrefColumnCount(40);
        reason.setWrapText(true);

        Label hint = new Label("Approving extends the " + value(extension.milestone()) + " deadline to "
                + formatDate(extension.requestedDate()) + ". A decision can only be recorded once on a "
                + "pending request; the backend re-validates and remains authoritative.");
        hint.getStyleClass().add("module-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(440);
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(440);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Milestone"), new Label(value(extension.milestone())));
        grid.addRow(1, new Label("Requested date"), new Label(formatDate(extension.requestedDate())));
        grid.addRow(2, new Label("Justification"), new Label(value(extension.justification())));
        grid.addRow(3, new Label("Decision *"), choice);
        grid.addRow(4, new Label("Reason *"), reason);
        grid.add(hint, 0, 5, 2, 1);
        grid.add(error, 0, 6, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            if (decision.getSelectedToggle() == null) {
                showDialogError(error, "Choose whether to approve or refuse the extension.");
                event.consume();
                return;
            }
            String validation = validateExtensionDecision(extension.status(), reason.getText());
            if (validation != null) {
                showDialogError(error, validation);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new DecisionInput(decision.getSelectedToggle() == approve, reason.getText())
                : null);

        return dialog.showAndWait().orElse(null);
    }

    private void submitExtensionRequest(ExtensionRequestInput input) {
        setBusy(true);
        clearFeedback();
        info("Requesting " + input.deadline().milestone() + " deadline extension…");
        String token = authService.accessToken().orElse(null);
        CreateExtensionRequest request = new CreateExtensionRequest(
                input.deadline().id(), input.requestedDate(), input.justification());

        Task<ExtensionRecord> task = new Task<>() {
            @Override
            protected ExtensionRecord call() throws Exception {
                return workflowApi.createExtension(caseId, request, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            info("Extension requested; awaiting a Tribunal decision.");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            error(cause instanceof ApiException api
                    ? api.userMessage()
                    : "Could not request the extension. Please try again.");
        });

        Thread worker = new Thread(task, "tribunaltrack-workflow-extension-request");
        worker.setDaemon(true);
        worker.start();
    }

    private void submitExtensionDecision(ExtensionRecord extension, DecisionInput input) {
        setBusy(true);
        clearFeedback();
        info((input.approved() ? "Approving" : "Refusing") + " extension request…");
        String token = authService.accessToken().orElse(null);
        DecideExtensionRequest request = new DecideExtensionRequest(input.approved(), input.reason());

        Task<ExtensionRecord> task = new Task<>() {
            @Override
            protected ExtensionRecord call() throws Exception {
                return workflowApi.decideExtension(caseId, extension.id(), request, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            info(input.approved()
                    ? "Extension approved; the deadline has been extended."
                    : "Extension refused.");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            error(cause instanceof ApiException api
                    ? api.userMessage()
                    : "Could not record the extension decision. Please try again.");
        });

        Thread worker = new Thread(task, "tribunaltrack-workflow-extension-decision");
        worker.setDaemon(true);
        worker.start();
    }

    private static String deadlineLabel(DeadlineRecord deadline) {
        return "#" + deadline.id() + " " + value(deadline.milestone())
                + " — due " + formatDate(deadline.dueDate());
    }

    // ---------- transition ----------

    @FXML
    private void onAdvance() {
        if (busy || !canTransition) {
            return;
        }
        List<String> successors = WorkflowTransitions.successors(currentStatus);
        if (successors.isEmpty()) {
            error("No further workflow transition is available from " + value(currentStatus) + ".");
            return;
        }
        TransitionInput input = promptForTransition(successors);
        if (input != null) {
            submitTransition(input);
        }
    }

    private TransitionInput promptForTransition(List<String> successors) {
        Dialog<TransitionInput> dialog = new Dialog<>();
        dialog.setTitle("Advance workflow");
        dialog.setHeaderText("Advance case from " + value(currentStatus));
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Advance");

        Label currentLabel = new Label(value(currentStatus));
        currentLabel.getStyleClass().add("module-title");
        ComboBox<String> target = new ComboBox<>(FXCollections.observableArrayList(successors));
        target.setPromptText("Select next status");
        target.setMaxWidth(Double.MAX_VALUE);
        TextArea reason = new TextArea();
        reason.setPromptText("Optional reason");
        reason.setPrefRowCount(3);
        reason.setPrefColumnCount(40);
        reason.setWrapText(true);

        Label hint = new Label("The backend accepts only legal successor transitions and re-validates "
                + "every request; the choices shown mirror the current legal path.");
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
        grid.addRow(0, new Label("Current status"), currentLabel);
        grid.addRow(1, new Label("New status *"), target);
        grid.addRow(2, new Label("Reason"), reason);
        grid.add(hint, 0, 3, 2, 1);
        grid.add(error, 0, 4, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String selected = target.getValue();
            if (selected == null || selected.isBlank()) {
                showDialogError(error, "Select the status to advance to.");
                event.consume();
                return;
            }
            if ("CLOSED".equalsIgnoreCase(selected.trim())) {
                showDialogError(error, "Closing a case is a separate, evidenced operation.");
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new TransitionInput(target.getValue().trim(), reason.getText())
                : null);

        return dialog.showAndWait().orElse(null);
    }

    private void submitTransition(TransitionInput input) {
        setBusy(true);
        clearFeedback();
        info("Advancing workflow to " + input.targetStatus() + "…");
        String token = authService.accessToken().orElse(null);
        TransitionRequest request = new TransitionRequest(input.targetStatus(), input.reason());

        Task<WorkflowStatusRecord> task = new Task<>() {
            @Override
            protected WorkflowStatusRecord call() throws Exception {
                return workflowApi.transition(caseId, request, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            info("Case advanced to " + advancedStatus(task.getValue(), input.targetStatus()) + ".");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            error(cause instanceof ApiException api
                    ? api.userMessage()
                    : "Could not change the workflow status. Please try again.");
        });

        Thread worker = new Thread(task, "tribunaltrack-workflow-transition");
        worker.setDaemon(true);
        worker.start();
    }

    private void setBusy(boolean value) {
        busy = value;
        refreshButton.setDisable(value);
        updateActionStates();
    }

    private void info(String message) {
        showFeedback("info", message);
    }

    private void error(String message) {
        showFeedback("error", message);
    }

    private void showFeedback(String kind, String message) {
        feedbackLabel.setText(message);
        feedbackLabel.getStyleClass().setAll("status-label", "status-" + kind);
        feedbackLabel.setVisible(true);
        feedbackLabel.setManaged(true);
    }

    private void clearFeedback() {
        feedbackLabel.setText("");
        feedbackLabel.setVisible(false);
        feedbackLabel.setManaged(false);
    }

    private static void showDialogError(Label error, String message) {
        error.setText(message);
        error.setVisible(true);
        error.setManaged(true);
    }

    private Window window() {
        return refreshButton.getScene() == null ? null : refreshButton.getScene().getWindow();
    }

    /** The status a transition produced, falling back to the requested target when absent. */
    static String advancedStatus(WorkflowStatusRecord result, String fallback) {
        return result == null || isBlank(result.status()) ? fallback : result.status();
    }

    /** Raw "Advance workflow" dialog input, validated client-side before submission. */
    record TransitionInput(String targetStatus, String reason) {
    }

    /** Raw "Request extension" dialog input, validated client-side before submission. */
    record ExtensionRequestInput(DeadlineRecord deadline, LocalDate requestedDate, String justification) {
    }

    /** Raw "Decide extension" dialog input, validated client-side before submission. */
    record DecisionInput(boolean approved, String reason) {
    }

    /** Raw "Close case" dialog input, validated client-side before submission. */
    record ClosureInput(String basis, String evidenceReference, String reason) {
    }

    /** Raw "Revive case" dialog input, validated client-side before submission. */
    record ReviveInput(String orderReference) {
    }

    private void load() {
        state.showLoading("Loading workflow…");
        contentPane.setVisible(false);
        contentPane.setManaged(false);
        refreshButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<Snapshot> task = new Task<>() {
            @Override
            protected Snapshot call() throws Exception {
                WorkflowStatusRecord status = workflowApi.getWorkflow(caseId, token);
                List<DeadlineRecord> deadlines = workflowApi.listDeadlines(caseId, token);
                List<ComplianceRecord> compliance = workflowApi.listCompliance(caseId, token);
                List<ExtensionRecord> extensions = canReadExtensions
                        ? workflowApi.listExtensions(caseId, token) : List.of();
                return new Snapshot(status, deadlines, compliance, extensions);
            }
        };
        task.setOnSucceeded(event -> {
            refreshButton.setDisable(false);
            render(task.getValue());
        });
        task.setOnFailed(event -> {
            refreshButton.setDisable(false);
            advanceButton.setDisable(true);
            requestExtensionButton.setDisable(true);
            decideExtensionButton.setDisable(true);
            hideAction(closeCaseButton);
            hideAction(reviveCaseButton);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            String message = cause instanceof ApiException api
                    ? api.userMessage()
                    : "An unexpected error occurred. Please try again.";
            state.showMessage("Could not load workflow", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-workflow");
        worker.setDaemon(true);
        worker.start();
    }

    private Long pendingDeadlineId;
    void openRecord(Long id) { pendingDeadlineId = id; focusDeadline(); }
    private void focusDeadline() {
        if (pendingDeadlineId != null) deadlineTable.getItems().stream().filter(d -> pendingDeadlineId.equals(d.id()))
                .findFirst().ifPresent(d -> { deadlineTable.getSelectionModel().select(d); deadlineTable.scrollTo(d); });
    }

    private void render(Snapshot snapshot) {
        WorkflowStatusRecord status = snapshot.status();
        if (status == null) {
            advanceButton.setDisable(true);
            requestExtensionButton.setDisable(true);
            decideExtensionButton.setDisable(true);
            hideAction(closeCaseButton);
            hideAction(reviveCaseButton);
            state.showMessage("Workflow unavailable", "No workflow status was returned for this case.", false);
            return;
        }
        String statusText = isBlank(status.status()) ? "UNKNOWN" : status.status();
        statusValue.setText(value(statusText));
        statusChip.setText(statusText);
        statusChip.setStyle(statusStyle(status.status()));
        currentStatus = statusText;
        updateActionStates();

        deadlines = new ArrayList<>(snapshot.deadlines());
        boolean hasDeadlines = !deadlines.isEmpty();
        deadlineTable.setItems(FXCollections.observableArrayList(deadlines));
        deadlineTable.setVisible(hasDeadlines);
        deadlineTable.setManaged(hasDeadlines);
        focusDeadline();
        deadlinesEmpty.setVisible(!hasDeadlines);
        deadlinesEmpty.setManaged(!hasDeadlines);

        boolean hasCompliance = !snapshot.compliance().isEmpty();
        complianceTable.setItems(FXCollections.observableArrayList(snapshot.compliance()));
        complianceTable.setVisible(hasCompliance);
        complianceTable.setManaged(hasCompliance);
        complianceEmpty.setVisible(!hasCompliance);
        complianceEmpty.setManaged(!hasCompliance);

        boolean hasExtensions = !snapshot.extensions().isEmpty();
        extensionTable.setItems(FXCollections.observableArrayList(snapshot.extensions()));
        extensionTable.setVisible(hasExtensions);
        extensionTable.setManaged(hasExtensions);
        extensionsEmpty.setVisible(!hasExtensions);
        extensionsEmpty.setManaged(!hasExtensions);
        updateActionStates();

        state.hide();
        contentPane.setVisible(true);
        contentPane.setManaged(true);
    }

    private void updateActionStates() {
        milestoneButton.setDisable(busy || !canRecordMilestone);
        advanceButton.setDisable(
                busy || !canTransition || WorkflowTransitions.successors(currentStatus).isEmpty());
        requestExtensionButton.setDisable(
                busy || !WorkflowExtensions.canRequest(canRequestExtension, deadlines));
        ExtensionRecord selected = extensionTable.getSelectionModel().getSelectedItem();
        decideExtensionButton.setDisable(
                busy || !WorkflowExtensions.canDecide(canDecideExtension, selected));

        boolean showClose = canTransition && WorkflowClosures.canClose(currentStatus);
        setActionVisible(closeCaseButton, showClose);
        closeCaseButton.setDisable(busy);

        boolean showRevive = canTransition && WorkflowClosures.canRevive(currentStatus);
        setActionVisible(reviveCaseButton, showRevive);
        reviveCaseButton.setDisable(busy);
    }

    @FXML private void onRecordMilestone() {
        if (busy || !canRecordMilestone) return;
        setBusy(true);
        Task<List<com.tribunaltrack.desktop.api.documents.dto.DocumentRecord>> task = new Task<>() {
            @Override protected List<com.tribunaltrack.desktop.api.documents.dto.DocumentRecord> call() throws Exception {
                return workflowApi.documents().listDocuments(caseId, authService.accessToken().orElse(null));
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false);
            var sourceDocuments = task.getValue();
            var docs = sourceDocuments.stream().filter(d -> "AVAILABLE".equals(d.status()) && d.latestVersionNumber() > 0)
                    .map(d -> new CaptureDialog.Choice(d.id(), d.category() + " — " + d.title())).toList();
            var milestones = List.of("SECTION_173_REPORT", "DESIGNATED_OFFICER_APPOINTED", "VICTIM_FORMS_VERIFIED",
                    "CLAIMANT_RESPONSE", "DAR_TO_CRIMINAL_COURT").stream()
                    .map(m -> new CaptureDialog.Choice(m, m.replace('_', ' '))).toList();
            new CaptureDialog(window(), "Record evidenced milestone", List.of(
                    CaptureDialog.Field.choice("milestone", "Milestone", true, milestones),
                    CaptureDialog.Field.choice("documentId", "Supporting document", true, docs),
                    CaptureDialog.Field.area("detail", "What occurred and when", true)), java.util.Map.of(),
                    "Record an event that actually occurred and link its supporting document. This records evidence; "
                    + "it does not send anything externally or advance the case. DAR requires an uploaded SECTION_173_REPORT.")
                    .saveWith(values -> {
                        long id = ((Number) values.get("documentId")).longValue();
                        var source = sourceDocuments.stream().filter(d -> d.id().equals(id)).findFirst().orElseThrow();
                        if ("SECTION_173_REPORT".equals(values.get("milestone")) && !"SECTION_173_REPORT".equals(source.category()))
                            throw new IllegalArgumentException("Select a document categorized SECTION_173_REPORT for this milestone.");
                        workflowApi.recordMilestone(caseId, (String) values.get("milestone"), values.get("detail")
                                + " | Document #" + id + ", version " + source.latestVersionNumber(), authService.accessToken().orElse(null));
                        return null;
                    }, saved -> refresh(), ex -> { authService.invalidateSession(); navigator.showLogin(); });
        });
        task.setOnFailed(e -> {
            setBusy(false);
            if (task.getException() instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession(); navigator.showLogin();
            } else feedbackLabel.setText(task.getException() instanceof ApiException api ? api.userMessage() : "Could not load milestone evidence.");
            feedbackLabel.setVisible(true); feedbackLabel.setManaged(true);
        });
        Thread worker = new Thread(task, "tribunaltrack-milestone-choices"); worker.setDaemon(true); worker.start();
    }

    private static void setActionVisible(Button button, boolean visible) {
        button.setVisible(visible);
        button.setManaged(visible);
    }

    private static void hideAction(Button button) {
        setActionVisible(button, false);
    }

    static String formatDate(LocalDate value) {
        return value == null ? "—" : DATE.format(value);
    }

    static String formatInstant(Instant value) {
        return value == null ? "—" : TIMESTAMP.format(value.atZone(ZoneId.systemDefault()));
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String value(String raw) {
        return isBlank(raw) ? "—" : raw;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }

    private static String statusStyle(String status) {
        String base = "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-padding: 3 10 3 10; "
                + "-fx-background-radius: 10; -fx-text-fill: #ffffff;";
        if (status == null) {
            return base + " -fx-background-color: #5b6b7c;";
        }
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "CLOSED" -> base + " -fx-background-color: #4b5563;";
            case "AWARDED", "DISBURSEMENT_PENDING", "COMPLIANCE_VERIFIED" ->
                    base + " -fx-background-color: #1f7a4d;";
            case "DRAFT" -> base + " -fx-background-color: #8a6d1f;";
            default -> base + " -fx-background-color: #1c4a72;";
        };
    }

    /** Renders a deadline's urgency with both a readable label and a restrained text colour. */
    private static final class UrgencyCell extends TableCell<DeadlineRecord, String> {
        @Override
        protected void updateItem(String urgency, boolean empty) {
            super.updateItem(urgency, empty);
            if (empty || urgency == null || urgency.isBlank()) {
                setText(DeadlineStatus.EMPTY);
                setStyle("");
            } else {
                setText(DeadlineStatus.urgencyLabel(urgency));
                setStyle(DeadlineStatus.urgencyStyle(urgency));
            }
        }
    }

    /** Snapshot of the read-only workflow endpoints, loaded together for one render. */
    private record Snapshot(WorkflowStatusRecord status,
                            List<DeadlineRecord> deadlines,
                            List<ComplianceRecord> compliance,
                            List<ExtensionRecord> extensions) {
    }
}

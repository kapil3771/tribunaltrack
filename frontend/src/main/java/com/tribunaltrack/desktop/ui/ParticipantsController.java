package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.activation.StakeholderActivationApi;
import com.tribunaltrack.desktop.api.activation.dto.ActivationIssuedRecord;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.cases.dto.CreateParticipantRequest;
import com.tribunaltrack.desktop.api.cases.dto.CreateStakeholderRequest;
import com.tribunaltrack.desktop.api.cases.dto.ParticipantRecord;
import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.StakeholderLink;
import com.tribunaltrack.desktop.api.cases.dto.AssignableAccount;
import com.tribunaltrack.desktop.api.cases.dto.InsurancePolicyRecord;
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
import javafx.stage.Window;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Participants &amp; Stakeholders section of the case detail. Shows the case's persons and their
 * stakeholder role links, plus the authenticated participant-access assignments (verified user
 * accounts linked to this case). Staff holding {@code PARTICIPANT_ASSIGN} may assign an
 * Owner/Claimant, Insurance Officer or SLSA account; the backend validates each association.
 */
public final class ParticipantsController {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    private static final List<String> STAKEHOLDER_ROLES = List.of("OWNER", "CLAIMANT", "DRIVER", "VICTIM", "WITNESS", "LEGAL_REPRESENTATIVE");
    private static final List<String> ASSIGNABLE_ROLES = List.of("OWNER", "CLAIMANT", "INSURER", "SLSA");

    private final CaseApi caseApi;
    private final StakeholderActivationApi activationApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState state;
    private LoadResult lastResult = new LoadResult(List.of(), List.of(), List.of(), List.of());
    private boolean busy;
    private boolean canAssign;
    private boolean canCreateStakeholders;
    private boolean canVerifyStakeholders;
    private Long pendingRecordId;
    private String pendingKind;

    void openRecord(String kind, Long id) { pendingKind = kind; pendingRecordId = id; if (!busy) focusRecord(); }
    private void focusRecord() {
        if (pendingRecordId == null) return;
        if ("ASSIGNMENTS".equals(pendingKind)) assignmentTable.getItems().stream().filter(p -> pendingRecordId.equals(p.id()))
                .findFirst().ifPresent(p -> { assignmentTable.getSelectionModel().select(p); assignmentTable.scrollTo(p); });
        else participantTable.getItems().stream().filter(p -> pendingRecordId.equals(p.personId()))
                .findFirst().ifPresent(p -> { participantTable.getSelectionModel().select(p); participantTable.scrollTo(p); });
    }

    @FXML private Label feedbackLabel;
    @FXML private Label ownerAmbiguityLabel;
    @FXML private Button refreshButton;
    @FXML private TableView<ParticipantRow> participantTable;
    @FXML private TableColumn<ParticipantRow, String> nameColumn;
    @FXML private TableColumn<ParticipantRow, String> rolesColumn;
    @FXML private TableColumn<ParticipantRow, String> mobileColumn;
    @FXML private TableColumn<ParticipantRow, String> emailColumn;
    @FXML private TableColumn<ParticipantRow, String> addressColumn;
    @FXML private TableColumn<ParticipantRow, String> aadhaarColumn;
    @FXML private TableColumn<ParticipantRow, String> panColumn;
    @FXML private TableColumn<ParticipantRow, String> verificationColumn;
    @FXML private TableColumn<ParticipantRow, String> verifiedAtColumn;
    @FXML private Button registerStakeholderButton;
    @FXML private Button verifyStakeholderButton;
    @FXML private Button correctStakeholderButton;
    @FXML private Button addRoleButton;
    @FXML private Button revokeParticipantButton;
    @FXML private Button assignParticipantButton;
    @FXML private Button provisionAccountButton;
    @FXML private TableView<ParticipantRecord> assignmentTable;
    @FXML private TableColumn<ParticipantRecord, String> assignedUserColumn;
    @FXML private TableColumn<ParticipantRecord, String> assignedRoleColumn;
    @FXML private TableColumn<ParticipantRecord, String> assignedStakeholderColumn;
    @FXML private TableColumn<ParticipantRecord, String> assignedVerifiedColumn;
    @FXML private TableColumn<ParticipantRecord, String> assignedAtColumn;
    @FXML private TableColumn<ParticipantRecord, String> assignedStateColumn;
    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public ParticipantsController(CaseApi caseApi, StakeholderActivationApi activationApi,
                                  AuthService authService, Navigator navigator, long caseId) {
        this.caseApi = caseApi;
        this.activationApi = activationApi;
        this.authService = authService;
        this.navigator = navigator;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);
        participantTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        assignmentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        canAssign = Capabilities.from(authService).canAssignParticipants();
        canCreateStakeholders = Capabilities.from(authService).canCreateStakeholders();
        canVerifyStakeholders = Capabilities.from(authService).canVerifyStakeholders();
        boolean update = Capabilities.from(authService).canUpdateStakeholders();
        correctStakeholderButton.setVisible(update); correctStakeholderButton.setManaged(update);
        addRoleButton.setVisible(update); addRoleButton.setManaged(update);
        revokeParticipantButton.setVisible(canAssign); revokeParticipantButton.setManaged(canAssign);
        registerStakeholderButton.setVisible(canCreateStakeholders);
        registerStakeholderButton.setManaged(canCreateStakeholders);
        verifyStakeholderButton.setVisible(canVerifyStakeholders);
        verifyStakeholderButton.setManaged(canVerifyStakeholders);
        verifyStakeholderButton.setDisable(true);
        assignParticipantButton.setVisible(canAssign);
        assignParticipantButton.setManaged(canAssign);
        provisionAccountButton.setVisible(canAssign);
        provisionAccountButton.setManaged(canAssign);

        nameColumn.setCellValueFactory(c -> text(c.getValue().name()));
        rolesColumn.setCellValueFactory(c -> text(formatRoles(c.getValue().roles())));
        mobileColumn.setCellValueFactory(c -> text(c.getValue().mobile()));
        emailColumn.setCellValueFactory(c -> text(c.getValue().email()));
        addressColumn.setCellValueFactory(c -> text(c.getValue().address()));
        aadhaarColumn.setCellValueFactory(c -> text(c.getValue().aadhaarMasked()));
        panColumn.setCellValueFactory(c -> text(c.getValue().pan()));
        verificationColumn.setCellValueFactory(c -> text(c.getValue().verificationStatus()));
        verifiedAtColumn.setCellValueFactory(c -> text(dateTime(c.getValue().verifiedAt())));
        participantTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> updateVerifyState());

        assignedUserColumn.setCellValueFactory(c -> text("User #" + c.getValue().userId()));
        assignedRoleColumn.setCellValueFactory(c -> text(c.getValue().participantRole()));
        assignedStakeholderColumn.setCellValueFactory(c -> text(
                c.getValue().personId() == null ? null : "Person #" + c.getValue().personId()));
        assignedVerifiedColumn.setCellValueFactory(c -> text(c.getValue().verificationStatus()));
        assignedAtColumn.setCellValueFactory(c -> text(dateTime(c.getValue().assignedAt())));
        assignedStateColumn.setCellValueFactory(c -> text(c.getValue().active() ? "Active" : "Revoked"));
        assignmentTable.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> updateVerifyState());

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

    @FXML
    private void onAssignParticipant() {
        AssignmentInput input = promptForAssignment();
        if (input == null) {
            return;
        }
        setBusy(true, "Assigning participant…");
        String token = authService.accessToken().orElse(null);
        Task<ParticipantRecord> task = new Task<>() {
            @Override
            protected ParticipantRecord call() throws Exception {
                return caseApi.assignParticipant(caseId,
                        new CreateParticipantRequest(input.userId(), input.participantRole(),
                                input.insurancePolicyId(), input.personId()), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            ParticipantRecord saved = task.getValue();
            info("Assigned User #" + saved.userId() + " as " + saved.participantRole() + " on this case.");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), "Could not assign participant");
        });
        start(task, "tribunaltrack-participant-assign");
    }

    @FXML
    private void onProvisionAccount() {
        ActivationInput input = promptForActivation();
        if (input == null) {
            return;
        }
        setBusy(true, "Issuing activation code…");
        String token = authService.accessToken().orElse(null);
        Task<ActivationIssuedRecord> task = new Task<>() {
            @Override
            protected ActivationIssuedRecord call() throws Exception {
                return activationApi.initiate(caseId, input.personId(), input.username(), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            showIssuedActivation(task.getValue());
            info("Issued a one-time activation code for " + task.getValue().username()
                    + ". Hand it over in person; it is not stored in clear.");
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), "Could not issue an activation code");
        });
        start(task, "tribunaltrack-stakeholder-activation");
    }

    @FXML
    private void onRegisterStakeholder() {
        StakeholderInput input = promptForStakeholder();
        if (input == null) {
            return;
        }
        setBusy(true, "Recording stakeholder details…");
        String token = authService.accessToken().orElse(null);
        Task<PersonRecord> task = new Task<>() {
            @Override
            protected PersonRecord call() throws Exception {
                return caseApi.createStakeholder(caseId, new CreateStakeholderRequest(
                        input.role(), input.name(), input.address(), input.mobile(),
                        input.email(), input.aadhaar(), input.pan()), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            PersonRecord saved = task.getValue();
            info("Recorded " + saved.name() + " as " + input.role()
                    + ". Use Verify selected after checking identity and the relationship to the case.");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), "Could not record stakeholder details");
        });
        start(task, "tribunaltrack-stakeholder-register");
    }

    @FXML
    private void onVerifyStakeholder() {
        ParticipantRow selected = participantTable.getSelectionModel().getSelectedItem();
        if (selected == null || selected.isVerified() || !canVerifyStakeholders) {
            return;
        }
        if (!confirmVerification(selected)) {
            return;
        }
        setBusy(true, "Recording verification…");
        String token = authService.accessToken().orElse(null);
        Task<PersonRecord> task = new Task<>() {
            @Override
            protected PersonRecord call() throws Exception {
                return caseApi.verifyPerson(caseId, selected.personId(), token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            info("Verified " + selected.name() + " (Person #" + selected.personId()
                    + "). The verification is audited.");
            load();
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), "Could not verify stakeholder");
        });
        start(task, "tribunaltrack-stakeholder-verify");
    }

    @FXML private void onCorrectStakeholder() {
        ParticipantRow person = participantTable.getSelectionModel().getSelectedItem();
        if (person == null || !Capabilities.from(authService).canUpdateStakeholders()) return;
        setBusy(true, "Loading correction evidence…");
        Task<List<com.tribunaltrack.desktop.api.documents.dto.DocumentRecord>> task = new Task<>() {
            @Override protected List<com.tribunaltrack.desktop.api.documents.dto.DocumentRecord> call() throws Exception {
                return caseApi.documents().listDocuments(caseId, authService.accessToken().orElse(null));
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false, null);
            var docs = task.getValue().stream().filter(d -> "AVAILABLE".equals(d.status()) && d.latestVersionNumber() > 0)
                    .map(d -> new CaptureDialog.Choice(d.id(), d.category() + " — " + d.title())).toList();
            var fields = List.of(CaptureDialog.Field.text("name", "Correct name", true),
                    CaptureDialog.Field.area("address", "Address", false), CaptureDialog.Field.text("mobile", "Mobile", false),
                    CaptureDialog.Field.text("email", "Email", false), CaptureDialog.Field.area("reason", "Correction reason", true),
                    CaptureDialog.Field.choice("evidenceDocumentId", "Supporting discrepancy document", true, docs));
            new CaptureDialog(window(), "Correct party details", fields, CaptureDialog.snapshot(person),
                    "The person, role links, identity references and assignment history remain. "
                    + "Encrypted before/after details are audited. Re-verify the amended person before they act again.")
                    .saveWith(values -> caseApi.correctStakeholder(caseId, person.personId(),
                                    CaptureDialog.convert(values, com.tribunaltrack.desktop.api.cases.dto.CorrectStakeholderRequest.class),
                                    authService.accessToken().orElse(null)),
                            saved -> { info("Correction saved. Verify the amended party before resuming participant actions."); load(); },
                            ex -> { authService.invalidateSession(); navigator.showLogin(); });
        });
        task.setOnFailed(e -> { setBusy(false, null); fail(task.getException(), "Could not load correction evidence"); });
        start(task, "tribunaltrack-party-correction");
    }

    @FXML private void onAddRole() {
        ParticipantRow person = participantTable.getSelectionModel().getSelectedItem();
        if (person == null || !Capabilities.from(authService).canUpdateStakeholders()) return;
        var choices = STAKEHOLDER_ROLES.stream().filter(r -> !person.roles().contains(r))
                .map(r -> new CaptureDialog.Choice(r, r.replace('_', ' '))).toList();
        new CaptureDialog(window(), "Add role to existing person", List.of(
                CaptureDialog.Field.choice("role", "Additional role", true, choices)), java.util.Map.of(),
                "Use the same person for an owner who also drives, or an injured victim who claims. "
                + "Existing role links remain; multiple Owner records are not merged or removed.")
                .saveWith(values -> caseApi.addStakeholderRole(caseId, person.personId(), (String) values.get("role"),
                                authService.accessToken().orElse(null)), saved -> load(),
                        ex -> { authService.invalidateSession(); navigator.showLogin(); });
    }

    @FXML private void onRevokeParticipant() {
        ParticipantRecord assignment = assignmentTable.getSelectionModel().getSelectedItem();
        if (!canAssign || assignment == null || !assignment.active()) return;
        javafx.scene.control.Alert confirm = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION,
                "Revoke this participant's current access? The assignment and all submitted records remain in history.");
        confirm.initOwner(window());
        if (confirm.showAndWait().filter(b -> b == ButtonType.OK).isEmpty()) return;
        setBusy(true, "Revoking assignment…");
        Task<ParticipantRecord> task = new Task<>() {
            @Override protected ParticipantRecord call() throws Exception {
                return caseApi.revokeParticipant(caseId, assignment.id(), authService.accessToken().orElse(null));
            }
        };
        task.setOnSucceeded(e -> { setBusy(false, null); info("Assignment revoked; its history is retained."); load(); });
        task.setOnFailed(e -> { setBusy(false, null); fail(task.getException(), "Could not revoke assignment"); });
        start(task, "tribunaltrack-assignment-revoke");
    }

    private StakeholderInput promptForStakeholder() {
        Dialog<StakeholderInput> dialog = new Dialog<>();
        dialog.setTitle("Register stakeholder");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> role = new ComboBox<>(FXCollections.observableArrayList(STAKEHOLDER_ROLES));
        role.setMaxWidth(Double.MAX_VALUE);
        TextField name = new TextField();
        name.setPromptText("Full name as shown on the identity document");
        TextField mobile = new TextField();
        mobile.setPromptText("Mobile number (optional)");
        TextField email = new TextField();
        email.setPromptText("Email address (optional)");
        TextField address = new TextField();
        address.setPromptText("Address (optional)");
        TextField aadhaar = new TextField();
        aadhaar.setPromptText("Aadhaar number (optional)");
        TextField pan = new TextField();
        pan.setPromptText("PAN (optional)");

        Label hint = new Label("Record the owner and each claimant against this case. Only the "
                + "role and name are required; missing contact or identity details can be supplied "
                + "later. A recorded stakeholder stays UNVERIFIED until authorized investigating staff verify the "
                + "identity in person — registration alone never grants access.");
        hint.getStyleClass().add("module-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(480);
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(480);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Stakeholder role"), role);
        grid.addRow(1, new Label("Name"), name);
        grid.addRow(2, new Label("Mobile"), mobile);
        grid.addRow(3, new Label("Email"), email);
        grid.addRow(4, new Label("Address"), address);
        grid.addRow(5, new Label("Aadhaar"), aadhaar);
        grid.addRow(6, new Label("PAN"), pan);
        grid.add(hint, 1, 7);
        grid.add(error, 1, 8);
        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String validation = null;
            if (role.getValue() == null) {
                validation = "Select the stakeholder's role on this case.";
            } else if (name.getText() == null || name.getText().isBlank()) {
                validation = "Enter the stakeholder's name.";
            }
            if (validation != null) {
                error.setText(validation);
                error.setVisible(true);
                error.setManaged(true);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button != ButtonType.OK ? null
                : new StakeholderInput(role.getValue(), name.getText().trim(),
                        blankToNull(address.getText()), blankToNull(mobile.getText()),
                        blankToNull(email.getText()), blankToNull(aadhaar.getText()),
                        blankToNull(pan.getText())));
        return dialog.showAndWait().orElse(null);
    }

    private boolean confirmVerification(ParticipantRow row) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Verify stakeholder identity");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Label message = new Label("Confirm that you have checked " + row.name()
                + " (Person #" + row.personId() + ")'s identity and relationship to this case.\n\n"
                + "Verification is audited and lets this record back a case assignment or "
                + "account activation. It does not determine compensation entitlement. "
                + "Editing the record later resets it to unverified.");
        message.setWrapText(true);
        message.setMaxWidth(440);
        VBox content = new VBox(message);
        content.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(content);
        return dialog.showAndWait().filter(button -> button == ButtonType.OK).isPresent();
    }

    private ActivationInput promptForActivation() {
        Dialog<ActivationInput> dialog = new Dialog<>();
        dialog.setTitle("Provision stakeholder account");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<ParticipantRow> stakeholder = stakeholderChooser();
        TextField username = new TextField();
        username.setPromptText("Username the stakeholder will sign in with");

        Label hint = new Label("Verify the stakeholder's identity in person, then issue a single-use "
                + "code. The role is derived from the pre-registered stakeholder record; the "
                + "stakeholder chooses their own password and the account is linked to this case only.");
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
        grid.addRow(0, new Label("Stakeholder record"), stakeholder);
        grid.addRow(1, new Label("Username"), username);
        grid.add(hint, 1, 2);
        grid.add(error, 1, 3);
        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String validation = null;
            if (stakeholder.getValue() == null) {
                validation = "Select the verified stakeholder record.";
            } else if (username.getText() == null || username.getText().isBlank()) {
                validation = "Enter the username the stakeholder will use to sign in.";
            }
            if (validation != null) {
                error.setText(validation);
                error.setVisible(true);
                error.setManaged(true);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button != ButtonType.OK ? null
                : new ActivationInput(stakeholder.getValue().personId(), username.getText().trim()));
        return dialog.showAndWait().orElse(null);
    }

    private ComboBox<ParticipantRow> stakeholderChooser() {
        ComboBox<ParticipantRow> stakeholder = new ComboBox<>();
        stakeholder.setMaxWidth(Double.MAX_VALUE);
        stakeholder.setPromptText("Select the pre-registered stakeholder record");
        List<ParticipantRow> eligible = lastResult.rows().stream()
                .filter(ParticipantRow::isVerified)
                .filter(row -> row.roles().contains("OWNER")
                        || row.roles().contains("CLAIMANT")
                        || row.roles().contains("VICTIM"))
                .toList();
        stakeholder.setPromptText(eligible.isEmpty()
                ? "No verified owner/claimant records — authorized staff must verify one"
                : "Select the pre-registered stakeholder record");
        stakeholder.setItems(FXCollections.observableArrayList(eligible));
        stakeholder.setCellFactory(list -> stakeholderCell());
        stakeholder.setButtonCell(stakeholderCell());
        return stakeholder;
    }

    private static javafx.scene.control.ListCell<ParticipantRow> stakeholderCell() {
        return new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(ParticipantRow row, boolean empty) {
                super.updateItem(row, empty);
                setText(empty || row == null ? null
                        : row.name() + " — " + formatRoles(row.roles()) + " (Person #" + row.personId() + ")");
            }
        };
    }

    private void showIssuedActivation(ActivationIssuedRecord issued) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Activation code issued");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        TextArea code = new TextArea(issued.code());
        code.setEditable(false);
        code.setWrapText(true);
        code.setPrefRowCount(2);
        Label details = new Label("Username: " + issued.username()
                + "\nRole: " + issued.participantRole()
                + "\nExpires: " + dateTime(issued.expiresAt())
                + "\n\nHand this code over in person. Only its hash is stored by the server.");
        details.setWrapText(true);
        VBox content = new VBox(10, details, code);
        content.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(content);
        dialog.showAndWait();
    }

    private AssignmentInput promptForAssignment() {
        Dialog<AssignmentInput> dialog = new Dialog<>();
        dialog.setTitle("Assign case participant");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> role = new ComboBox<>(FXCollections.observableArrayList(ASSIGNABLE_ROLES));
        role.setValue("OWNER");
        role.setMaxWidth(Double.MAX_VALUE);
        ComboBox<ParticipantRow> stakeholder = new ComboBox<>();
        stakeholder.setMaxWidth(Double.MAX_VALUE);
        stakeholder.setPromptText("Select the pre-registered stakeholder record");
        ComboBox<AssignableAccount> account = new ComboBox<>();
        account.setMaxWidth(Double.MAX_VALUE);
        account.setPromptText("Select an existing account");
        ComboBox<InsurancePolicyRecord> policy = new ComboBox<>(
                FXCollections.observableArrayList(lastResult.policies()));
        policy.setMaxWidth(Double.MAX_VALUE);
        policy.setPromptText("Select the policy on this case");

        Runnable refreshStakeholders = () -> {
            List<ParticipantRow> matching = lastResult.rows().stream()
                    .filter(ParticipantRow::isVerified)
                    .filter(row -> row.roles().contains(role.getValue())
                            || ("CLAIMANT".equals(role.getValue()) && row.roles().contains("VICTIM")))
                    .toList();
            stakeholder.setItems(FXCollections.observableArrayList(matching));
            stakeholder.setPromptText(matching.isEmpty()
                    ? "No verified " + role.getValue() + " records — authorized staff must verify one"
                    : "Select the pre-registered stakeholder record");
            stakeholder.setValue(null);
            stakeholder.setDisable(!STAKEHOLDER_ROLES.contains(role.getValue()));
            policy.setDisable(!"INSURER".equals(role.getValue()));
            policy.setValue(null);
            String accountRole = switch (role.getValue()) {
                case "INSURER" -> "INSURANCE_OFFICER";
                case "SLSA" -> "SLSA_REP";
                default -> role.getValue();
            };
            account.setItems(FXCollections.observableArrayList(lastResult.accounts().stream()
                    .filter(candidate -> accountRole.equals(candidate.role())).toList()));
            account.setValue(null);
        };
        role.valueProperty().addListener((obs, old, now) -> refreshStakeholders.run());
        refreshStakeholders.run();
        stakeholder.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(ParticipantRow row, boolean empty) {
                super.updateItem(row, empty);
                setText(empty || row == null ? null
                        : row.name() + " (Person #" + row.personId() + ")");
            }
        });
        stakeholder.setButtonCell(new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(ParticipantRow row, boolean empty) {
                super.updateItem(row, empty);
                setText(empty || row == null ? null
                        : row.name() + " (Person #" + row.personId() + ")");
            }
        });

        Label hint = new Label("Select the account that represents this participant. Owners and Claimants "
                + "require a verified stakeholder record. Insurance Officers require the matching policy "
                + "on this case. The assignment grants access within this case only.");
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
        grid.addRow(0, new Label("Participant role"), role);
        grid.addRow(1, new Label("Stakeholder record"), stakeholder);
        grid.addRow(2, new Label("Existing account"), account);
        grid.addRow(3, new Label("Insurance policy"), policy);
        grid.add(hint, 1, 4);
        grid.add(error, 1, 5);
        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            String validation = account.getValue() == null ? "Select the intended account." : null;
            if (validation == null && STAKEHOLDER_ROLES.contains(role.getValue())
                    && stakeholder.getValue() == null) {
                validation = "Select the stakeholder record this account represents.";
            }
            if (validation == null && "INSURER".equals(role.getValue()) && policy.getValue() == null) {
                validation = "Select the insurance policy this officer represents on the case.";
            }
            if (validation != null) {
                error.setText(validation);
                error.setVisible(true);
                error.setManaged(true);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            return new AssignmentInput(account.getValue().userId(), role.getValue(),
                    STAKEHOLDER_ROLES.contains(role.getValue()) ? stakeholder.getValue().personId() : null,
                    "INSURER".equals(role.getValue()) ? policy.getValue().id() : null);
        });

        return dialog.showAndWait().orElse(null);
    }

    private void updateVerifyState() {
        ParticipantRow selected = participantTable.getSelectionModel().getSelectedItem();
        verifyStakeholderButton.setDisable(
                busy || !canVerifyStakeholders || selected == null || selected.isVerified());
        correctStakeholderButton.setDisable(busy || selected == null);
        addRoleButton.setDisable(busy || selected == null);
        ParticipantRecord assignment = assignmentTable.getSelectionModel().getSelectedItem();
        revokeParticipantButton.setDisable(busy || assignment == null || !assignment.active());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void load() {
        if (busy) {
            return;
        }
        setBusy(true, null);
        state.showLoading("Loading participants…");
        participantTable.setVisible(false);
        participantTable.setManaged(false);
        assignmentTable.setVisible(false);
        assignmentTable.setManaged(false);
        refreshButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<LoadResult> task = new Task<>() {
            @Override
            protected LoadResult call() throws Exception {
                List<PersonRecord> persons = caseApi.listPersons(caseId, token);
                List<StakeholderLink> links = caseApi.listStakeholders(caseId, token);
                List<ParticipantRecord> assignments = caseApi.listParticipants(caseId, token);
                List<AssignableAccount> accounts = canAssign
                        ? caseApi.listAssignableAccounts(caseId, token) : List.of();
                List<InsurancePolicyRecord> policies = canAssign
                        ? caseApi.listInsurancePolicies(caseId, token) : List.of();
                return new LoadResult(ParticipantAssembler.assemble(persons, links), assignments,
                        accounts, policies);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            LoadResult result = task.getValue();
            lastResult = result;
            boolean ambiguousOwner = result.rows().stream()
                    .filter(row -> row.roles().contains("OWNER")).count() > 1;
            ownerAmbiguityLabel.setVisible(ambiguousOwner);
            ownerAmbiguityLabel.setManaged(ambiguousOwner);
            participantTable.setItems(FXCollections.observableArrayList(result.rows()));
            assignmentTable.setItems(FXCollections.observableArrayList(result.assignments()));
            participantTable.getSelectionModel().clearSelection();
            updateVerifyState();
            if (result.rows().isEmpty()) {
                state.showMessage("No participants recorded",
                        "This case has no stakeholders or persons recorded yet.", false);
            } else {
                state.hide();
                participantTable.setVisible(true);
                participantTable.setManaged(true);
            }
            if (!result.assignments().isEmpty()) {
                assignmentTable.setVisible(true);
                assignmentTable.setManaged(true);
            }
            focusRecord();
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), "Could not load participants");
        });

        start(task, "tribunaltrack-participants");
    }

    private void fail(Throwable cause, String context) {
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
        error(context + ": " + message);
        state.showMessage(context, message, true);
    }

    private void setBusy(boolean value, String message) {
        busy = value;
        refreshButton.setDisable(busy);
        registerStakeholderButton.setDisable(busy);
        assignParticipantButton.setDisable(busy);
        provisionAccountButton.setDisable(busy);
        updateVerifyState();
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
        return participantTable.getScene() == null ? null : participantTable.getScene().getWindow();
    }

    private static void start(Task<?> task, String name) {
        Thread worker = new Thread(task, name);
        worker.setDaemon(true);
        worker.start();
    }

    private static String formatRoles(List<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return null;
        }
        return roles.stream().map(role -> role.replace('_', ' ')).collect(Collectors.joining(", "));
    }

    private static String dateTime(Instant value) {
        return value == null ? null : DATE_TIME.format(value);
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }

    private record LoadResult(List<ParticipantRow> rows, List<ParticipantRecord> assignments,
                              List<AssignableAccount> accounts, List<InsurancePolicyRecord> policies) {
    }

    private record AssignmentInput(long userId, String participantRole, Long personId, Long insurancePolicyId) {
    }

    private record ActivationInput(long personId, String username) {
    }

    private record StakeholderInput(String role, String name, String address, String mobile,
                                    String email, String aadhaar, String pan) {
    }
}

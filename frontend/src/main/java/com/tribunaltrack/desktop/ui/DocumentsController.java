package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.documents.DocumentApi;
import com.tribunaltrack.desktop.api.documents.dto.DocumentRecord;
import com.tribunaltrack.desktop.api.documents.dto.DocumentVersionRecord;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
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
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Documents section of the case workspace: list, upload (new document or new version),
 * download a chosen version to a user-selected destination, and view version history.
 *
 * <p>Deletion (archive) and visibility reclassification are intentionally out of scope for
 * this iteration. Authorization is enforced server-side; this client only surfaces 401/403.
 */
public final class DocumentsController {

    /** Backend limit: {@code DocumentUploadService.MAX_SIZE_BYTES}. */
    private static final long MAX_SIZE_BYTES = 50L * 1024 * 1024;

    /** Backend-allowed, magic-byte-verified content types. */
    private static final List<String> ALLOWED_CATEGORIES = List.of(
            "FIR_COPY", "SITE_PLAN_IMAGE", "MECH_INSP_REPORT", "SECTION_173_REPORT", "MLC", "PMR",
            "DRIVING_LICENCE", "REGISTRATION_CERTIFICATE", "INSURANCE_POLICY", "VERIFICATION_REPORT",
            "BANK_ACCOUNT_PROOF", "INCOME_PROOF", "MEDICAL_RECORD", "PHOTOGRAPH", "VIDEO", "FORM_PDF",
            "OTHER");

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    private final DocumentApi documentApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState documentsState;
    private LoadState versionsState;
    private FileChooser chooser;
    private boolean busy;
    private boolean canUpload;
    private boolean canUploadVersion;
    private Long pendingDocumentId;
    private Integer pendingVersion;

    void openRecord(Long id, Integer version) {
        pendingDocumentId = id; pendingVersion = version;
        if (id != null) {
            selectDocument(id);
            var selected = documentTable.getSelectionModel().getSelectedItem();
            if (selected != null && id.equals(selected.id())) loadVersions(selected);
        }
    }

    @FXML private Label feedbackLabel;
    @FXML private ProgressIndicator busyIndicator;
    @FXML private Button uploadButton;
    @FXML private Button visibilityButton;
    @FXML private Button downloadLatestButton;
    @FXML private Button refreshDocumentsButton;

    @FXML private TableView<DocumentRecord> documentTable;
    @FXML private TableColumn<DocumentRecord, String> docIdColumn;
    @FXML private TableColumn<DocumentRecord, String> titleColumn;
    @FXML private TableColumn<DocumentRecord, String> categoryColumn;
    @FXML private TableColumn<DocumentRecord, String> statusColumn;
    @FXML private TableColumn<DocumentRecord, String> latestVersionColumn;
    @FXML private TableColumn<DocumentRecord, String> visibilityColumn;
    @FXML private TableColumn<DocumentRecord, String> policyColumn;
    @FXML private TableColumn<DocumentRecord, String> createdColumn;
    @FXML private VBox documentsStatePane;
    @FXML private ProgressIndicator documentsSpinner;
    @FXML private Label documentsStateTitle;
    @FXML private Label documentsStateMessage;
    @FXML private Button documentsRetryButton;

    @FXML private Button uploadVersionButton;
    @FXML private Button downloadVersionButton;
    @FXML private Button refreshVersionsButton;
    @FXML private TableView<DocumentVersionRecord> versionTable;
    @FXML private TableColumn<DocumentVersionRecord, String> versionColumn;
    @FXML private TableColumn<DocumentVersionRecord, String> filenameColumn;
    @FXML private TableColumn<DocumentVersionRecord, String> mimeColumn;
    @FXML private TableColumn<DocumentVersionRecord, String> sizeColumn;
    @FXML private TableColumn<DocumentVersionRecord, String> hashColumn;
    @FXML private TableColumn<DocumentVersionRecord, String> uploadedByColumn;
    @FXML private TableColumn<DocumentVersionRecord, String> uploadedAtColumn;
    @FXML private VBox versionsStatePane;
    @FXML private ProgressIndicator versionsSpinner;
    @FXML private Label versionsStateTitle;
    @FXML private Label versionsStateMessage;
    @FXML private Button versionsRetryButton;

    public DocumentsController(DocumentApi documentApi, AuthService authService, Navigator navigator, long caseId) {
        this.documentApi = documentApi;
        this.authService = authService;
        this.navigator = navigator;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        documentsState = new LoadState(documentsStatePane, documentsSpinner, documentsStateTitle,
                documentsStateMessage, documentsRetryButton);
        versionsState = new LoadState(versionsStatePane, versionsSpinner, versionsStateTitle,
                versionsStateMessage, versionsRetryButton);

        chooser = new FileChooser();
        chooser.setTitle("Select document");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Allowed documents (*.pdf, *.jpg, *.jpeg, *.png, *.mp4)", "*.pdf", "*.jpg", "*.jpeg", "*.png", "*.mp4"));

        Capabilities capabilities = Capabilities.from(authService);
        canUpload = capabilities.canUploadDocuments();
        visibilityButton.setVisible(canUpload); visibilityButton.setManaged(canUpload);
        canUploadVersion = capabilities.canUploadDocumentVersions();
        uploadButton.setDisable(!canUpload);

        buildDocumentColumns();
        buildVersionColumns();

        documentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        versionTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        documentTable.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            updateSelectionState();
            loadVersions(selected);
        });
        versionTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> updateSelectionState());

        documentsState.showLoading("Loading documents…");
        versionsState.showMessage("No document selected", "Select a document to view its version history.", false);
        loadDocuments(null);
    }

    private void buildDocumentColumns() {
        docIdColumn.setCellValueFactory(c -> text(str(c.getValue().id())));
        titleColumn.setCellValueFactory(c -> text(c.getValue().title()));
        categoryColumn.setCellValueFactory(c -> text(c.getValue().category()));
        statusColumn.setCellValueFactory(c -> text(c.getValue().status()));
        latestVersionColumn.setCellValueFactory(c -> text(str(c.getValue().latestVersionNumber())));
        visibilityColumn.setCellValueFactory(c -> text(c.getValue().visibility()));
        policyColumn.setCellValueFactory(c -> text(str(c.getValue().insurancePolicyId())));
        createdColumn.setCellValueFactory(c -> text(dateTime(c.getValue().createdAt())));
    }

    private void buildVersionColumns() {
        versionColumn.setCellValueFactory(c -> text(str(c.getValue().versionNumber())));
        filenameColumn.setCellValueFactory(c -> text(c.getValue().originalFilename()));
        mimeColumn.setCellValueFactory(c -> text(c.getValue().mimeType()));
        sizeColumn.setCellValueFactory(c -> text(humanSize(c.getValue().sizeBytes())));
        hashColumn.setCellValueFactory(c -> text(c.getValue().sha256Hash()));
        uploadedByColumn.setCellValueFactory(c -> text(str(c.getValue().uploadedBy())));
        uploadedAtColumn.setCellValueFactory(c -> text(dateTime(c.getValue().uploadedAt())));
    }

    // ---------- listing ----------

    @FXML
    private void onRefreshDocuments() {
        loadDocuments(documentTable.getSelectionModel().getSelectedItem() == null
                ? null : documentTable.getSelectionModel().getSelectedItem().id());
    }

    @FXML
    private void onRetryDocuments() {
        onRefreshDocuments();
    }

    @FXML
    private void onRefreshVersions() {
        DocumentRecord selected = documentTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            loadVersions(selected);
        }
    }

    @FXML
    private void onRetryVersions() {
        onRefreshVersions();
    }

    private void loadDocuments(Long selectIdAfterLoad) {
        documentsState.showLoading("Loading documents…");
        documentTable.setVisible(false);
        documentTable.setManaged(false);
        String token = authService.accessToken().orElse(null);

        Task<List<DocumentRecord>> task = new Task<>() {
            @Override
            protected List<DocumentRecord> call() throws Exception {
                return documentApi.listDocuments(caseId, token);
            }
        };
        task.setOnSucceeded(event -> {
            List<DocumentRecord> rows = task.getValue();
            documentTable.setItems(FXCollections.observableArrayList(rows));
            invalidateSelection();
            if (rows.isEmpty()) {
                documentsState.showMessage("No documents",
                        "No documents have been uploaded for this case yet.", false);
            } else {
                documentsState.hide();
                documentTable.setVisible(true);
                documentTable.setManaged(true);
            }
            Long target = pendingDocumentId == null ? selectIdAfterLoad : pendingDocumentId;
            if (target != null) {
                selectDocument(target);
            }
        });
        task.setOnFailed(event -> fail(task.getException(), documentsState, "Could not load documents"));

        start(task, "tribunaltrack-documents-list");
    }

    private void loadVersions(DocumentRecord document) {
        if (document == null) {
            invalidateSelection();
            versionsState.showMessage("No document selected",
                    "Select a document to view its version history.", false);
            return;
        }
        versionsState.showLoading("Loading versions…");
        versionTable.setVisible(false);
        versionTable.setManaged(false);
        String token = authService.accessToken().orElse(null);
        long documentId = document.id();

        Task<List<DocumentVersionRecord>> task = new Task<>() {
            @Override
            protected List<DocumentVersionRecord> call() throws Exception {
                return documentApi.listVersions(documentId, token);
            }
        };
        task.setOnSucceeded(event -> {
            var selected = documentTable.getSelectionModel().getSelectedItem();
            if (selected == null || !java.util.Objects.equals(selected.id(), documentId)) return;
            List<DocumentVersionRecord> rows = task.getValue();
            versionTable.setItems(FXCollections.observableArrayList(rows));
            if (rows.isEmpty()) {
                versionsState.showMessage("No versions",
                        "This document has no versions on record.", false);
            } else {
                versionsState.hide();
                versionTable.setVisible(true);
                versionTable.setManaged(true);
            }
            updateSelectionState();
            if (java.util.Objects.equals(pendingDocumentId, documentId) && pendingVersion != null) {
                rows.stream().filter(v -> v.versionNumber() == pendingVersion).findFirst().ifPresent(v -> {
                    versionTable.getSelectionModel().select(v); versionTable.scrollTo(v);
                });
                pendingDocumentId = null; pendingVersion = null;
            }
        });
        task.setOnFailed(event -> fail(task.getException(), versionsState, "Could not load versions"));

        start(task, "tribunaltrack-document-versions");
    }

    // ---------- upload ----------

    @FXML
    private void onUploadDocument() {
        Window window = window();
        File file = chooser.showOpenDialog(window);
        if (file == null) {
            return;
        }
        String mime = mimeFor(file.getName());
        if (mime == null) {
            error("Unsupported file type. Allowed: PDF, JPEG, PNG, MP4.");
            return;
        }
        if (file.length() > MAX_SIZE_BYTES) {
            error("File exceeds the backend limit of 50 MB.");
            return;
        }
        DocumentMeta meta = promptForMeta(defaultTitle(file.getName()));
        if (meta == null) {
            return;
        }

        setBusy(true, "Uploading " + file.getName() + "…");
        info("Uploading " + file.getName() + "…");
        byte[] content = readFile(file);
        if (content == null) {
            return;
        }
        String token = authService.accessToken().orElse(null);

        Task<DocumentVersionRecord> task = new Task<>() {
            @Override
            protected DocumentVersionRecord call() throws Exception {
                return documentApi.upload(caseId, meta.category(), meta.title(), file.getName(),
                        mime, content, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            DocumentVersionRecord version = task.getValue();
            info("Uploaded \"" + version.originalFilename() + "\" as version " + version.versionNumber() + ".");
            loadDocuments(version.documentId());
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), documentsState, "Upload failed");
        });
        start(task, "tribunaltrack-document-upload");
    }

    @FXML
    private void onUploadVersion() {
        DocumentRecord document = documentTable.getSelectionModel().getSelectedItem();
        if (document == null) {
            error("Select a document first.");
            return;
        }
        File file = chooser.showOpenDialog(window());
        if (file == null) {
            return;
        }
        String mime = mimeFor(file.getName());
        if (mime == null) {
            error("Unsupported file type. Allowed: PDF, JPEG, PNG, MP4.");
            return;
        }
        if (file.length() > MAX_SIZE_BYTES) {
            error("File exceeds the backend limit of 50 MB.");
            return;
        }
        byte[] content = readFile(file);
        if (content == null) {
            return;
        }
        setBusy(true, "Uploading new version…");
        info("Uploading new version of \"" + document.title() + "\"…");
        String token = authService.accessToken().orElse(null);

        Task<DocumentVersionRecord> task = new Task<>() {
            @Override
            protected DocumentVersionRecord call() throws Exception {
                return documentApi.uploadVersion(document.id(), file.getName(), mime, content, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            DocumentVersionRecord version = task.getValue();
            info("Uploaded version " + version.versionNumber() + " of \"" + document.title() + "\".");
            loadVersions(document);
            loadDocuments(document.id());
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), documentsState, "Version upload failed");
        });
        start(task, "tribunaltrack-document-version-upload");
    }

    // ---------- download ----------

    @FXML
    private void onDownloadLatest() {
        DocumentRecord document = documentTable.getSelectionModel().getSelectedItem();
        if (document == null) {
            error("Select a document first.");
            return;
        }
        downloadVersion(document, document.latestVersionNumber());
    }

    @FXML
    private void onDownloadSelectedVersion() {
        DocumentRecord document = documentTable.getSelectionModel().getSelectedItem();
        DocumentVersionRecord version = versionTable.getSelectionModel().getSelectedItem();
        if (document == null || version == null) {
            error("Select a document and a version to download.");
            return;
        }
        downloadVersion(document, version.versionNumber());
    }

    private void downloadVersion(DocumentRecord document, int versionNumber) {
        String suggested = suggestedFilename(document, versionNumber);
        File target = chooserForSave(suggested);
        if (target == null) {
            return;
        }
        setBusy(true, "Downloading…");
        info("Downloading \"" + document.title() + "\" version " + versionNumber + "…");
        String token = authService.accessToken().orElse(null);

        Task<DownloadedFile> task = new Task<>() {
            @Override
            protected DownloadedFile call() throws Exception {
                return documentApi.download(document.id(), versionNumber, token);
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false, null);
            DownloadedFile downloaded = task.getValue();
            try {
                writeAtomically(target.toPath(), downloaded.content());
                info("Downloaded " + downloaded.content().length + " bytes to " + target.getName() + ".");
            } catch (IOException e) {
                error("Downloaded but could not write file: " + e.getMessage());
            }
        });
        task.setOnFailed(event -> {
            setBusy(false, null);
            fail(task.getException(), documentsState, "Download failed");
        });
        start(task, "tribunaltrack-document-download");
    }

    static void writeAtomically(Path target, byte[] content) throws IOException {
        AtomicFiles.writeAtomically(target, content);
    }

    // ---------- helpers ----------

    private DocumentMeta promptForMeta(String defaultTitle) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Document details");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> category = new ComboBox<>(FXCollections.observableArrayList(ALLOWED_CATEGORIES));
        category.setValue("OTHER");
        category.setMaxWidth(Double.MAX_VALUE);
        TextField title = new TextField(defaultTitle);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Category"), category);
        grid.addRow(1, new Label("Title"), title);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.disableProperty().bind(title.textProperty().isEmpty());

        return dialog.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .map(button -> new DocumentMeta(category.getValue(), title.getText().trim()))
                .orElse(null);
    }

    @FXML private void onVisibility() {
        DocumentRecord document = documentTable.getSelectionModel().getSelectedItem();
        if (document == null || !canUpload) return;
        setBusy(true, "Loading document access choices…");
        Task<List<com.tribunaltrack.desktop.api.cases.dto.InsurancePolicyRecord>> task = new Task<>() {
            @Override protected List<com.tribunaltrack.desktop.api.cases.dto.InsurancePolicyRecord> call() throws Exception {
                return documentApi.cases().listInsurancePolicies(caseId, authService.accessToken().orElse(null));
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false, null);
            var scopes = List.of(new CaptureDialog.Choice("OWNER_OVERSIGHT_ONLY", "Case creator and Tribunal staff"),
                    new CaptureDialog.Choice("ASSIGNED_CASE_PARTICIPANTS", "All current case participants"),
                    new CaptureDialog.Choice("ASSIGNED_INSURER_POLICY", "Insurer assigned to one policy"));
            var policies = task.getValue().stream().map(p -> new CaptureDialog.Choice(p.id(), p.toString())).toList();
            new CaptureDialog(window(), "Document access scope", List.of(
                    CaptureDialog.Field.choice("visibility", "Who may read this document", true, scopes),
                    CaptureDialog.Field.choice("insurancePolicyId", "Policy (only for insurer scope)", false, policies)),
                    CaptureDialog.snapshot(document), "Share the signed source form with its authorized case participants "
                    + "so they can use it in guided capture. Policy-specific evidence remains limited to that insurer. "
                    + "Changing visibility preserves every document version.")
                    .saveWith(values -> documentApi.changeVisibility(document.id(), (String) values.get("visibility"),
                                    "ASSIGNED_INSURER_POLICY".equals(values.get("visibility")) && values.get("insurancePolicyId") != null
                                            ? ((Number) values.get("insurancePolicyId")).longValue() : null,
                                    authService.accessToken().orElse(null)),
                            saved -> loadDocuments(document.id()), ex -> { authService.invalidateSession(); navigator.showLogin(); });
        });
        task.setOnFailed(e -> { setBusy(false, null); fail(task.getException(), documentsState, "Could not load access choices"); });
        start(task, "tribunaltrack-document-visibility");
    }

    private File chooserForSave(String suggestedName) {
        FileChooser save = new FileChooser();
        save.setTitle("Save document as");
        save.setInitialFileName(suggestedName);
        return save.showSaveDialog(window());
    }

    private String suggestedFilename(DocumentRecord document, int versionNumber) {
        String name = versionTable.getSelectionModel().getSelectedItem() != null
                ? versionTable.getSelectionModel().getSelectedItem().originalFilename()
                : null;
        if (name == null || name.isBlank()) {
            String base = document.title() == null || document.title().isBlank()
                    ? "document-" + document.id() : document.title();
            name = base.replaceAll("[^A-Za-z0-9._-]", "_");
        }
        return "v" + versionNumber + "-" + name;
    }

    private byte[] readFile(File file) {
        try {
            return Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            error("Could not read the selected file: " + e.getMessage());
            return null;
        }
    }

    private static String mimeFor(String filename) {
        String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".mp4")) {
            return "video/mp4";
        }
        return null;
    }

    private static String defaultTitle(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private void updateSelectionState() {
        boolean hasDocument = documentTable.getSelectionModel().getSelectedItem() != null;
        boolean hasVersion = versionTable.getSelectionModel().getSelectedItem() != null;
        visibilityButton.setDisable(busy || !canUpload || !hasDocument);
        downloadLatestButton.setDisable(busy || !hasDocument || documentTable.getSelectionModel()
                .getSelectedItem().latestVersionNumber() < 1);
        uploadVersionButton.setDisable(busy || !canUploadVersion || !hasDocument);
        downloadVersionButton.setDisable(busy || !hasVersion);
    }

    private void invalidateSelection() {
        documentTable.getSelectionModel().clearSelection();
        versionTable.getSelectionModel().clearSelection();
        versionTable.setItems(FXCollections.observableArrayList());
        updateSelectionState();
    }

    private void selectDocument(Long id) {
        if (id == null) {
            return;
        }
        for (DocumentRecord record : documentTable.getItems()) {
            if (id.equals(record.id())) {
                documentTable.getSelectionModel().select(record);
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
        String message = cause instanceof ApiException api
                ? api.userMessage()
                : "An unexpected error occurred. Please try again.";
        reportStatus("error", context + ": " + message);
        if (state != null) {
            state.showMessage(context, message, true);
        }
    }

    private void setBusy(boolean value, String message) {
        busy = value;
        busyIndicator.setVisible(value);
        busyIndicator.setManaged(value);
        uploadButton.setDisable(value || !canUpload);
        refreshDocumentsButton.setDisable(value);
        refreshVersionsButton.setDisable(value);
        updateSelectionState();
        if (value && message != null) {
            feedbackLabel.setText(message);
            feedbackLabel.getStyleClass().setAll("status-label", "status-info");
            feedbackLabel.setVisible(true);
            feedbackLabel.setManaged(true);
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
        return documentTable.getScene() == null ? null : documentTable.getScene().getWindow();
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

    private static String humanSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ENGLISH, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.ENGLISH, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }

    /** Reloads the document list, preserving the current selection where possible. */
    void refresh() {
        onRefreshDocuments();
    }

    private record DocumentMeta(String category, String title) {
    }
}

package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import com.tribunaltrack.desktop.api.cases.dto.CreateCaseRequest;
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
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/**
 * Case Registry: loads {@code GET /api/v1/cases} into a searchable, filterable table and
 * registers new cases via {@code POST /api/v1/cases} (requires {@code CASE_CREATE}). The
 * backend list endpoint has no server-side filtering, so search and the status filter are
 * applied client-side over the loaded list. Registration uses only the fields the create
 * request accepts; the backend remains the authority for validation and conflict rules.
 */
public final class CaseRegistryController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    /** {@code NatureOfAccident} names accepted by the backend create-case contract. */
    private static final List<String> NATURE_OF_ACCIDENT =
            List.of("INJURY", "FATAL", "PROPERTY_DAMAGE", "OTHER");

    private final CaseApi caseApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final CaseNavigation navigation;

    private List<CaseRecord> allCases = List.of();
    private boolean loaded;
    private boolean loading;
    private boolean canCreateCase;
    private boolean creating;

    @FXML private Label summaryLabel;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilter;
    @FXML private Button refreshButton;
    @FXML private Button openButton;
    @FXML private Button newCaseButton;
    @FXML private Label feedbackLabel;
    @FXML private TableView<CaseRecord> caseTable;
    @FXML private TableColumn<CaseRecord, String> idColumn;
    @FXML private TableColumn<CaseRecord, String> firColumn;
    @FXML private TableColumn<CaseRecord, String> firDateColumn;
    @FXML private TableColumn<CaseRecord, String> stationColumn;
    @FXML private TableColumn<CaseRecord, String> sectionColumn;
    @FXML private TableColumn<CaseRecord, String> accidentDateColumn;
    @FXML private TableColumn<CaseRecord, String> natureColumn;
    @FXML private TableColumn<CaseRecord, String> statusColumn;

    @FXML private javafx.scene.layout.VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public CaseRegistryController(CaseApi caseApi, AuthService authService, Navigator navigator,
                                  CaseNavigation navigation) {
        this.caseApi = caseApi;
        this.authService = authService;
        this.navigator = navigator;
        this.navigation = navigation;
    }

    @FXML
    private void initialize() {
        caseTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        idColumn.setCellValueFactory(c -> text(c.getValue().id() == null ? "" : String.valueOf(c.getValue().id())));
        firColumn.setCellValueFactory(c -> text(c.getValue().firNumber()));
        firDateColumn.setCellValueFactory(c -> text(formatDate(c.getValue().firDate())));
        stationColumn.setCellValueFactory(c -> text(c.getValue().policeStation()));
        sectionColumn.setCellValueFactory(c -> text(c.getValue().section()));
        accidentDateColumn.setCellValueFactory(c -> text(formatDate(c.getValue().accidentDate())));
        natureColumn.setCellValueFactory(c -> text(c.getValue().natureOfAccident()));
        statusColumn.setCellValueFactory(c -> text(c.getValue().status()));

        caseTable.setRowFactory(table -> {
            TableRow<CaseRecord> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    navigation.openCase(row.getItem().id());
                }
            });
            return row;
        });
        caseTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> openButton.setDisable(selected == null));

        searchField.textProperty().addListener((obs, old, now) -> applyFilters());
        statusFilter.valueProperty().addListener((obs, old, now) -> applyFilters());

        canCreateCase = Capabilities.from(authService).canCreateCase();
        newCaseButton.setDisable(!canCreateCase);

        loadCases();
    }

    @FXML
    private void onRefresh() {
        loadCases();
    }

    void refresh() {
        loadCases();
    }

    @FXML
    private void onRetry() {
        loadCases();
    }

    @FXML
    private void onOpenSelected() {
        CaseRecord selected = caseTable.getSelectionModel().getSelectedItem();
        if (selected != null && selected.id() != null) {
            navigation.openCase(selected.id());
        }
    }

    // ---------- case registration ----------

    @FXML
    private void onNewCase() {
        if (creating || !canCreateCase) {
            return;
        }
        CreateCaseRequest request = promptForNewCase();
        if (request != null) {
            submitNewCase(request);
        }
    }

    private CreateCaseRequest promptForNewCase() {
        Dialog<CreateCaseRequest> dialog = new Dialog<>();
        dialog.setTitle("New case");
        dialog.setHeaderText("Register a MACT case");
        if (window() != null) {
            dialog.initOwner(window());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Create case");

        TextField firNumber = new TextField();
        firNumber.setPromptText("Required");
        DatePicker firDate = new DatePicker();
        TextField policeStation = new TextField();
        policeStation.setPromptText("Required");
        TextField section = new TextField();
        DatePicker accidentDate = new DatePicker();
        accidentDate.setPromptText("Required");
        TextField accidentTime = new TextField();
        accidentTime.setPromptText("HH:mm (optional)");
        TextField accidentPlace = new TextField();
        ComboBox<String> nature = new ComboBox<>(FXCollections.observableArrayList(NATURE_OF_ACCIDENT));
        nature.setPromptText("Not specified");
        nature.setMaxWidth(Double.MAX_VALUE);

        Label hint = new Label("FIR number, police station and accident date are required. "
                + "Only the fields the backend create-case request accepts are shown.");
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
        grid.addRow(0, new Label("FIR number *"), firNumber);
        grid.addRow(1, new Label("FIR date"), firDate);
        grid.addRow(2, new Label("Police station *"), policeStation);
        grid.addRow(3, new Label("Section"), section);
        grid.addRow(4, new Label("Accident date *"), accidentDate);
        grid.addRow(5, new Label("Accident time"), accidentTime);
        grid.addRow(6, new Label("Accident place"), accidentPlace);
        grid.addRow(7, new Label("Nature of accident"), nature);
        grid.add(hint, 0, 8, 2, 1);
        grid.add(error, 0, 9, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            error.setVisible(false);
            error.setManaged(false);
            try {
                firDate.setValue(NewCaseForm.dateFromEditor(firDate.getEditor().getText(),
                        firDate.getConverter()::fromString, "FIR date"));
                accidentDate.setValue(NewCaseForm.dateFromEditor(accidentDate.getEditor().getText(),
                        accidentDate.getConverter()::fromString, "Accident date"));
            } catch (IllegalArgumentException ex) {
                showDialogError(error, ex.getMessage());
                dialog.getDialogPane().getScene().getWindow().sizeToScene();
                event.consume();
                return;
            }
            List<String> problems = NewCaseForm.problems(firNumber.getText(), policeStation.getText(),
                    accidentDate.getValue(), accidentTime.getText());
            if (!problems.isEmpty()) {
                showDialogError(error, String.join("\n", problems));
                dialog.getDialogPane().getScene().getWindow().sizeToScene();
                event.consume();
            }
        });

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            return NewCaseForm.build(firNumber.getText(), firDate.getValue(), policeStation.getText(),
                    section.getText(), accidentDate.getValue(), accidentTime.getText(),
                    accidentPlace.getText(), nature.getValue());
        });

        return dialog.showAndWait().orElse(null);
    }

    private void submitNewCase(CreateCaseRequest request) {
        setCreating(true);
        clearFeedback();
        info("Creating case…");
        String token = authService.accessToken().orElse(null);

        Task<CaseRecord> task = new Task<>() {
            @Override
            protected CaseRecord call() throws Exception {
                return caseApi.createCase(request, token);
            }
        };
        task.setOnSucceeded(event -> {
            setCreating(false);
            Long id = createdCaseId(task.getValue());
            loadCases();
            if (id != null) {
                info("Case " + id + " created.");
                navigation.openCase(id);
            } else {
                info("Case created.");
            }
        });
        task.setOnFailed(event -> {
            setCreating(false);
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            error(cause instanceof ApiException api
                    ? api.userMessage()
                    : "Could not create the case. Please try again.");
        });

        Thread worker = new Thread(task, "tribunaltrack-case-create");
        worker.setDaemon(true);
        worker.start();
    }

    private void setCreating(boolean value) {
        creating = value;
        newCaseButton.setDisable(value || !canCreateCase);
        refreshButton.setDisable(value);
        if (value) {
            openButton.setDisable(true);
        } else {
            openButton.setDisable(caseTable.getSelectionModel().getSelectedItem() == null);
        }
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

    /** The id of a freshly created case, or {@code null} when the response carried none. */
    static Long createdCaseId(CaseRecord created) {
        return created == null ? null : created.id();
    }

    private static void showDialogError(Label error, String message) {
        error.setText(message);
        error.setVisible(true);
        error.setManaged(true);
    }

    private Window window() {
        return searchField.getScene() == null ? null : searchField.getScene().getWindow();
    }

    private void loadCases() {
        if (loading) return;
        loading = true;
        showLoading();
        String token = authService.accessToken().orElse(null);

        Task<List<CaseRecord>> task = new Task<>() {
            @Override
            protected List<CaseRecord> call() throws Exception {
                return caseApi.listCases(token);
            }
        };
        task.setOnSucceeded(event -> {
            loading = false;
            loaded = true;
            allCases = new ArrayList<>(task.getValue());
            configureStatusFilter();
            applyFilters();
        });
        task.setOnFailed(event -> {
            loading = false;
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            String message = cause instanceof ApiException api
                    ? api.userMessage()
                    : "An unexpected error occurred. Please try again.";
            showState("Could not load cases", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-cases");
        worker.setDaemon(true);
        worker.start();
    }

    private void configureStatusFilter() {
        TreeSet<String> statuses = new TreeSet<>();
        for (CaseRecord record : allCases) {
            if (record.status() != null && !record.status().isBlank()) {
                statuses.add(record.status());
            }
        }
        List<String> options = new ArrayList<>();
        options.add(CaseFilter.ALL_STATUSES);
        options.addAll(statuses);

        String previous = statusFilter.getValue();
        statusFilter.setItems(FXCollections.observableArrayList(options));
        statusFilter.setValue(previous != null && options.contains(previous) ? previous : CaseFilter.ALL_STATUSES);
    }

    private void applyFilters() {
        if (!loaded) {
            return;
        }
        List<CaseRecord> filtered = CaseFilter.apply(allCases, searchField.getText(), statusFilter.getValue());
        caseTable.setItems(FXCollections.observableArrayList(filtered));
        openButton.setDisable(true);

        if (allCases.isEmpty()) {
            showState("No cases registered", "There are no cases in the registry yet.", false);
        } else if (filtered.isEmpty()) {
            showState("No matching cases", "Adjust your search text or status filter to see results.", false);
        } else {
            showTable();
        }

        summaryLabel.setText(allCases.isEmpty()
                ? "0 cases"
                : "Showing " + filtered.size() + " of " + allCases.size() + " cases");
    }

    private void showLoading() {
        statePane.setVisible(true);
        statePane.setManaged(true);
        caseTable.setVisible(false);
        caseTable.setManaged(false);
        stateSpinner.setVisible(true);
        stateSpinner.setManaged(true);
        stateTitle.setText("Loading cases…");
        stateMessage.setText("");
        stateMessage.setVisible(false);
        stateMessage.setManaged(false);
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        refreshButton.setDisable(true);
        summaryLabel.setText("Loading…");
    }

    private void showTable() {
        statePane.setVisible(false);
        statePane.setManaged(false);
        caseTable.setVisible(true);
        caseTable.setManaged(true);
        refreshButton.setDisable(false);
    }

    private void showState(String title, String message, boolean retry) {
        caseTable.setVisible(false);
        caseTable.setManaged(false);
        statePane.setVisible(true);
        statePane.setManaged(true);
        stateSpinner.setVisible(false);
        stateSpinner.setManaged(false);
        stateTitle.setText(title);
        stateMessage.setText(message == null ? "" : message);
        stateMessage.setVisible(message != null && !message.isBlank());
        stateMessage.setManaged(stateMessage.isVisible());
        retryButton.setVisible(retry);
        retryButton.setManaged(retry);
        refreshButton.setDisable(false);
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }

    private static String formatDate(LocalDate date) {
        return date == null ? null : DATE.format(date);
    }}

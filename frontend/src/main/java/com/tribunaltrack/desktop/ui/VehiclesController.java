package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.VehicleRecord;
import com.tribunaltrack.desktop.api.cases.dto.VehicleDetails;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only vehicles section of the case detail. Loads the case's vehicles and resolves the
 * optional driver/owner person references to names using the case's person register.
 */
public final class VehiclesController {

    private final CaseApi caseApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState state;
    private Map<Long, String> personNames = Map.of();
    private List<PersonRecord> persons = List.of();
    private boolean loaded;

    @FXML private Button refreshButton;
    @FXML private Button addButton;
    @FXML private Button editButton;
    @FXML private TableView<VehicleRecord> vehicleTable;
    @FXML private TableColumn<VehicleRecord, String> idColumn;
    @FXML private TableColumn<VehicleRecord, String> registrationColumn;
    @FXML private TableColumn<VehicleRecord, String> offendingColumn;
    @FXML private TableColumn<VehicleRecord, String> driverColumn;
    @FXML private TableColumn<VehicleRecord, String> ownerColumn;
    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public VehiclesController(CaseApi caseApi, AuthService authService, Navigator navigator, long caseId) {
        this.caseApi = caseApi;
        this.authService = authService;
        this.navigator = navigator;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);
        vehicleTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        idColumn.setCellValueFactory(c -> text(c.getValue().id() == null ? null : String.valueOf(c.getValue().id())));
        registrationColumn.setCellValueFactory(c -> text(c.getValue().registrationNumber()));
        offendingColumn.setCellValueFactory(c -> text(c.getValue().offending() ? "Yes" : "No"));
        driverColumn.setCellValueFactory(c -> text(resolvePerson(c.getValue().driverPersonId())));
        ownerColumn.setCellValueFactory(c -> text(resolvePerson(c.getValue().ownerPersonId())));

        Capabilities caps = Capabilities.from(authService);
        addButton.setVisible(caps.canCreateVehicles()); addButton.setManaged(caps.canCreateVehicles());
        editButton.setVisible(caps.canUpdateVehicles()); editButton.setManaged(caps.canUpdateVehicles());
        vehicleTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> updateActions());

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

    @FXML private void onAdd() { capture(null); }
    @FXML private void onEdit() { capture(vehicleTable.getSelectionModel().getSelectedItem()); }

    private void updateActions() {
        addButton.setDisable(!loaded);
        editButton.setDisable(!loaded || vehicleTable.getSelectionModel().getSelectedItem() == null);
    }

    private void capture(VehicleRecord vehicle) {
        Capabilities caps = Capabilities.from(authService);
        if (!loaded || (vehicle == null ? !caps.canCreateVehicles() : !caps.canUpdateVehicles())) return;
        List<CaptureDialog.Field> fields = List.of(
                CaptureDialog.Field.text("registrationNumber", "Registration number", true),
                CaptureDialog.Field.flag("offending", "Offending vehicle"),
                CaptureDialog.Field.choice("driverPersonId", "Driver", false, WorkflowChoices.persons(persons)),
                CaptureDialog.Field.choice("ownerPersonId", "Owner", false, WorkflowChoices.persons(persons)));
        CaptureDialog dialog = new CaptureDialog(vehicleTable.getScene().getWindow(),
                vehicle == null ? "Add vehicle" : "Update vehicle", fields, CaptureDialog.snapshot(vehicle),
                "Select people registered on this case. The server enforces case scope and permits only one offending vehicle.");
        dialog.saveWith(values -> caseApi.saveVehicle(caseId, vehicle == null ? null : vehicle.id(),
                        CaptureDialog.convert(values, VehicleDetails.class), authService.accessToken().orElse(null)),
                saved -> load(), cause -> { authService.invalidateSession(); navigator.showLogin(); });
    }

    private void load() {
        loaded = false; updateActions();
        state.showLoading("Loading vehicles…");
        vehicleTable.setVisible(false);
        vehicleTable.setManaged(false);
        refreshButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<Loaded> task = new Task<>() {
            @Override
            protected Loaded call() throws Exception {
                List<VehicleRecord> vehicles = caseApi.listVehicles(caseId, token);
                Map<Long, String> names = new HashMap<>();
                List<PersonRecord> people = caseApi.listPersons(caseId, token);
                for (PersonRecord person : people) {
                    names.put(person.id(), person.name());
                }
                return new Loaded(vehicles, names, people);
            }
        };
        task.setOnSucceeded(event -> {
            Loaded loaded = task.getValue();
            personNames = loaded.personNames();
            persons = loaded.persons();
            this.loaded = true;
            vehicleTable.setItems(FXCollections.observableArrayList(loaded.vehicles()));
            refreshButton.setDisable(false);
            updateActions();
            if (loaded.vehicles().isEmpty()) {
                state.showMessage("No vehicles recorded",
                        "This case has no vehicles recorded yet.", false);
            } else {
                state.hide();
                vehicleTable.setVisible(true);
                vehicleTable.setManaged(true);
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
            state.showMessage("Could not load vehicles", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-vehicles");
        worker.setDaemon(true);
        worker.start();
    }

    private String resolvePerson(Long personId) {
        if (personId == null) {
            return null;
        }
        String name = personNames.get(personId);
        return name == null || name.isBlank() ? "Person #" + personId : name;
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value == null || value.isBlank() ? "—" : value);
    }

    private record Loaded(List<VehicleRecord> vehicles, Map<Long, String> personNames, List<PersonRecord> persons) {
    }
}

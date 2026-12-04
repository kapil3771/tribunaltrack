package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.investigation.dto.SitePlanRecord;
import com.tribunaltrack.desktop.auth.AuthService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

/**
 * Read-only Site Plan section of the case detail. An absent record (HTTP 404) is shown as an
 * empty state rather than an error.
 */
public final class SitePlanController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final InvestigationApi investigationApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final long caseId;

    private LoadState state;

    @FXML private Button refreshButton;
    @FXML private Button editButton;
    private SitePlanRecord current;
    @FXML private ScrollPane scrollPane;

    @FXML private Label idValue;
    @FXML private Label preparationDateValue;
    @FXML private Label collisionFromTypeValue;
    @FXML private Label roadDirectionValue;
    @FXML private Label numberOfLanesValue;
    @FXML private Label roadWidthValue;
    @FXML private Label areaTypeValue;
    @FXML private Label roadOwningAgencyValue;
    @FXML private Label structureTypeValue;
    @FXML private Label roadSurfaceTypeValue;
    @FXML private Label surfaceConditionValue;
    @FXML private Label carriagewayTypeValue;
    @FXML private Label accidentLocationValue;
    @FXML private Label horizontalCurveValue;
    @FXML private Label verticalCurveValue;
    @FXML private Label junctionTypeValue;
    @FXML private Label junctionControlValue;
    @FXML private Label sightDistanceValue;
    @FXML private Label speedLimitValue;
    @FXML private Label roadMarginsValue;
    @FXML private Label terrainTypeValue;
    @FXML private Label surfaceGradientTypeValue;
    @FXML private Label physicalDividerBarrierValue;
    @FXML private Label medianTypeValue;
    @FXML private Label pedestrianInfrastructureValue;
    @FXML private Label ongoingRoadWorkValue;
    @FXML private Label roadMarkingsValue;
    @FXML private Label roadSignBoardValue;
    @FXML private Label roadAccidentFactorsValue;
    @FXML private Label detailedSitePlanValue;

    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public SitePlanController(InvestigationApi investigationApi, AuthService authService,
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
        InvestigationCapture.scene(refreshButton.getScene().getWindow(), investigationApi, authService,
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
        state.showLoading("Loading site plan…");
        scrollPane.setVisible(false);
        scrollPane.setManaged(false);
        refreshButton.setDisable(true);
        editButton.setDisable(true);
        String token = authService.accessToken().orElse(null);

        Task<Optional<SitePlanRecord>> task = new Task<>() {
            @Override
            protected Optional<SitePlanRecord> call() throws Exception {
                return investigationApi.getSitePlan(caseId, token);
            }
        };
        task.setOnSucceeded(event -> {
            refreshButton.setDisable(false);
            Optional<SitePlanRecord> record = task.getValue();
            current = record.orElse(null);
            editButton.setDisable(false);
            if (record.isEmpty()) {
                state.showMessage("No site plan recorded",
                        "The investigation has not recorded a site plan for this case yet.", false);
            } else {
                render(record.get());
                state.hide();
                scrollPane.setVisible(true);
                scrollPane.setManaged(true);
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
            state.showMessage("Could not load site plan", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-site-plan");
        worker.setDaemon(true);
        worker.start();
    }

    private void render(SitePlanRecord r) {
        idValue.setText(text(str(r.id())));
        preparationDateValue.setText(text(date(r.preparationDate())));
        collisionFromTypeValue.setText(text(r.collisionFromType()));
        roadDirectionValue.setText(text(r.roadDirection()));
        numberOfLanesValue.setText(text(str(r.numberOfLanes())));
        roadWidthValue.setText(text(r.roadWidth()));
        areaTypeValue.setText(text(r.areaType()));
        roadOwningAgencyValue.setText(text(r.roadOwningAgency()));
        structureTypeValue.setText(text(r.structureType()));
        roadSurfaceTypeValue.setText(text(r.roadSurfaceType()));
        surfaceConditionValue.setText(text(r.surfaceCondition()));
        carriagewayTypeValue.setText(text(r.carriagewayType()));
        accidentLocationValue.setText(text(r.accidentLocation()));
        horizontalCurveValue.setText(text(r.horizontalCurve()));
        verticalCurveValue.setText(text(r.verticalCurve()));
        junctionTypeValue.setText(text(r.junctionType()));
        junctionControlValue.setText(text(r.junctionControl()));
        sightDistanceValue.setText(text(r.sightDistance()));
        speedLimitValue.setText(text(r.speedLimit()));
        roadMarginsValue.setText(text(r.roadMargins()));
        terrainTypeValue.setText(text(r.terrainType()));
        surfaceGradientTypeValue.setText(text(r.surfaceGradientType()));
        physicalDividerBarrierValue.setText(text(flag(r.physicalDividerBarrier())));
        medianTypeValue.setText(text(r.medianType()));
        pedestrianInfrastructureValue.setText(text(r.pedestrianInfrastructure()));
        ongoingRoadWorkValue.setText(text(flag(r.ongoingRoadWork())));
        roadMarkingsValue.setText(text(r.roadMarkings()));
        roadSignBoardValue.setText(text(r.roadSignBoard()));
        roadAccidentFactorsValue.setText(text(r.roadAccidentFactors()));
        detailedSitePlanValue.setText(text(r.detailedSitePlan()));
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String date(LocalDate value) {
        return value == null ? null : DATE.format(value);
    }

    private static String flag(Boolean value) {
        return value == null ? null : (value ? "Yes" : "No");
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}

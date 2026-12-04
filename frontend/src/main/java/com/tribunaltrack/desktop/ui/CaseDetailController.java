package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.activation.StakeholderActivationApi;
import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import com.tribunaltrack.desktop.api.documents.DocumentApi;
import com.tribunaltrack.desktop.api.forms.FormApi;
import com.tribunaltrack.desktop.api.forms.FormCopyApi;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.workflow.WorkflowApi;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * Case workspace. Loads the current registry record and hosts authorized capture,
 * evidence, form and Tribunal handoff sections.
 */
public final class CaseDetailController {

    private static final String PARTICIPANTS_VIEW = "/com/tribunaltrack/desktop/ui/participants-view.fxml";
    private static final String VEHICLES_VIEW = "/com/tribunaltrack/desktop/ui/vehicles-view.fxml";
    private static final String ACCIDENT_DETAILS_VIEW =
            "/com/tribunaltrack/desktop/ui/accident-details-view.fxml";
    private static final String MECHANICAL_INSPECTIONS_VIEW =
            "/com/tribunaltrack/desktop/ui/mechanical-inspections-view.fxml";
    private static final String SITE_PLAN_VIEW = "/com/tribunaltrack/desktop/ui/site-plan-view.fxml";
    private static final String TREATMENTS_VIEW = "/com/tribunaltrack/desktop/ui/treatments-view.fxml";
    private static final String DOCUMENTS_VIEW = "/com/tribunaltrack/desktop/ui/documents-view.fxml";
    private static final String FORMS_VIEW = "/com/tribunaltrack/desktop/ui/forms-view.fxml";
    private static final String WORKFLOW_VIEW = "/com/tribunaltrack/desktop/ui/workflow-view.fxml";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private final CaseApi caseApi;
    private final InvestigationApi investigationApi;
    private final DocumentApi documentApi;
    private final FormApi formApi;
    private final FormCopyApi formCopyApi;
    private final WorkflowApi workflowApi;
    private final StakeholderActivationApi activationApi;
    private final AuthService authService;
    private final Navigator navigator;
    private final CaseNavigation navigation;
    private final long caseId;

    private LoadState state;
    private Capabilities capabilities;
    private ParticipantsController participantsController;
    private VehiclesController vehiclesController;
    private InsuranceController insuranceController;
    private ProceedingsController proceedingsController;
    private CompensationController compensationController;
    private VerificationController verificationController;
    private AccidentDetailsController accidentDetailsController;
    private MechanicalInspectionsController mechanicalInspectionsController;
    private SitePlanController sitePlanController;
    private TreatmentsController treatmentsController;
    private DocumentsController documentsController;
    private FormsController formsController;
    private WorkflowController workflowController;
    private Node participantsView;
    private Node vehiclesView;
    private Node accidentDetailsView;
    private Node mechanicalInspectionsView;
    private Node sitePlanView;
    private Node treatmentsView;
    private Node documentsView;
    private Node formsView;
    private Node workflowView;

    @FXML private TabPane detailTabs;
    @FXML private Tab towerTab;
    private ControlTowerController towerController;
    private com.tribunaltrack.desktop.api.workbench.WorkbenchApi.Link pendingLink;
    @FXML private Tab participantsTab;
    @FXML private Tab vehiclesTab;
    @FXML private Tab insuranceTab;
    @FXML private Tab proceedingsTab;
    @FXML private Tab compensationTab;
    @FXML private Tab verificationTab;
    @FXML private Tab accidentDetailsTab;
    @FXML private Tab mechanicalInspectionsTab;
    @FXML private Tab sitePlanTab;
    @FXML private Tab treatmentsTab;
    @FXML private Tab documentsTab;
    @FXML private Tab formsTab;
    @FXML private Tab workflowTab;
    @FXML private Label detailTitle;
    @FXML private Label statusChip;
    @FXML private Label idValue;
    @FXML private Label firValue;
    @FXML private Label firDateValue;
    @FXML private Label stationValue;
    @FXML private Label sectionValue;
    @FXML private Label accidentDateValue;
    @FXML private Label accidentTimeValue;
    @FXML private Label placeValue;
    @FXML private Label natureValue;
    @FXML private VBox statePane;
    @FXML private ProgressIndicator stateSpinner;
    @FXML private Label stateTitle;
    @FXML private Label stateMessage;
    @FXML private Button retryButton;

    public CaseDetailController(CaseApi caseApi, InvestigationApi investigationApi,
                                DocumentApi documentApi, FormApi formApi, FormCopyApi formCopyApi,
                                WorkflowApi workflowApi,
                                AuthService authService,
                                Navigator navigator,
                                CaseNavigation navigation, long caseId,
                                StakeholderActivationApi activationApi) {
        this.caseApi = caseApi;
        this.investigationApi = investigationApi;
        this.documentApi = documentApi;
        this.formApi = formApi;
        this.formCopyApi = formCopyApi;
        this.workflowApi = workflowApi;
        this.activationApi = activationApi;
        this.authService = authService;
        this.navigator = navigator;
        this.navigation = navigation;
        this.caseId = caseId;
    }

    @FXML
    private void initialize() {
        state = new LoadState(statePane, stateSpinner, stateTitle, stateMessage, retryButton);
        capabilities = Capabilities.from(authService);
        applyTabPermissions();
        detailTabs.getSelectionModel().selectedItemProperty().addListener((observable, previous, selected) ->
                refreshSelectedSection(selected));
        load();
    }

    /** Opens the case-scoped workspace from the shell's existing case picker. */
    void openCompensationWorkspace() {
        if (detailTabs.getTabs().contains(compensationTab)) {
            detailTabs.getSelectionModel().select(compensationTab);
        }
    }

    void openLink(com.tribunaltrack.desktop.api.workbench.WorkbenchApi.Link link) {
        if (link == null || !java.util.Objects.equals(link.caseId(), caseId)) return;
        if ("RECEIVED_COPIES".equals(link.section()) || "ADMIN".equals(link.section())) {
            navigation.openLink(link); return;
        }
        pendingLink = link;
        detailTabs.getTabs().stream().filter(t -> WorkbenchPresentation.targetTab(link).equals(t.getText()))
                .findFirst().ifPresent(t -> detailTabs.getSelectionModel().select(t));
        applyPendingLink();
    }

    private void applyPendingLink() {
        if (pendingLink == null || towerController == null) return;
        var link = pendingLink;
        if ("FORMS".equals(link.section()) && formsController != null) formsController.openRecord(link.resourceId(), link.formNumber());
        else if ("DOCUMENTS".equals(link.section()) && documentsController != null) documentsController.openRecord(link.resourceId(), link.versionNumber());
        else if ("WORKFLOW".equals(link.section()) && workflowController != null) workflowController.openRecord(link.resourceId());
        else if (java.util.Set.of("HEARINGS", "ORDERS", "NOTICES").contains(link.section()) && proceedingsController != null) proceedingsController.openRecord(link.section(), link.resourceId());
        else if (java.util.Set.of("SCENARIOS", "AWARD", "FINANCE", "COMPLIANCE", "REPORTS").contains(link.section()) && compensationController != null) compensationController.openRecord(link.section(), link.resourceId());
        else if (java.util.Set.of("PARTICIPANTS", "ASSIGNMENTS").contains(link.section()) && participantsController != null) participantsController.openRecord(link.section(), link.resourceId());
        pendingLink = null;
    }

    /** Reload dependent choices after another section changes people, vehicles or evidence. */
    private void refreshSelectedSection(Tab selected) {
        if (selected == null || !detailTabs.isVisible()) return;
        if (selected == towerTab && towerController != null) towerController.refresh();
        else if (selected == participantsTab && participantsController != null) participantsController.refresh();
        else if (selected == vehiclesTab && vehiclesController != null) vehiclesController.refresh();
        else if (selected == insuranceTab && insuranceController != null) insuranceController.refresh();
        else if (selected == proceedingsTab && proceedingsController != null) proceedingsController.refresh();
        else if (selected == compensationTab && compensationController != null) compensationController.refresh();
        else if (selected == verificationTab && verificationController != null) verificationController.refresh();
        else if (selected == accidentDetailsTab && accidentDetailsController != null) accidentDetailsController.refresh();
        else if (selected == mechanicalInspectionsTab && mechanicalInspectionsController != null) mechanicalInspectionsController.refresh();
        else if (selected == sitePlanTab && sitePlanController != null) sitePlanController.refresh();
        else if (selected == treatmentsTab && treatmentsController != null) treatmentsController.refresh();
        else if (selected == documentsTab && documentsController != null) documentsController.refresh();
        else if (selected == formsTab && formsController != null) formsController.refresh();
        else if (selected == workflowTab && workflowController != null) workflowController.refresh();
    }

    /** Removes sub-sections whose read authority the principal does not hold, so no section
     * requests an endpoint the backend would reject. */
    private void applyTabPermissions() {
        restrictTab(participantsTab, capabilities.canReadParticipants());
        restrictTab(vehiclesTab, capabilities.canReadVehicles());
        restrictTab(insuranceTab, capabilities.canReadCaseInsurance());
        restrictTab(proceedingsTab, capabilities.canReadHearings() || capabilities.canReadOrders() || capabilities.has("NOTICE_READ"));
        restrictTab(compensationTab, capabilities.canReadCompensationWorkspace());
        restrictTab(accidentDetailsTab, capabilities.canReadCaseInvestigation());
        restrictTab(verificationTab, capabilities.canReadCaseInvestigation());
        restrictTab(mechanicalInspectionsTab, capabilities.canReadCaseInvestigation());
        restrictTab(sitePlanTab, capabilities.canReadCaseInvestigation());
        restrictTab(treatmentsTab, capabilities.canReadCaseInvestigation());
        restrictTab(documentsTab, capabilities.canReadDocuments());
        restrictTab(formsTab, capabilities.canReadForms());
        restrictTab(workflowTab, capabilities.canReadCaseWorkflow());
    }

    private void restrictTab(Tab tab, boolean allowed) {
        if (!allowed) {
            detailTabs.getTabs().remove(tab);
        }
    }

    @FXML
    private void onBack() {
        navigation.backToCaseRegistry();
    }

    @FXML
    private void onRefresh() {
        load();
    }

    private void load() {
        showLoading();
        String token = authService.accessToken().orElse(null);

        Task<CaseRecord> task = new Task<>() {
            @Override
            protected CaseRecord call() throws Exception {
                return caseApi.getCase(caseId, token);
            }
        };
        task.setOnSucceeded(event -> render(task.getValue()));
        task.setOnFailed(event -> {
            Throwable cause = task.getException();
            if (cause instanceof ApiException api && api.isUnauthorized()) {
                authService.invalidateSession();
                navigator.showLogin();
                return;
            }
            if (cause instanceof ApiException api && api.statusCode() == 404) {
                showState("Case not found",
                        "This case does not exist, or it is not visible in your access scope.", false);
                return;
            }
            String message = cause instanceof ApiException api
                    ? api.userMessage()
                    : "An unexpected error occurred. Please try again.";
            showState("Could not load case", message, true);
        });

        Thread worker = new Thread(task, "tribunaltrack-case-detail");
        worker.setDaemon(true);
        worker.start();
    }

    private void render(CaseRecord record) {
        if (record == null) {
            showState("Case not found", "No case details were returned.", false);
            return;
        }
        detailTitle.setText(isBlank(record.firNumber()) ? "Case #" + record.id() : record.firNumber());
        statusChip.setText(isBlank(record.status()) ? "UNKNOWN" : record.status());
        statusChip.setStyle(statusStyle(record.status()));

        idValue.setText(value(record.id() == null ? null : String.valueOf(record.id())));
        firValue.setText(value(record.firNumber()));
        firDateValue.setText(value(formatDate(record.firDate())));
        stationValue.setText(value(record.policeStation()));
        sectionValue.setText(value(record.section()));
        accidentDateValue.setText(value(formatDate(record.accidentDate())));
        accidentTimeValue.setText(value(formatTime(record.accidentTime())));
        placeValue.setText(value(record.accidentPlace()));
        natureValue.setText(value(record.natureOfAccident()));

        showDetail();
        loadSections();
    }

    /** Loads authorized sub-sections once, then refreshes them on subsequent reloads. */
    private void loadSections() {
        if (towerController == null) {
            towerController = new ControlTowerController(caseApi.workbench(), authService, navigator, caseId, this::openLink);
            towerTab.setContent(towerController.view());
        } else towerController.refresh();
        if (capabilities.canReadHearings() || capabilities.canReadOrders() || capabilities.has("NOTICE_READ")) {
            if (proceedingsController == null) {
                proceedingsController = new ProceedingsController(caseApi, authService, navigator, caseId);
                proceedingsTab.setContent(loadView("/com/tribunaltrack/desktop/ui/proceedings-view.fxml", proceedingsController));
            } else proceedingsController.refresh();
        }
        if (detailTabs.getTabs().contains(compensationTab)) {
            if (compensationController == null) {
                compensationController = new CompensationController(caseApi.compensation(), workflowApi, authService, navigator, caseId);
                compensationTab.setContent(compensationController.view());
            } else compensationController.refresh();
        }
        if (capabilities.canReadParticipants()) {
            if (participantsController == null) {
                participantsController = new ParticipantsController(caseApi, activationApi, authService,
                        navigator, caseId);
                participantsView = loadView(PARTICIPANTS_VIEW, participantsController);
                participantsTab.setContent(participantsView);
            } else {
                participantsController.refresh();
            }
        }

        if (capabilities.canReadVehicles()) {
            if (vehiclesController == null) {
                vehiclesController = new VehiclesController(caseApi, authService, navigator, caseId);
                vehiclesView = loadView(VEHICLES_VIEW, vehiclesController);
                vehiclesTab.setContent(vehiclesView);
            } else {
                vehiclesController.refresh();
            }
        }

        if (capabilities.canReadCaseInsurance()) {
            if (insuranceController == null) {
                insuranceController = new InsuranceController(caseApi, authService, navigator, caseId);
                insuranceTab.setContent(loadView("/com/tribunaltrack/desktop/ui/insurance-view.fxml", insuranceController));
            } else insuranceController.refresh();
        }

        if (capabilities.canReadCaseInvestigation()) {
            if (verificationController == null) {
                verificationController = new VerificationController(caseApi, investigationApi, authService, navigator, caseId);
                verificationTab.setContent(loadView("/com/tribunaltrack/desktop/ui/verification-view.fxml", verificationController));
            } else verificationController.refresh();
            if (accidentDetailsController == null) {
                accidentDetailsController =
                        new AccidentDetailsController(investigationApi, authService, navigator, caseId);
                accidentDetailsView = loadView(ACCIDENT_DETAILS_VIEW, accidentDetailsController);
                accidentDetailsTab.setContent(accidentDetailsView);
            } else {
                accidentDetailsController.refresh();
            }

            if (mechanicalInspectionsController == null) {
                mechanicalInspectionsController =
                        new MechanicalInspectionsController(investigationApi, caseApi, authService, navigator, caseId);
                mechanicalInspectionsView =
                        loadView(MECHANICAL_INSPECTIONS_VIEW, mechanicalInspectionsController);
                mechanicalInspectionsTab.setContent(mechanicalInspectionsView);
            } else {
                mechanicalInspectionsController.refresh();
            }

            if (sitePlanController == null) {
                sitePlanController = new SitePlanController(investigationApi, authService, navigator, caseId);
                sitePlanView = loadView(SITE_PLAN_VIEW, sitePlanController);
                sitePlanTab.setContent(sitePlanView);
            } else {
                sitePlanController.refresh();
            }

            if (treatmentsController == null) {
                treatmentsController = new TreatmentsController(investigationApi, caseApi, authService, navigator, caseId);
                treatmentsView = loadView(TREATMENTS_VIEW, treatmentsController);
                treatmentsTab.setContent(treatmentsView);
            } else {
                treatmentsController.refresh();
            }
        }

        if (capabilities.canReadDocuments()) {
            if (documentsController == null) {
                documentsController = new DocumentsController(documentApi, authService, navigator, caseId);
                documentsView = loadView(DOCUMENTS_VIEW, documentsController);
                documentsTab.setContent(documentsView);
            } else {
                documentsController.refresh();
            }
        }

        if (capabilities.canReadForms()) {
            if (formsController == null) {
                formsController = new FormsController(formApi, formCopyApi, authService, navigator, caseId);
                formsView = loadView(FORMS_VIEW, formsController);
                formsTab.setContent(formsView);
            } else {
                formsController.refresh();
            }
        }

        if (capabilities.canReadCaseWorkflow()) {
            if (workflowController == null) {
                workflowController = new WorkflowController(workflowApi, authService, navigator, caseId);
                workflowView = loadView(WORKFLOW_VIEW, workflowController);
                workflowTab.setContent(workflowView);
            } else {
                workflowController.refresh();
            }
        }
        applyPendingLink();
    }

    private Node loadView(String fxml, Object controller) {
        URL resource = Objects.requireNonNull(CaseDetailController.class.getResource(fxml),
                "Missing view resource: " + fxml);
        FXMLLoader loader = new FXMLLoader(resource);
        loader.setController(controller);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load view " + fxml, e);
        }
    }

    private void showLoading() {
        state.showLoading("Loading case…");
        detailTabs.setVisible(false);
        detailTabs.setManaged(false);
    }

    private void showDetail() {
        state.hide();
        detailTabs.setVisible(true);
        detailTabs.setManaged(true);
    }

    private void showState(String title, String message, boolean retry) {
        detailTabs.setVisible(false);
        detailTabs.setManaged(false);
        state.showMessage(title, message, retry);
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

    private static String value(String raw) {
        return isBlank(raw) ? "—" : raw;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String formatDate(LocalDate date) {
        return date == null ? null : DATE.format(date);
    }

    private static String formatTime(LocalTime time) {
        return time == null ? null : TIME.format(time);
    }
}

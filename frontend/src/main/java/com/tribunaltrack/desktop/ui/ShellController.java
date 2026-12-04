package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.activation.StakeholderActivationApi;
import com.tribunaltrack.desktop.api.documents.DocumentApi;
import com.tribunaltrack.desktop.api.forms.FormApi;
import com.tribunaltrack.desktop.api.forms.FormCopyApi;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.workflow.WorkflowApi;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import com.tribunaltrack.desktop.auth.Session;
import com.tribunaltrack.desktop.api.workbench.WorkbenchApi.Link;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Authenticated application shell: branding, sidebar navigation, the signed-in identity
 * and sign-out. Hosts module views in the content area; the Case Registry is implemented,
 * received copies and case-scoped compensation are connected as well.
 */
public final class ShellController implements CaseNavigation {

    private static final String OVERVIEW = "My Work";
    private static final String CASE_REGISTRY = "Cases";
    private static final String RECEIVED_COPIES = "Received Copies";
    private static final String COMPENSATION_AWARDS = "Compensation & Awards";
    private static final String CASE_LIST_VIEW = "/com/tribunaltrack/desktop/ui/case-list.fxml";
    private static final String CASE_DETAIL_VIEW = "/com/tribunaltrack/desktop/ui/case-detail.fxml";
    private static final String RECEIVED_COPIES_VIEW =
            "/com/tribunaltrack/desktop/ui/received-copies-view.fxml";

    private final Navigator navigator;
    private final AuthService authService;
    private final CaseApi caseApi;
    private final InvestigationApi investigationApi;
    private final DocumentApi documentApi;
    private final FormApi formApi;
    private final FormCopyApi formCopyApi;
    private final WorkflowApi workflowApi;
    private final StakeholderActivationApi activationApi;

    private final Map<String, String> moduleDescriptions = new LinkedHashMap<>();
    private final Map<String, Predicate<Capabilities>> moduleAccess = new LinkedHashMap<>();

    private Capabilities capabilities = Capabilities.none();

    private Node caseRegistryView;
    private Node caseDetailView;
    private Node receivedCopiesView;
    private Node myWorkView;
    private Node administrationView;
    private MyWorkController myWorkController;
    private ReceivedCopiesController receivedCopiesController;
    private AdministrationController administrationController;
    private CaseRegistryController caseRegistryController;

    @FXML private Label userLabel;
    @FXML private Label roleLabel;
    @FXML private Label pageTitle;
    @FXML private ListView<String> navList;
    @FXML private StackPane contentArea;
    @FXML private VBox overviewPane;
    @FXML private VBox placeholderPane;
    @FXML private Label placeholderTitle;
    @FXML private Label placeholderText;

    public ShellController(Navigator navigator, AuthService authService, CaseApi caseApi,
                           InvestigationApi investigationApi, DocumentApi documentApi, FormApi formApi,
                           FormCopyApi formCopyApi, WorkflowApi workflowApi,
                           StakeholderActivationApi activationApi) {
        this.navigator = navigator;
        this.authService = authService;
        this.caseApi = caseApi;
        this.investigationApi = investigationApi;
        this.documentApi = documentApi;
        this.formApi = formApi;
        this.formCopyApi = formCopyApi;
        this.workflowApi = workflowApi;
        this.activationApi = activationApi;
        registerModules();
    }

    private void registerModules() {
        module(OVERVIEW, "", Capabilities::canViewOverview);
        module(CASE_REGISTRY, "Register, search and manage MACT cases.",
                Capabilities::canViewCaseRegistry);
        module("Investigation", "Accident details, site plans, inspections and verifications.",
                Capabilities::canReadCaseInvestigation);
        module("Documents", "Upload, version and control document visibility.",
                Capabilities::canViewDocuments);
        module("Forms", "Statutory form submissions and PDF generation.",
                Capabilities::canViewForms);
        module(RECEIVED_COPIES, "Statutory form copies addressed to you.",
                Capabilities::canViewReceivedCopies);
        module("Workflow & Deadlines", "Case transitions, milestones and deadlines.",
                Capabilities::canReadCaseWorkflow);
        module(COMPENSATION_AWARDS, "Select a case for its saved calculations, award and finance.",
                Capabilities::canReadCompensationWorkspace);
        module("Reports", "Select a case for its persisted form or award reports.",
                caps -> caps.canReadCase() && (caps.canReadFormPdf() || caps.canReadCompensationWorkspace()));
        module("Administration", "Users, roles and reference data.",
                caps -> caps.has("USER_READ") || caps.has("ROLE_READ") || caps.has("AUDIT_READ"));
    }

    private void module(String name, String description, Predicate<Capabilities> access) {
        moduleDescriptions.put(name, description);
        moduleAccess.put(name, access);
    }

    @FXML
    private void initialize() {
        capabilities = Capabilities.from(authService);
        authService.currentSession().ifPresent(this::renderIdentity);
        for (Map.Entry<String, String> entry : moduleDescriptions.entrySet()) {
            Predicate<Capabilities> access = moduleAccess.get(entry.getKey());
            if (access == null || access.test(capabilities)) {
                navList.getItems().add(entry.getKey());
            }
        }
        navList.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> showModule(selected));
        navList.setOnMouseClicked(event -> showModule(navList.getSelectionModel().getSelectedItem()));
        navList.setOnKeyPressed(event -> {
            if (event.getCode() == javafx.scene.input.KeyCode.ENTER)
                showModule(navList.getSelectionModel().getSelectedItem());
        });
        navList.getSelectionModel().selectFirst();
    }

    private void renderIdentity(Session session) {
        userLabel.setText(session.user().username() == null ? "Signed in" : session.user().username());
        String role = Capabilities.displayRole(session.user().role());
        roleLabel.setText(role.isEmpty() ? "Tribunal user" : role);
    }

    private void showModule(String module) {
        if (module == null || !navList.getItems().contains(module)) {
            return;
        }
        pageTitle.setText(module);
        if (OVERVIEW.equals(module)) {
            showNode(ensureMyWorkView());
            myWorkController.refresh();
        } else if (CASE_REGISTRY.equals(module)) {
            showNode(ensureCaseRegistryView());
            caseRegistryController.refresh();
        } else if (COMPENSATION_AWARDS.equals(module)) {
            pageTitle.setText("Compensation & Awards — select a case");
            showNode(ensureCaseRegistryView());
            caseRegistryController.refresh();
        } else if (RECEIVED_COPIES.equals(module)) {
            showNode(ensureReceivedCopiesView());
            receivedCopiesController.refresh();
        } else if ("Administration".equals(module)) {
            showNode(ensureAdministrationView());
            administrationController.refresh();
        } else {
            pageTitle.setText(module + " — select a case");
            showNode(ensureCaseRegistryView());
            caseRegistryController.refresh();
        }
    }

    @Override
    public void openCase(long caseId) {
        String selected = navList.getSelectionModel().getSelectedItem();
        String section = switch (Objects.toString(selected, "")) {
            case COMPENSATION_AWARDS -> "SCENARIOS";
            case "Reports" -> capabilities.canReadCompensationWorkspace() ? "REPORTS" : "FORMS";
            case "Investigation" -> "INVESTIGATION";
            case "Documents" -> "DOCUMENTS";
            case "Forms" -> "FORMS";
            case "Workflow & Deadlines" -> "WORKFLOW";
            default -> "TOWER";
        };
        openLink(new Link(caseId, section, null, null, null, null));
    }

    @Override
    public void openLink(Link link) {
        if (link == null) return;
        if ("RECEIVED_COPIES".equals(link.section())) {
            navList.getSelectionModel().select(RECEIVED_COPIES);
            showNode(ensureReceivedCopiesView());
            receivedCopiesController.openRecord(link.resourceId());
            return;
        }
        if ("ADMIN".equals(link.section())) {
            navList.getSelectionModel().select("Administration");
            showNode(ensureAdministrationView());
            administrationController.openAccount(link.resourceId());
            return;
        }
        if (link.caseId() == null) return;
        if (caseDetailView != null) {
            contentArea.getChildren().remove(caseDetailView);
        }
        CaseDetailController controller = new CaseDetailController(
                caseApi, investigationApi, documentApi, formApi, formCopyApi, workflowApi, authService,
                navigator, this, link.caseId(), activationApi);
        caseDetailView = loadView(CASE_DETAIL_VIEW, controller);
        contentArea.getChildren().add(caseDetailView);
        controller.openLink(link);
        pageTitle.setText("Case · " + WorkbenchPresentation.targetTab(link));
        showNode(caseDetailView);
    }

    @Override
    public void backToCaseRegistry() {
        if (caseDetailView != null) {
            contentArea.getChildren().remove(caseDetailView);
            caseDetailView = null;
        }
        navList.getSelectionModel().select(CASE_REGISTRY);
        pageTitle.setText(CASE_REGISTRY);
        showNode(ensureCaseRegistryView());
        caseRegistryController.refresh();
    }

    private Node ensureCaseRegistryView() {
        if (caseRegistryView == null) {
            caseRegistryController =
                    new CaseRegistryController(caseApi, authService, navigator, this);
            caseRegistryView = loadView(CASE_LIST_VIEW, caseRegistryController);
            contentArea.getChildren().add(caseRegistryView);
        }
        return caseRegistryView;
    }

    private Node ensureReceivedCopiesView() {
        if (receivedCopiesView == null) {
            receivedCopiesController =
                    new ReceivedCopiesController(formCopyApi, authService, navigator);
            receivedCopiesView = loadView(RECEIVED_COPIES_VIEW, receivedCopiesController);
            contentArea.getChildren().add(receivedCopiesView);
        }
        return receivedCopiesView;
    }

    private Node ensureMyWorkView() {
        if (myWorkView == null) {
            myWorkController = new MyWorkController(caseApi.workbench(), authService, navigator, this);
            myWorkView = myWorkController.view(); contentArea.getChildren().add(myWorkView);
        }
        return myWorkView;
    }

    private Node ensureAdministrationView() {
        if (administrationView == null) {
            administrationController = new AdministrationController(caseApi.administration(), authService, navigator);
            administrationView = administrationController.view(); contentArea.getChildren().add(administrationView);
        }
        return administrationView;
    }

    private Node loadView(String fxml, Object controller) {
        URL resource = Objects.requireNonNull(ShellController.class.getResource(fxml),
                "Missing view resource: " + fxml);
        FXMLLoader loader = new FXMLLoader(resource);
        loader.setController(controller);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load view " + fxml, e);
        }
    }

    private void showNode(Node target) {
        for (Node child : contentArea.getChildren()) {
            boolean active = child == target;
            child.setVisible(active);
            child.setManaged(active);
        }
    }

    @FXML
    private void onLogout() {
        authService.logout();
        navigator.showLogin();
    }
}

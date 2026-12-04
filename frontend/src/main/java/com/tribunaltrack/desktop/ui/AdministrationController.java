package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.admin.AdministrationApi;
import com.tribunaltrack.desktop.api.admin.AdministrationApi.*;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;
import java.util.Objects;
import static com.tribunaltrack.desktop.ui.MyWorkController.column;

/** Authorized operational inspection, with statutory decisions kept in their case workspaces. */
public final class AdministrationController {
    private final AdministrationApi api;
    private final AuthService auth;
    private final Navigator navigator;
    private final Capabilities caps;
    private final VBox root = new VBox(12);
    private final Label state = new Label();
    private final TableView<Account> accounts = new TableView<>();
    private final TableView<Role> roles = new TableView<>();
    private final TableView<AuditEntry> audit = new TableView<>();
    private final TextArea grants = new TextArea();
    private final Button refresh = new Button("Refresh"), previous = new Button("Previous audit page"), next = new Button("Next audit page");
    private final TabPane tabs = new TabPane();
    private int page, totalPages;
    private Long pendingAccount;
    private boolean busy;
    public AdministrationController(AdministrationApi api, AuthService auth, Navigator navigator) {
        this.api = api; this.auth = auth; this.navigator = navigator; caps = Capabilities.from(auth);
        root.getStyleClass().add("module-root"); root.setId("administrationView");
        Label title = new Label("Administration"); title.getStyleClass().add("module-title");
        Label hint = new Label("Account eligibility, granted permissions and the recorded audit trail. Statutory review and finalization use the existing case permissions.");
        hint.setWrapText(true); refresh.getStyleClass().add("secondary-button"); refresh.setOnAction(e -> refresh());
        column(accounts, "Username", Account::username, 170); column(accounts, "Display name", Account::displayName, 210);
        column(accounts, "Role", Account::role, 185); column(accounts, "Eligibility", a -> (a.enabled() ? "Enabled" : "Disabled") + (a.locked() ? " · locked" : ""), 170);
        column(accounts, "Last login", a -> Objects.toString(a.lastLoginAt(), "Not recorded"), 220); accounts.setId("adminAccounts");
        accounts.setPlaceholder(new Label("No accounts are returned in your authorized scope."));
        column(roles, "Role", Role::name, 220); column(roles, "Description", Role::description, 450); roles.setId("adminRoles");
        roles.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> grants.setText(b == null ? "" : String.join("\n", b.permissions())));
        grants.setEditable(false); grants.setPrefRowCount(8);
        column(audit, "Timestamp", a -> a.timestamp().toString(), 220); column(audit, "Actor", a -> a.userId() == null ? "UNKNOWN" : "Account #" + a.userId(), 120);
        column(audit, "Record", a -> a.tableName() + " · " + a.recordId(), 190); column(audit, "Action", AuditEntry::action, 230);
        column(audit, "Outcome", AuditEntry::outcome, 140); audit.setId("adminAudit");
        previous.setOnAction(e -> { if (page > 0) { page--; refresh(); } });
        next.setOnAction(e -> { if (page + 1 < totalPages) { page++; refresh(); } });
        if (caps.has("USER_READ")) tabs.getTabs().add(new Tab("Accounts", accounts));
        if (caps.has("ROLE_READ")) { VBox pane = new VBox(10, roles, grants); VBox.setVgrow(roles, Priority.ALWAYS); tabs.getTabs().add(new Tab("Role permissions", pane)); }
        if (caps.has("AUDIT_READ")) { VBox pane = new VBox(10, audit, new HBox(10, previous, next)); VBox.setVgrow(audit, Priority.ALWAYS); tabs.getTabs().add(new Tab("Audit trail", pane)); }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE); VBox.setVgrow(tabs, Priority.ALWAYS);
        root.getChildren().addAll(new HBox(12, title, refresh), hint, state, tabs); refresh();
    }
    public Node view() { return root; }
    public void openAccount(Long id) { pendingAccount = id; if (!busy) focusAccount(); }
    private void focusAccount() {
        if (pendingAccount != null) accounts.getItems().stream().filter(a -> pendingAccount.equals(a.id())).findFirst().ifPresent(a -> {
            accounts.getSelectionModel().select(a); accounts.scrollTo(a); tabs.getSelectionModel().selectFirst();
        });
    }
    public void refresh() {
        if (busy) return; busy = true; refresh.setDisable(true); tabs.setDisable(true); state.setText("Loading authorized operational records…");
        Task<Loaded> task = new Task<>() { @Override protected Loaded call() throws Exception {
            String token = auth.accessToken().orElse(null);
            return new Loaded(caps.has("USER_READ") ? api.accounts(token) : List.of(), caps.has("ROLE_READ") ? api.roles(token) : List.of(),
                    caps.has("AUDIT_READ") ? api.audit(page, token) : null);
        }};
        task.setOnSucceeded(e -> {
            busy = false; refresh.setDisable(false); tabs.setDisable(false); var result = task.getValue();
            accounts.getItems().setAll(result.accounts()); roles.getItems().setAll(result.roles());
            audit.getItems().setAll(result.audit() == null ? List.of() : result.audit().content());
            totalPages = result.audit() == null ? 0 : result.audit().totalPages(); previous.setDisable(page == 0); next.setDisable(page + 1 >= totalPages);
            state.setText("Records reloaded" + (result.audit() == null ? "" : " · audit page " + (page + 1) + " of " + Math.max(1,totalPages))); focusAccount();
        });
        task.setOnFailed(e -> {
            busy = false; refresh.setDisable(false); tabs.setDisable(true); accounts.getItems().clear(); roles.getItems().clear(); audit.getItems().clear(); grants.clear();
            Throwable cause = task.getException(); state.setText(cause instanceof ApiException a ? a.userMessage() : "Could not reload operational records.");
            if (cause instanceof ApiException a && a.isUnauthorized()) { auth.invalidateSession(); navigator.showLogin(); }
        }); MyWorkController.start(task, "tribunaltrack-administration");
    }
    private record Loaded(List<Account> accounts, List<Role> roles, AuditPage audit) {}
}

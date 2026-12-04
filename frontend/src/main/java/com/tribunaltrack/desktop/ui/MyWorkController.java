package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import com.tribunaltrack.desktop.api.workbench.WorkbenchApi;
import com.tribunaltrack.desktop.api.workbench.WorkbenchApi.*;
import com.tribunaltrack.desktop.auth.AuthService;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

/** Current user's real queues and case picker, with explicit scope, reload and empty/error states. */
public final class MyWorkController {
    private final WorkbenchApi api;
    private final AuthService auth;
    private final Navigator navigator;
    private final CaseNavigation navigation;
    private final VBox root = new VBox(12);
    private final Label state = new Label(), explanation = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final FlowPane queues = new FlowPane(10, 10);
    private final ComboBox<String> queue = new ComboBox<>(), filter = new ComboBox<>();
    private final TextField search = new TextField();
    private final TableView<WorkItem> work = new TableView<>();
    private final TableView<CaseRecord> cases = new TableView<>();
    private final TextArea detail = new TextArea();
    private final Button refresh = new Button("Refresh"), open = new Button("Open selected work");
    private MyWork data;
    private boolean busy;

    public MyWorkController(WorkbenchApi api, AuthService auth, Navigator navigator, CaseNavigation navigation) {
        this.api = api; this.auth = auth; this.navigator = navigator; this.navigation = navigation;
        root.getStyleClass().add("module-root"); root.setId("myWorkView");
        Label title = new Label("My Work"); title.getStyleClass().add("module-title");
        explanation.setText("Current assignments, permitted forms, addressed copies and recorded exceptions.");
        explanation.getStyleClass().add("module-hint"); explanation.setWrapText(true);
        spinner.setPrefSize(22, 22); spinner.setVisible(false);
        refresh.setId("refreshMyWork"); refresh.getStyleClass().add("secondary-button"); refresh.setOnAction(e -> refresh());
        HBox heading = new HBox(12, title, refresh, spinner); heading.setAlignment(Pos.CENTER_LEFT);
        search.setPromptText("Search case, task or prerequisite"); search.setId("myWorkSearch"); HBox.setHgrow(search, Priority.ALWAYS);
        queue.getItems().add("All work"); queue.setValue("All work"); queue.setId("myWorkQueue");
        filter.getItems().setAll("All states", "Available", "Blocked", "Review required", "Overdue"); filter.setValue("All states");
        HBox filters = new HBox(10, queue, filter, search);
        column(work, "Case", WorkItem::caseReference, 180); column(work, "Work", WorkItem::title, 265);
        column(work, "Queue", WorkItem::queue, 145); column(work, "Availability", w -> WorkbenchPresentation.label(w.state()), 135);
        column(work, "Recorded due", w -> Objects.toString(w.dueDate(), "Not specified"), 120);
        work.setId("myWorkTable"); work.setPlaceholder(new Label("No outstanding permitted work matches these filters."));
        work.getStyleClass().add("case-table");
        work.setOnMouseClicked(e -> { if (e.getClickCount() == 2) openWork(); });
        work.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) openWork(); });
        work.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            detail.setText(b == null ? "" : b.title() + "\n\n" + b.reason() + "\n\nQueue availability: " + WorkbenchPresentation.label(b.state()));
            open.setDisable(busy || b == null); open.setText(b != null && "BLOCKED".equals(b.state()) ? "Inspect blocked work" : "Open selected work");
        });
        detail.setEditable(false); detail.setWrapText(true); detail.setPrefRowCount(4); detail.setId("myWorkExplanation");
        open.setId("openMyWork"); open.getStyleClass().add("primary-button"); open.setDisable(true); open.setOnAction(e -> openWork());
        VBox tasks = new VBox(10, filters, work, detail, open); VBox.setVgrow(work, Priority.ALWAYS);
        column(cases, "FIR", CaseRecord::firNumber, 190); column(cases, "Police station", CaseRecord::policeStation, 190);
        column(cases, "Case status", CaseRecord::status, 185); column(cases, "Accident", c -> Objects.toString(c.accidentDate(), "UNKNOWN"), 140);
        cases.setId("myWorkCases"); cases.setPlaceholder(new Label("No cases are currently visible in your role and assignment scope."));
        cases.getStyleClass().add("case-table");
        cases.setOnMouseClicked(e -> { if (e.getClickCount() == 2) openCase(); });
        cases.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) openCase(); });
        Button openCase = new Button("Open selected case"); openCase.setId("openMyWorkCase"); openCase.getStyleClass().add("primary-button"); openCase.setOnAction(e -> openCase());
        VBox casePane = new VBox(10, new Label("This list is authorized by the server. An addressed historical copy does not grant case access."), cases, openCase);
        VBox.setVgrow(cases, Priority.ALWAYS);
        TabPane tabs = new TabPane(new Tab("Work queues", tasks), new Tab("Accessible cases", casePane)); tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("detail-tabs");
        VBox.setVgrow(tabs, Priority.ALWAYS); root.getChildren().addAll(heading, explanation, state, queues, tabs);
        queue.valueProperty().addListener((o,a,b) -> filter()); filter.valueProperty().addListener((o,a,b) -> filter());
        search.textProperty().addListener((o,a,b) -> filter()); refresh();
    }
    public Node view() { return root; }
    public void refresh() {
        if (busy) return;
        String selected = work.getSelectionModel().getSelectedItem() == null ? null : work.getSelectionModel().getSelectedItem().key();
        busy = true; refresh.setDisable(true); open.setDisable(true); work.setDisable(true); cases.setDisable(true); spinner.setVisible(true);
        state.setText("Loading current permissions, assignments and saved records…");
        Task<MyWork> task = new Task<>() { @Override protected MyWork call() throws Exception { return api.mine(auth.accessToken().orElse(null)); } };
        task.setOnSucceeded(e -> {
            data = task.getValue(); busy = false; refresh.setDisable(false); work.setDisable(false); cases.setDisable(false); spinner.setVisible(false);
            if (data == null) { failure(null); return; }
            cases.getItems().setAll(data.cases());
            String oldQueue = queue.getValue(); queue.getItems().setAll("All work");
            data.queues().forEach(q -> queue.getItems().add(q.key())); queue.setValue(queue.getItems().contains(oldQueue) ? oldQueue : "All work");
            queues.getChildren().clear();
            for (var q : data.queues()) {
                Button count = new Button(q.total() + "  " + q.key() + (q.overdue() == 0 ? "" : " · " + q.overdue() + " overdue"));
                count.getStyleClass().add("workbench-count"); count.setOnAction(ev -> queue.setValue(q.key())); queues.getChildren().add(count);
            }
            explanation.setText("Signed in as " + data.username() + " · " + data.role() + " · " + data.cases().size() + " authorized cases");
            state.setText("Loaded " + data.loadedAt() + " · " + data.items().size() + " derived work items. Refresh after another user's changes.");
            filter();
            if (selected != null) work.getItems().stream().filter(w -> selected.equals(w.key())).findFirst().ifPresent(work.getSelectionModel()::select);
            open.setDisable(work.getSelectionModel().getSelectedItem() == null);
        });
        task.setOnFailed(e -> failure(task.getException())); start(task, "tribunaltrack-my-work");
    }
    private void filter() {
        if (data == null) return;
        work.getItems().setAll(data.items().stream().filter(w -> WorkbenchPresentation.matches(w, queue.getValue(), filter.getValue(), search.getText(), LocalDate.now())).toList());
    }
    private void openWork() {
        var row = work.getSelectionModel().getSelectedItem();
        if (!busy && row != null && row.link() != null) navigation.openLink(row.link());
    }
    private void openCase() {
        var row = cases.getSelectionModel().getSelectedItem();
        if (!busy && row != null) navigation.openCase(row.id());
    }
    private void failure(Throwable cause) {
        busy = false; data = null; spinner.setVisible(false); refresh.setDisable(false); open.setDisable(true);
        work.getItems().clear(); cases.getItems().clear(); queues.getChildren().clear(); detail.clear();
        state.setText(cause instanceof ApiException a ? a.userMessage() : "Could not load My Work. Refresh to retry.");
        if (cause instanceof ApiException a && a.isUnauthorized()) { auth.invalidateSession(); navigator.showLogin(); }
    }
    static <T> void column(TableView<T> table, String title, Function<T,String> text, int width) {
        TableColumn<T,String> column = new TableColumn<>(title); column.setPrefWidth(width);
        column.setCellValueFactory(c -> new SimpleStringProperty(Objects.toString(text.apply(c.getValue()), "UNKNOWN"))); table.getColumns().add(column);
    }
    static void start(Task<?> task, String name) { Thread worker = new Thread(task, name); worker.setDaemon(true); worker.start(); }
}

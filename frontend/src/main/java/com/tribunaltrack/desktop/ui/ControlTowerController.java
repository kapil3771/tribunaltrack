package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.workbench.WorkbenchApi;
import com.tribunaltrack.desktop.api.workbench.WorkbenchApi.*;
import com.tribunaltrack.desktop.auth.AuthService;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Consumer;
import static com.tribunaltrack.desktop.ui.MyWorkController.column;

/** A read projection with exact record drill-downs, persisted chronology and distinct financial balances. */
public final class ControlTowerController {
    private final WorkbenchApi api;
    private final AuthService auth;
    private final Navigator navigator;
    private final long caseId;
    private final Consumer<Link> navigate;
    private final VBox root = new VBox(12);
    private final Label identity = new Label("Control Tower"), scope = new Label(), state = new Label(), legalState = new Label();
    private final FlowPane metrics = new FlowPane(10, 10);
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button refresh = new Button("Refresh Tower");
    private final TableView<Action> actions = new TableView<>();
    private final TableView<RecordRow> records = new TableView<>();
    private final TableView<TimelineEvent> timeline = new TableView<>();
    private final TextArea actionDetail = detail("towerActionExplanation"), recordDetail = detail("towerRecordDetail"), timelineDetail = detail("towerTimelineDetail");
    private final ComboBox<Section> section = new ComboBox<>();
    private final Label recordScope = new Label(), awardState = new Label();
    private final ComboBox<AwardView> award = new ComboBox<>();
    private final TextArea awardDetail = detail("towerAwardDetails");
    private final GridPane balances = new GridPane();
    private final TabPane tabs = new TabPane();
    private final Tab recordTab, awardTab;
    private final List<Button> drilldowns = new ArrayList<>();
    private Tower data;
    private boolean busy;

    public ControlTowerController(WorkbenchApi api, AuthService auth, Navigator navigator, long caseId, Consumer<Link> navigate) {
        this.api = api; this.auth = auth; this.navigator = navigator; this.caseId = caseId; this.navigate = navigate;
        root.setId("controlTowerView"); root.getStyleClass().add("panel"); metrics.setId("towerMetrics"); tabs.setId("towerTabs");
        tabs.getStyleClass().add("detail-tabs");
        actions.getStyleClass().add("case-table"); records.getStyleClass().add("case-table"); timeline.getStyleClass().add("case-table");
        identity.setId("towerIdentity"); identity.getStyleClass().add("module-title");
        identity.setWrapText(true); identity.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(identity, Priority.ALWAYS);
        scope.setWrapText(true); scope.getStyleClass().add("module-hint"); legalState.setWrapText(true); state.setWrapText(true);
        scope.setMinHeight(Region.USE_PREF_SIZE); legalState.setMinHeight(Region.USE_PREF_SIZE); state.setMinHeight(Region.USE_PREF_SIZE);
        spinner.setPrefSize(22, 22); spinner.setVisible(false); refresh.setId("refreshTower");
        refresh.getStyleClass().add("secondary-button"); refresh.setOnAction(e -> refresh());
        HBox heading = new HBox(12, identity, refresh, spinner); heading.setAlignment(Pos.CENTER_LEFT);
        column(actions, "Next permitted work", Action::title, 265); column(actions, "Queue", Action::queue, 155);
        column(actions, "Availability", a -> WorkbenchPresentation.label(a.state()), 130); column(actions, "Prerequisite / reason", Action::reason, 450);
        actions.setId("towerActions"); actions.setPlaceholder(new Label("No outstanding actions derived for your current role."));
        actions.setMinHeight(160); actions.setPrefHeight(240);
        actions.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> actionDetail.setText(b == null ? "" : b.title() + "\n\n" + b.reason()));
        wire(actions, () -> { var a = actions.getSelectionModel().getSelectedItem(); if (a != null) go(a.link()); });
        Button inspect = drill("towerOpenAction", "Open work / inspect prerequisite", () -> {
            var a = actions.getSelectionModel().getSelectedItem(); if (a != null) go(a.link());
        });
        VBox actionPane = new VBox(10, new Label("Availability describes capture or inspection. Every save rechecks server authorization and prerequisites."), actions, actionDetail, inspect);
        VBox.setVgrow(actions, Priority.ALWAYS);

        section.setId("towerSection"); section.setMaxWidth(450); section.valueProperty().addListener((o,a,b) -> showSection(b));
        column(records, "Record", RecordRow::label, 250); column(records, "Kind", r -> WorkbenchPresentation.label(r.kind()), 145);
        column(records, "Recorded state", RecordRow::state, 150); column(records, "Date / time", RecordRow::occurredOn, 190);
        column(records, "Recorded actor", RecordRow::actor, 140);
        records.setId("towerRecords"); records.setPlaceholder(new Label("No visible records in this section."));
        records.setMinHeight(160); records.setPrefHeight(260);
        records.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> recordDetail.setText(b == null ? "" : b.label() + "\n\n" + b.detail() + "\n\nRecord key: " + b.key()));
        wire(records, () -> { var r = records.getSelectionModel().getSelectedItem(); if (r != null) go(r.link()); });
        VBox recordPane = new VBox(10, section, recordScope, records, recordDetail, drill("towerOpenRecord", "Open exact record", () -> {
            var r = records.getSelectionModel().getSelectedItem(); if (r != null) go(r.link());
        })); VBox.setVgrow(records, Priority.ALWAYS);
        recordTab = new Tab("Forms, copies & records", scroll(recordPane));

        column(timeline, "Persisted event", TimelineEvent::label, 260); column(timeline, "Recorded date / time", WorkbenchPresentation::date, 245);
        column(timeline, "Recorded actor", TimelineEvent::actor, 160);
        timeline.setId("towerTimeline"); timeline.setPlaceholder(new Label("No persisted events are visible. Case history is not inferred."));
        timeline.setMinHeight(160); timeline.setPrefHeight(260);
        timeline.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> timelineDetail.setText(b == null ? "" : b.label() + "\n" + WorkbenchPresentation.date(b) + "\nActor: " + b.actor() + "\n\n" + Objects.toString(b.detail(), "")));
        wire(timeline, () -> { var t = timeline.getSelectionModel().getSelectedItem(); if (t != null) go(t.link()); });
        VBox timePane = new VBox(10, new Label("Stored timestamps and date-only records retain their precision; UNKNOWN means no actor was recorded."),
                timeline, timelineDetail, drill("towerOpenTimeline", "Open supporting record", () -> {
                    var t = timeline.getSelectionModel().getSelectedItem(); if (t != null) go(t.link());
                })); VBox.setVgrow(timeline, Priority.ALWAYS);

        award.setId("towerAward"); award.setMaxWidth(650); award.valueProperty().addListener((o,a,b) -> showAward(b));
        awardState.setId("towerAwardState"); awardState.setWrapText(true); balances.setId("towerBalances"); balances.setHgap(22); balances.setVgap(8);
        FlowPane awardLinks = new FlowPane(10, 10,
                drill("towerOpenSavedCalculation", "Open saved computation", () -> {
                    var a = award.getValue(); if (a != null && a.computation() != null) go(link("SCENARIOS", a.computation().id()));
                }),
                drill("towerOpenAward", "Open award / recorded review", () -> { var a = award.getValue(); if (a != null) go(link("AWARD", a.award().id())); }),
                drill("towerOpenFinance", "Open reconciliation", () -> { var a = award.getValue(); if (a != null) go(link("FINANCE", a.award().id())); }),
                drill("towerOpenCompliance", "Open obligations / saved reports", () -> { var a = award.getValue(); if (a != null) go(link("COMPLIANCE", a.award().id())); }));
        VBox awardPane = new VBox(12, award, awardState, balances, awardLinks, awardDetail); VBox.setVgrow(awardDetail, Priority.ALWAYS);
        awardTab = new Tab("Award & finance", scroll(awardPane));
        tabs.getTabs().setAll(new Tab("Blockers & next actions", scroll(actionPane)), recordTab, new Tab("Case timeline", scroll(timePane)), awardTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE); VBox.setVgrow(tabs, Priority.ALWAYS);
        root.getChildren().addAll(heading, scope, legalState, state, metrics, tabs);
        AwardTypography.apply(root); refresh();
    }
    public Node view() { return root; }
    public void refresh() {
        if (busy) return;
        String previousSection = section.getValue() == null ? null : section.getValue().key();
        Long previousAward = award.getValue() == null ? null : award.getValue().award().id();
        busy = true; refresh.setDisable(true); tabs.setDisable(true); metrics.setDisable(true); spinner.setVisible(true);
        state.setText("Loading current access and persisted case records…");
        Task<Tower> task = new Task<>() { @Override protected Tower call() throws Exception { return api.tower(caseId, auth.accessToken().orElse(null)); } };
        task.setOnSucceeded(e -> {
            data = task.getValue(); busy = false; refresh.setDisable(false); tabs.setDisable(false); metrics.setDisable(false); spinner.setVisible(false);
            if (data == null) { failure(null); return; }
            var c = data.caseRecord();
            identity.setText("FIR " + c.firNumber() + " · " + c.status());
            scope.setText(c.policeStation() + " · Case #" + c.id() + " · " + c.natureOfAccident() + " · registering IO: " + data.registeredBy() + "\nCurrent access: " + data.accessSummary());
            boolean closureUnavailable = data.limitations().stream().anyMatch(l -> l.startsWith("Closure basis and evidence require"));
            legalState.setText("Case closure details: " + (closureUnavailable ? "unavailable in current scope" : data.closedAt() == null ? "not recorded" : data.closureBasis() + " · " + data.closedAt() + " · " + data.closureEvidence())
                    + " · active stays: " + (data.activeStays().isEmpty() ? "none visible" : String.join("; ", data.activeStays())));
            state.setText("Loaded " + data.loadedAt() + " · current case, award, copy and closure states remain separate. Refresh after another user's changes.");
            actions.getItems().setAll(data.actions()); timeline.getItems().setAll(data.timeline());
            section.getItems().setAll(data.sections());
            section.setValue(data.sections().stream().filter(s -> s.key().equals(previousSection)).findFirst().orElse(data.sections().stream().filter(s -> s.unavailableReason() == null).findFirst().orElse(null)));
            metrics.getChildren().clear();
            for (var metric : data.metrics()) {
                Button button = new Button(metric.recordKeys().size() + "  " + metric.label()); button.getStyleClass().add("workbench-count");
                button.setOnAction(ev -> {
                    records.getItems().setAll(WorkbenchPresentation.recordsFor(data, metric)); recordScope.setText(metric.label() + " · exact " + metric.recordKeys().size() + " visible records");
                    tabs.getSelectionModel().select(recordTab); recordDetail.clear();
                }); metrics.getChildren().add(button);
            }
            award.getItems().setAll(data.awards());
            award.setValue(data.awards().stream().filter(a -> a.award().id().equals(previousAward)).findFirst().orElse(data.awards().isEmpty() ? null : data.awards().get(0)));
            if (data.awards().isEmpty()) showAward(null);
        });
        task.setOnFailed(e -> failure(task.getException())); MyWorkController.start(task, "tribunaltrack-control-tower");
    }
    private void showSection(Section selected) {
        records.getItems().setAll(selected == null ? List.of() : selected.records());
        recordScope.setText(selected == null ? "" : selected.unavailableReason() == null
                ? selected.label() + " · records visible to your current scope" : selected.unavailableReason());
    }
    private void showAward(AwardView selected) {
        balances.getChildren().clear();
        if (selected == null) { awardState.setText("No award record is visible. Open Compensation & Awards to prepare supported saved injury scenarios."); awardDetail.clear(); return; }
        var a = selected.award(); var c = selected.computation(); var r = selected.latestReview(); var f = selected.finance();
        awardState.setText("Award #" + a.id() + " · " + a.status() + " · draft revision " + a.draftRevision()
                + " · saved computation #" + a.computationId() + (c == null || c.scenario() == null ? "" : " · " + c.scenario().name() + " r" + c.scenario().revision())
                + "\nReview: " + (r == null ? "not recorded" : r.decision() + " of draft revision " + r.draftRevision() + (r.draftRevision() != a.draftRevision() ? " · STALE review" : "")));
        if (f == null) { balances.add(new Label("Financial details require their current read permissions."), 0, 0); }
        else {
            String[][] values = {{"Principal", money(f.principal())}, {"Order-entered interest", money(f.orderInterest())}, {"Principal + recorded interest", money(f.payable())},
                    {"Deposited · " + f.depositStatus(), money(f.deposited())}, {"Allocated", money(f.allocated())}, {"Released allocation", money(f.released())},
                    {"Reported paid", money(f.reportedPaid())}, {"Uploaded evidence paid", money(f.evidencedPaid())}, {"Remaining released evidence", money(f.remainingRelease())},
                    {"Protected allocation", money(f.protectedAmount())}, {"Protection direction", money(f.protectionConfigured())}, {"Recorded protected instruments", money(f.protectedInstrumentRecorded())}};
            for (int i = 0; i < values.length; i++) {
                Label label = new Label(values[i][0]); label.getStyleClass().add("field-label");
                Label value = new Label(values[i][1]); value.getStyleClass().add("field-value"); balances.add(label, (i % 2) * 2, i / 2); balances.add(value, (i % 2) * 2 + 1, i / 2);
            }
        }
        StringBuilder text = new StringBuilder("Reasoned saved draft:\n").append(a.reasons()).append("\n\n");
        if (c != null) { text.append("Computation #").append(c.id()).append(" · ").append(money(c.total())).append(c.finalized() ? " · locked" : "").append("\n");
            if (c.scenario() != null) { text.append(c.scenario().methodNote()).append("\n"); c.scenario().inputs().forEach(i -> text.append(WorkbenchPresentation.label(i.head())).append(" · ").append(money(i.amount()))
                    .append(" · ").append(i.basis()).append("\n").append(i.explanation()).append(i.documentId() == null ? "" : "\nSource document #" + i.documentId() + " v" + i.versionNumber()).append("\n\n")); }
        }
        if (r != null) text.append("Recorded review #").append(r.id()).append(" · account #").append(r.reviewedBy()).append("\n").append(r.reviewNote()).append("\n")
                .append(r.assumptionsDecision()).append("\nOrder interest decision: ").append(money(r.interestAmount())).append(" · ").append(r.interestExplanation()).append("\n\n");
        if (f != null && !f.blockers().isEmpty()) text.append("Reconciliation exceptions:\n").append(String.join("\n", f.blockers()));
        awardDetail.setText(text.toString());
    }
    private void failure(Throwable cause) {
        data = null; busy = false; spinner.setVisible(false); refresh.setDisable(false); tabs.setDisable(true);
        actions.getItems().clear(); records.getItems().clear(); timeline.getItems().clear(); metrics.getChildren().clear(); section.getItems().clear(); award.getItems().clear();
        balances.getChildren().clear(); actionDetail.clear(); recordDetail.clear(); timelineDetail.clear(); awardDetail.clear(); scope.setText(""); legalState.setText("");
        identity.setText("Control Tower unavailable"); state.setText(cause instanceof ApiException a ? a.userMessage() : "Could not load current case records. Refresh to retry.");
        if (cause instanceof ApiException a && a.isUnauthorized()) { auth.invalidateSession(); navigator.showLogin(); }
    }
    private Link link(String section, Long id) { return new Link(caseId, section, id, null, null, null); }
    private void go(Link link) { if (!busy && data != null && link != null) navigate.accept(link); }
    private Button drill(String id, String text, Runnable action) { Button button = new Button(text); button.setId(id); button.getStyleClass().add("secondary-button"); button.setOnAction(e -> action.run()); drilldowns.add(button); return button; }
    private static <T> void wire(TableView<T> table, Runnable action) {
        table.setOnMouseClicked(e -> { if (e.getClickCount() == 2) action.run(); });
        table.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) action.run(); });
    }
    private static TextArea detail(String id) { TextArea field = new TextArea(); field.setId(id); field.setEditable(false); field.setWrapText(true); field.setPrefRowCount(4); return field; }
    private static ScrollPane scroll(Node content) { ScrollPane pane = new ScrollPane(content); pane.setFitToWidth(true); pane.setMinHeight(0); return pane; }
    private static String money(BigDecimal value) { return value == null ? "UNKNOWN" : "INR " + String.format(Locale.ROOT, "%,.2f", value); }
}

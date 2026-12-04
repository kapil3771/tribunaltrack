package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.documents.dto.DocumentRecord;
import com.tribunaltrack.desktop.api.procedural.ProceedingsApi;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.Capabilities;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.time.LocalDate;
import java.util.*;
import static com.tribunaltrack.desktop.ui.CaptureDialog.Field.*;

/** Minimum Tribunal handoff: schedule/record hearings, draft/pronounce/certify directions, reload actual outcomes. */
public final class ProceedingsController {
    private final CaseApi cases;
    private final ProceedingsApi api;
    private final AuthService auth;
    private final Navigator nav;
    private final long caseId;
    private Capabilities caps;
    private boolean busy;
    private String pendingSection;
    private Long pendingId;
    @FXML private TitledPane noticesPane;
    @FXML private TableView<ProceedingsApi.Notice> noticeTable;
    @FXML private TextArea noticeText;
    @FXML private TableView<ProceedingsApi.Hearing> hearingTable;
    @FXML private TableColumn<ProceedingsApi.Hearing, String> hearingDateColumn, purposeColumn, hearingStatusColumn, outcomeColumn;
    @FXML private TableView<ProceedingsApi.Order> orderTable;
    @FXML private TableColumn<ProceedingsApi.Order, String> orderDateColumn, titleColumn, orderStatusColumn;
    @FXML private TextArea orderText;
    @FXML private Button scheduleButton, heldButton, adjournButton, draftButton, pronounceButton, certifyButton, refreshButton;
    @FXML private Label feedbackLabel;
    public ProceedingsController(CaseApi cases, AuthService auth, Navigator nav, long caseId) {
        this.cases = cases; this.api = cases.proceedings(); this.auth = auth; this.nav = nav; this.caseId = caseId;
    }
    @FXML private void initialize() {
        caps = Capabilities.from(auth);
        hearingDateColumn.setCellValueFactory(c -> value(c.getValue().scheduledDate()));
        purposeColumn.setCellValueFactory(c -> value(c.getValue().purpose()));
        hearingStatusColumn.setCellValueFactory(c -> value(c.getValue().status()));
        outcomeColumn.setCellValueFactory(c -> value(c.getValue().outcomeNotes() == null
                ? c.getValue().adjournmentReason() : c.getValue().outcomeNotes()));
        orderDateColumn.setCellValueFactory(c -> value(c.getValue().orderDate()));
        titleColumn.setCellValueFactory(c -> value(c.getValue().title()));
        orderStatusColumn.setCellValueFactory(c -> value(c.getValue().status()));
        noticesPane.setVisible(caps.has("NOTICE_READ")); noticesPane.setManaged(caps.has("NOTICE_READ"));
        MyWorkController.column(noticeTable, "Notice / addressee", n -> n.noticeType() + " · " + n.addressee(), 280);
        MyWorkController.column(noticeTable, "Recorded state", ProceedingsApi.Notice::status, 150);
        MyWorkController.column(noticeTable, "Service / proof", n -> n.serviceMethod() + " · " + Objects.toString(n.proofReference(), "not recorded"), 380);
        noticeTable.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> noticeText.setText(b == null ? "" :
                b.noticeType() + " · " + b.addressee() + "\nIssued: " + b.issuedDate() + " · served: " + b.servedDate()
                + "\nAcknowledgement: " + b.acknowledgementDate() + " · " + Objects.toString(b.acknowledgementReference(), "not recorded")
                + "\nProof: " + Objects.toString(b.proofReference(), "not recorded") + "\n" + Objects.toString(b.remarks(), "")));
        hearingTable.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> actions());
        orderTable.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            orderText.setText(b == null ? "Select an order to read its reasons." : b.reasonedText()); actions();
        });
        for (Button b : List.of(scheduleButton, heldButton, adjournButton)) {
            b.setVisible(caps.canManageHearings()); b.setManaged(caps.canManageHearings());
        }
        for (Button b : List.of(draftButton, pronounceButton, certifyButton)) {
            b.setVisible(caps.canManageOrders()); b.setManaged(caps.canManageOrders());
        }
        refresh();
    }

    void openRecord(String section, Long id) { pendingSection = section; pendingId = id; if (!busy) focusRecord(); }
    private void focusRecord() {
        if (pendingId == null) return;
        if ("HEARINGS".equals(pendingSection)) hearingTable.getItems().stream().filter(h -> pendingId.equals(h.id()))
                .findFirst().ifPresent(h -> { hearingTable.getSelectionModel().select(h); hearingTable.scrollTo(h); });
        else if ("ORDERS".equals(pendingSection)) orderTable.getItems().stream().filter(o -> pendingId.equals(o.id()))
                .findFirst().ifPresent(o -> { orderTable.getSelectionModel().select(o); orderTable.scrollTo(o); });
        else if ("NOTICES".equals(pendingSection)) {
            noticesPane.setExpanded(true);
            noticeTable.getItems().stream().filter(n -> pendingId.equals(n.id())).findFirst()
                    .ifPresent(n -> { noticeTable.getSelectionModel().select(n); noticeTable.scrollTo(n); });
        }
    }
    private String token() { return auth.accessToken().orElse(null); }
    @FXML private void onRefresh() { refresh(); }
    void refresh() {
        if (busy) return;
        var selectedHearing = hearingTable.getSelectionModel().getSelectedItem();
        var selectedOrder = orderTable.getSelectionModel().getSelectedItem();
        busy = true; actions(); feedback("Loading proceedings…", false);
        Task<Loaded> task = new Task<>() {
            @Override protected Loaded call() throws Exception {
                return new Loaded(caps.canReadHearings() ? api.hearings(caseId, token()) : List.of(),
                        caps.canReadOrders() ? api.orders(caseId, token()) : List.of(),
                        caps.has("NOTICE_READ") ? api.notices(caseId, token()) : List.of());
            }
        };
        task.setOnSucceeded(e -> {
            hearingTable.getItems().setAll(task.getValue().hearings()); orderTable.getItems().setAll(task.getValue().orders());
            noticeTable.getItems().setAll(task.getValue().notices());
            if (selectedHearing != null) hearingTable.getItems().stream().filter(h -> h.id().equals(selectedHearing.id()))
                    .findFirst().ifPresent(h -> hearingTable.getSelectionModel().select(h));
            if (selectedOrder != null) orderTable.getItems().stream().filter(o -> o.id().equals(selectedOrder.id()))
                    .findFirst().ifPresent(o -> orderTable.getSelectionModel().select(o));
            busy = false; actions(); feedback(task.getValue().hearings().isEmpty() && task.getValue().orders().isEmpty()
                    ? "No proceedings recorded. Schedule scrutiny after the DAR handoff." : "Proceedings reloaded.", false);
            focusRecord();
        });
        task.setOnFailed(e -> {
            busy = false; hearingTable.getItems().clear(); orderTable.getItems().clear(); noticeTable.getItems().clear();
            orderText.clear(); noticeText.clear(); actions(); failed(task.getException());
        });
        start(task);
    }
    private void actions() {
        ProceedingsApi.Hearing h = hearingTable.getSelectionModel().getSelectedItem();
        ProceedingsApi.Order o = orderTable.getSelectionModel().getSelectedItem();
        refreshButton.setDisable(busy); scheduleButton.setDisable(busy); draftButton.setDisable(busy);
        heldButton.setDisable(busy || h == null || !"SCHEDULED".equals(h.status()));
        adjournButton.setDisable(busy || h == null || !"SCHEDULED".equals(h.status()));
        pronounceButton.setDisable(busy || o == null || !"DRAFT".equals(o.status()));
        certifyButton.setDisable(busy || o == null || !"PRONOUNCED".equals(o.status()));
    }
    @FXML private void onSchedule() {
        if (!caps.canManageHearings()) return;
        var purposes = List.of("FIRST_HEARING", "SCRUTINY", "EVIDENCE", "ARGUMENTS", "OTHER").stream()
                .map(p -> new CaptureDialog.Choice(p, p.replace('_', ' '))).toList();
        capture("Schedule Tribunal hearing", List.of(choice("purpose", "Purpose", true, purposes),
                date("scheduledDate", "Hearing date", true), text("scheduledTime", "Time (HH:mm)", false),
                text("location", "Court / location", true)), Map.of("scheduledDate", LocalDate.now()),
                "Scheduling records a hearing; it does not advance the case status.",
                values -> api.schedule(caseId, CaptureDialog.convert(values, ProceedingsApi.Schedule.class), token()));
    }
    @FXML private void onHeld() {
        var h = hearingTable.getSelectionModel().getSelectedItem();
        if (!caps.canManageHearings() || h == null) return;
        capture("Record hearing outcome", List.of(date("heldOn", "Held on", true), area("outcomeNotes", "Recorded outcome", true)),
                Map.of("heldOn", LocalDate.now()), "Record what actually occurred. The original hearing remains in the register.",
                values -> api.held(h.id(), CaptureDialog.convert(values, ProceedingsApi.Held.class), token()));
    }
    @FXML private void onAdjourn() {
        var h = hearingTable.getSelectionModel().getSelectedItem();
        if (!caps.canManageHearings() || h == null) return;
        capture("Record adjournment", List.of(area("reason", "Adjournment reason", true), date("nextHearingDate", "Next hearing date", false)),
                Map.of(), "This records an adjournment; schedule the next hearing separately.",
                values -> api.adjourn(h.id(), CaptureDialog.convert(values, ProceedingsApi.Adjourn.class), token()));
    }
    @FXML private void onDraft() {
        if (!caps.canManageOrders()) return;
        var hearings = hearingTable.getItems().stream().map(h -> new CaptureDialog.Choice(h.id(), h.purpose() + " — " + h.scheduledDate())).toList();
        var types = List.of("PROCEDURAL", "INTERIM", "DIRECTIONS", "AWARD", "OTHER").stream()
                .map(t -> new CaptureDialog.Choice(t, t)).toList();
        capture("Record reasoned order", List.of(choice("hearingId", "Related hearing", false, hearings),
                choice("orderType", "Order type", true, types), text("orderNumber", "Order number", false),
                text("title", "Title", true), date("orderDate", "Order date", true), area("reasonedText", "Reasons and directions", true)),
                Map.of("orderDate", LocalDate.now(), "orderType", "DIRECTIONS"),
                "Record the supplied directions or operative order. Earlier orders remain immutable. Computation, review and finalization use Compensation & Awards.",
                values -> api.draft(caseId, CaptureDialog.convert(values, ProceedingsApi.Draft.class), token()));
    }
    @FXML private void onPronounce() {
        var order = orderTable.getSelectionModel().getSelectedItem();
        if (!caps.canManageOrders() || order == null) return;
        capture("Record order pronouncement", List.of(date("pronouncedDate", "Pronounced on", true), text("pronouncedBy", "Pronounced by", true)),
                Map.of("pronouncedDate", LocalDate.now()), "Confirm the actual pronouncement; order reasons cannot be edited.",
                values -> api.pronounce(order.id(), CaptureDialog.convert(values, ProceedingsApi.Pronounce.class), token()));
    }
    @FXML private void onCertify() {
        var order = orderTable.getSelectionModel().getSelectedItem();
        if (!caps.canManageOrders() || order == null) return;
        busy = true; actions();
        Task<List<DocumentRecord>> task = new Task<>() {
            @Override protected List<DocumentRecord> call() throws Exception { return cases.documents().listDocuments(caseId, token()); }
        };
        task.setOnSucceeded(e -> {
            busy = false; actions();
            var choices = task.getValue().stream().filter(d -> "AVAILABLE".equals(d.status()) && d.latestVersionNumber() > 0)
                    .map(d -> new CaptureDialog.Choice(d.id(), d.title())).toList();
            capture("Attach certified order copy", List.of(choice("documentId", "Certified copy document", true, choices)), Map.of(),
                    "Select the certified copy uploaded on this case. This records the attachment; external transmission is not claimed.",
                    values -> api.certify(order.id(), ((Number) values.get("documentId")).longValue(), token()));
        });
        task.setOnFailed(e -> { busy = false; actions(); failed(task.getException()); }); start(task);
    }
    private void capture(String title, List<CaptureDialog.Field> fields, Map<String,Object> initial, String hint, CaptureDialog.Save save) {
        new CaptureDialog(refreshButton.getScene().getWindow(), title, fields, initial, hint)
                .saveWith(save, saved -> refresh(), this::failed);
    }
    private void failed(Throwable cause) {
        if (cause instanceof ApiException api && api.isUnauthorized()) { auth.invalidateSession(); nav.showLogin(); return; }
        feedback(cause instanceof ApiException api ? api.userMessage() : "Could not load proceedings. Please retry.", true);
    }
    private void feedback(String message, boolean error) {
        feedbackLabel.setText(message); feedbackLabel.getStyleClass().setAll("status-label", error ? "status-error" : "status-info");
    }
    private static SimpleStringProperty value(Object value) { return new SimpleStringProperty(value == null ? "—" : value.toString()); }
    private static void start(Task<?> task) { Thread t = new Thread(task, "tribunaltrack-proceedings"); t.setDaemon(true); t.start(); }
    private record Loaded(List<ProceedingsApi.Hearing> hearings, List<ProceedingsApi.Order> orders, List<ProceedingsApi.Notice> notices) {}
}

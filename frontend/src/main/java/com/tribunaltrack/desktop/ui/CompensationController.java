package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.*;
import com.tribunaltrack.desktop.api.compensation.CompensationApi;
import com.tribunaltrack.desktop.api.compensation.CompensationApi.*;
import com.tribunaltrack.desktop.api.workflow.WorkflowApi;
import com.tribunaltrack.desktop.auth.*;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

/** Connected G workspace. Persisted server records drive every amount and lifecycle action. */
public final class CompensationController {
    private final CompensationApi api;
    private final WorkflowApi workflow;
    private final AuthService auth;
    private final Navigator nav;
    private final Capabilities caps;
    private final long caseId;
    private final VBox root=new VBox(12);
    private final Label state=new Label(),feedback=new Label(),awardLabel=new Label(),financeLabel=new Label();
    private final ProgressIndicator spinner=new ProgressIndicator();
    private final TableView<Computation> scenarios=new TableView<>();
    private final TextArea scenarioDetails=new TextArea(),awardDetails=new TextArea();
    private final ComboBox<Computation> left=new ComboBox<>(),right=new ComboBox<>();
    private final TableView<CompensationPresentation.Comparison> comparison=new TableView<>();
    private final TableView<Allocation> allocationTable=new TableView<>();
    private final TableView<Payment> paymentTable=new TableView<>();
    private final TableView<Obligation> obligationTable=new TableView<>();
    private final Map<String,Button> buttons=new LinkedHashMap<>();
    private Context context;
    private List<Computation> computations=List.of();
    private Award award;
    private Finance finance;
    private List<Review> reviews=List.of();
    private boolean busy;
    private final TabPane sections = new TabPane();
    private String requestedSection;
    private Long requestedRecordId;
    public CompensationController(CompensationApi api,WorkflowApi workflow,AuthService auth,Navigator nav,long caseId) {
        this.api=api;this.workflow=workflow;this.auth=auth;this.nav=nav;this.caseId=caseId;caps=Capabilities.from(auth);
        root.getStyleClass().add("module-root");root.setPadding(new Insets(12));
        AwardTypography.apply(root);
        Label title=new Label("Compensation & Awards");title.getStyleClass().add("module-title");
        Label hint=new Label("Saved injury assessments, reasoned review and evidenced finance. Amounts come from supplied sources or explicit assumptions; no statutory formula or money transfer is performed.");
        hint.setWrapText(true);hint.getStyleClass().add("module-hint");spinner.setPrefSize(22,22);
        feedback.setWrapText(true);feedback.setId("compensationFeedback");state.setId("compensationState");
        sections.setId("compensationSections");sections.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        sections.getTabs().addAll(new Tab("Saved scenarios",scenarioPane()),new Tab("Compare scenarios",comparisonPane()),
                new Tab("Award & finance",awardPane()),new Tab("Compliance & reports",compliancePane()));
        VBox.setVgrow(sections,Priority.ALWAYS);root.getChildren().addAll(new HBox(12,title,button("refresh","Refresh",this::refresh),spinner),hint,state,feedback,sections);
        scenarios.getSelectionModel().selectedItemProperty().addListener((o,a,b)->selection());
        left.valueProperty().addListener((o,a,b)->compare());right.valueProperty().addListener((o,a,b)->compare());
        obligationTable.getSelectionModel().selectedItemProperty().addListener((o,a,b)->actions());refresh();
    }
    public Node view(){return root;}
    void openRecord(String section, Long id) {
        requestedSection = section; requestedRecordId = id;
        sections.getSelectionModel().select(Set.of("COMPLIANCE", "REPORTS").contains(section) ? 3 : "SCENARIOS".equals(section) ? 0 : 2);
        if (!busy) focusRecord();
    }
    private void focusRecord() {
        if (requestedSection == null) return;
        if ("SCENARIOS".equals(requestedSection) && requestedRecordId != null) {
            var computation = computations.stream().filter(c -> requestedRecordId.equals(c.id())).findFirst();
            if (computation.isPresent()) { scenarios.getSelectionModel().select(computation.get()); scenarios.scrollTo(computation.get()); }
            else feedback("The linked saved computation is no longer visible. Reload or check current access.", true);
        } else if (requestedRecordId != null && (award == null || !requestedRecordId.equals(award.id()))) {
            feedback("The linked award is not the loaded case award. Reload or check current access.", true);
        }
        requestedSection = null; requestedRecordId = null;
    }
    private Node scenarioPane(){
        column(scenarios,"Scenario / revision",c->c.scenario()==null?"Legacy computation":c.scenario().name()+" · r"+c.scenario().revision(),230);
        column(scenarios,"Principal INR",c->money(c.total()),145);column(scenarios,"Recorded",c->c.calculatedAt().toString(),195);
        column(scenarios,"State",c->c.finalized()?"Finalized / locked":"Recorded / immutable",190);
        scenarios.setId("scenarioTable");scenarios.setPrefHeight(210);scenarios.setPlaceholder(new Label("No saved computations. Create an injury scenario."));
        readonly(scenarioDetails,"scenarioDetails",8);
        return pane(flow(button("newScenario","New scenario",()->scenario(null,false)),button("reviseScenario","Edit as new revision",()->scenario(selected(),false)),
                button("forkScenario","Create comparison scenario",()->scenario(selected(),true)),button("computationReport","Computation report",()->download(true,"computation"))),scenarios,scenarioDetails);
    }
    private Node comparisonPane(){
        left.setId("comparisonLeft");right.setId("comparisonRight");left.setPrefWidth(420);right.setPrefWidth(420);
        left.setPromptText("First saved revision");right.setPromptText("Second saved revision");
        column(comparison,"Entered head",CompensationPresentation.Comparison::head,180);column(comparison,"First INR",c->money(c.first()),135);
        column(comparison,"Second INR",c->money(c.second()),135);column(comparison,"Difference (second − first)",c->money(c.difference()),195);
        column(comparison,"First basis",CompensationPresentation.Comparison::firstBasis,300);column(comparison,"Second basis",CompensationPresentation.Comparison::secondBasis,300);
        comparison.setId("scenarioComparison");comparison.setPrefHeight(420);comparison.setPlaceholder(new Label("Select two saved revisions for the same claimant."));
        return pane(new Label("Comparison uses saved server amounts. A higher amount is not a recommendation or legal entitlement."),flow(left,right),comparison);
    }
    private Node awardPane(){
        awardLabel.setId("awardStatus");awardLabel.setWrapText(true);readonly(awardDetails,"awardDetails",7);financeLabel.setId("financeSummary");financeLabel.setWrapText(true);
        column(allocationTable,"Claimant",Allocation::claimantName,230);column(allocationTable,"Released allocation",a->money(a.released()),175);column(allocationTable,"Protected allocation",a->money(a.protectedAmount()),175);
        allocationTable.setId("awardAllocations");allocationTable.setPrefHeight(120);allocationTable.setPlaceholder(new Label("No allocation recorded."));
        column(paymentTable,"Recipient",Payment::recipientName,150);column(paymentTable,"Reported INR",p->money(p.amount()),140);column(paymentTable,"Paid on",p->p.paidOn().toString(),115);
        column(paymentTable,"Reference",Payment::paymentReference,150);column(paymentTable,"Evidence / reconciliation",p->p.evidence()==null?"No uploaded evidence":p.status()+" · document #"+p.evidence().documentId()+" v"+p.evidence().versionNumber(),290);
        paymentTable.setId("awardPayments");paymentTable.setPrefHeight(150);paymentTable.setPlaceholder(new Label("Allocation alone does not prove payment."));
        return scroll(pane(flow(button("claimantResponse","Record claimant response",this::milestone),button("awardRoute","Record award route",this::route),
                button("draftAward","Create reasoned draft",()->draft(false)),button("reviseAward","Revise draft",()->draft(true)),button("reviewAward","Record review",this::review),button("finalizeAward","Finalize reviewed award",this::finalizeAward)),
                awardLabel,awardDetails,new Separator(),financeLabel,flow(button("awardDeposit","Record deposit",this::deposit),button("awardProtection","Record protection direction",this::protection),
                button("awardAllocation","Record allocation",this::allocation),button("awardPayment","Record payment evidence",this::payment),button("awardReconcile","Reconcile",()->run(()->api.reconcile(award.id(),token()),"Reconciliation saved.")),
                button("awardInstrument","Record protected instrument",this::instrument)),allocationTable,paymentTable));
    }
    private Node compliancePane(){
        column(obligationTable,"Recorded obligation",o->label(o.category()),255);column(obligationTable,"Responsible party",o->label(o.responsibleParty()),165);column(obligationTable,"Recipient",Obligation::recipient,170);
        column(obligationTable,"Due / source",o->Objects.toString(o.dueDate(),"Not set")+" · "+Objects.toString(o.dueDateSource(),"No source"),220);
        column(obligationTable,"State",Obligation::status,110);column(obligationTable,"Evidence / outcome",o->Objects.toString(o.evidenceReference(),"")+" "+Objects.toString(o.outcome(),""),260);
        obligationTable.setId("awardObligations");obligationTable.setPrefHeight(330);obligationTable.setPlaceholder(new Label("Record only applicable duties and sourced deadlines."));
        Label hint=new Label("Summary XVI retains the existing Form XIV prerequisite. Submitted summaries and copies stay immutable. Compliance reports show recorded facts at generation time; external delivery is not simulated.");hint.setWrapText(true);
        return pane(hint,flow(button("awardObligation","Add obligation",this::obligation),button("submitObligation","Mark submitted",()->obligationTransition(false)),button("completeObligation","Record completion",()->obligationTransition(true))),
                obligationTable,flow(button("awardWrittenSubmission","Record written submission XIV",this::written),button("summaryXvi","Record summary XVI",()->summary("XVI")),button("summaryXvii","Record summary XVII",()->summary("XVII")),
                button("awardReport","Award report",()->download(false,"award")),button("complianceReport","Compliance report",()->download(false,"compliance"))));
    }
    public void refresh(){
        if(busy)return;busy=true;actions();spinner.setVisible(true);state.setText("Loading saved computations and award records…");Long selectedId=selected()==null?null:selected().id();
        Task<Loaded> task=new Task<>(){@Override protected Loaded call()throws Exception{
            var c=api.context(caseId,token());var calculations=api.computations(caseId,token());var awards=api.awards(caseId,token());Award a=awards.isEmpty()?null:awards.get(0);
            return new Loaded(c,calculations,a,a==null?null:api.finance(a.id(),token()),a==null?List.of():api.reviews(a.id(),token()),a==null?List.of():api.history(a.id(),token()));}};
        task.setOnSucceeded(e->{var data=task.getValue();context=data.context();computations=data.computations();award=data.award();finance=data.finance();reviews=data.reviews();
            scenarios.getItems().setAll(computations);if(selectedId!=null)computations.stream().filter(c->selectedId.equals(c.id())).findFirst().ifPresent(c->scenarios.getSelectionModel().select(c));
            if(selected()==null&&!computations.isEmpty())scenarios.getSelectionModel().selectLast();
            Computation oldLeft=left.getValue(),oldRight=right.getValue();left.getItems().setAll(computations);right.getItems().setAll(computations);
            if(oldLeft!=null)computations.stream().filter(c->c.id().equals(oldLeft.id())).findFirst().ifPresent(left::setValue);
            if(oldRight!=null)computations.stream().filter(c->c.id().equals(oldRight.id())).findFirst().ifPresent(right::setValue);
            if(left.getValue()==null&&!computations.isEmpty())left.setValue(computations.get(0));if(right.getValue()==null&&computations.size()>1)right.setValue(computations.get(computations.size()-1));
            state.setText("Case stage: "+context.caseStatus()+" · "+context.firNumber());
            if(award==null){awardLabel.setText("No award recorded. Record claimant response, select a saved computation and create a reasoned draft.");awardDetails.clear();financeLabel.setText("Finance begins with a reviewed finalized award.");}
            else{awardLabel.setText("Award #"+award.id()+" · "+award.status()+" · draft revision "+award.draftRevision()+" · computation #"+award.computationId());
                StringBuilder text=new StringBuilder("Reasoned draft:\n").append(award.reasons()).append("\n\n");
                data.history().forEach(d->text.append("Historical draft r").append(d.revision()).append(" · computation #").append(d.computationId()).append("\n").append(d.reasons()).append("\n\n"));
                reviews.forEach(r->text.append("Review #").append(r.id()).append(" r").append(r.draftRevision()).append(" · ").append(r.decision()).append(" · account #").append(r.reviewedBy()).append("\n").append(r.reviewNote()).append("\nAssumptions: ").append(r.assumptionsDecision()).append("\nInterest: ").append(money(r.interestAmount())).append(" · ").append(r.interestExplanation()).append("\nOrder source #").append(r.orderDocumentId()).append(" v").append(r.orderVersionNumber()).append("\n\n"));
                awardDetails.setText(text.toString());financeLabel.setText(financeText(finance));}
            allocationTable.getItems().setAll(finance==null?List.of():finance.allocations());paymentTable.getItems().setAll(finance==null?List.of():finance.payments());obligationTable.getItems().setAll(finance==null?List.of():finance.obligations());
            busy=false;spinner.setVisible(false);selection();actions();focusRecord();});
        task.setOnFailed(e->{busy=false;context=null;computations=List.of();award=null;finance=null;reviews=List.of();
            scenarios.getItems().clear();left.getItems().clear();right.getItems().clear();comparison.getItems().clear();
            scenarioDetails.clear();awardDetails.clear();awardLabel.setText("Award records unavailable in current access.");financeLabel.setText("");
            allocationTable.getItems().clear();paymentTable.getItems().clear();obligationTable.getItems().clear();
            spinner.setVisible(false);state.setText("Could not load award workspace. Refresh to retry.");failure(task.getException());actions();});start(task);
    }
    private void selection(){var c=selected();if(c==null)scenarioDetails.clear();else{
        StringBuilder text=new StringBuilder(c.toString()).append("\n");if(c.scenario()!=null)text.append(c.scenario().methodNote()).append("\n\n");
        c.items().forEach((head,amount)->text.append(label(head)).append(" · ").append(money(amount)).append("\n").append(CompensationPresentation.basis(c,head)).append("\n\n"));
        text.append("Saved principal total: ").append(money(c.total()));scenarioDetails.setText(text.toString());}actions();}
    private void compare(){try{comparison.getItems().setAll(CompensationPresentation.compare(left.getValue(),right.getValue()));}catch(IllegalArgumentException e){comparison.getItems().clear();feedback(e.getMessage(),true);}}
    private void actions(){
        boolean ready=!busy&&context!=null,hasAward=ready&&award!=null,draftAward=hasAward&&"DRAFT".equals(award.status()),finalAward=hasAward&&!draftAward;
        disable("refresh",busy);disable("newScenario",!ready||!caps.canCalculateCompensation());disable("reviseScenario",!ready||!caps.canCalculateCompensation()||selected()==null||selected().finalized()||selected().scenario()==null);
        disable("forkScenario",!ready||!caps.canCalculateCompensation()||selected()==null);disable("draftAward",!ready||!caps.canCreateAward()||award!=null||selected()==null||selected().finalized());
        disable("reviseAward",!draftAward||!caps.canCreateAward()||selected()==null||selected().finalized());disable("reviewAward",!draftAward||!caps.canFinalizeAward());
        var approved=latestReview();disable("finalizeAward",!draftAward||!caps.canFinalizeAward()||approved==null||!"APPROVE".equals(approved.decision())||approved.draftRevision()!=award.draftRevision());
        disable("claimantResponse",!ready||!caps.canAdministerDeadlines());disable("awardRoute",!ready||!caps.canTransitionWorkflow()||!"INSURER_DECISION".equals(context.caseStatus()));
        disable("awardDeposit",!finalAward||!caps.has("AWARD_DEPOSIT_ADMIN")||finance==null||finance.deposited().compareTo(finance.payable())>=0);
        disable("awardProtection",!finalAward||!caps.has("AWARD_PROTECTION_ADMIN")||finance==null||finance.allocated().signum()>0||finance.protectionConfigured().signum()>0);
        disable("awardAllocation",!finalAward||!caps.has("AWARD_DISBURSEMENT_ADMIN")||finance==null||!"COMPLETE".equals(finance.depositStatus())||!finance.allocations().isEmpty());
        disable("awardPayment",!finalAward||!caps.has("AWARD_DISBURSEMENT_ADMIN")||finance==null||finance.allocations().isEmpty());disable("awardReconcile",!finalAward||!caps.has("AWARD_DISBURSEMENT_ADMIN"));
        disable("awardInstrument",!finalAward||!caps.has("AWARD_PROTECTION_ADMIN"));disable("awardObligation",!finalAward||!caps.has("POST_AWARD_OBLIGATION_MANAGE"));
        var item=obligationTable.getSelectionModel().getSelectedItem();disable("submitObligation",!finalAward||!caps.has("POST_AWARD_OBLIGATION_MANAGE")||item==null||!"OPEN".equals(item.status()));
        disable("completeObligation",!finalAward||!caps.has("POST_AWARD_OBLIGATION_MANAGE")||item==null||Set.of("COMPLETED","CANCELLED").contains(item.status()));
        disable("awardWrittenSubmission",!ready||!caps.isPresidingOfficer()||!caps.canSubmitForms());disable("summaryXvi",!finalAward||!caps.isPresidingOfficer()||!caps.canSubmitForms());disable("summaryXvii",!finalAward||!caps.isPresidingOfficer()||!caps.canSubmitForms());
        disable("computationReport",!ready||selected()==null);disable("awardReport",!hasAward);disable("complianceReport",!hasAward);
    }
    private void scenario(Computation initial,boolean fork){new InjuryScenarioDialog(root.getScene().getWindow(),context,initial,fork).show(r->api.saveScenario(caseId,r,token()),this::refresh,this::failure);}
    private void draft(boolean revision){var computation=selected();var current=award;Map<String,Object> initial=new LinkedHashMap<>();initial.put("computationId",computation.id());if(current!=null){initial.put("basis",current.basis());initial.put("reasons",current.reasons());}
        capture(revision?"Revise reasoned award":"Create reasoned award",List.of(CaptureDialog.Field.choice("computationId","Saved computation",true,computations.stream().filter(c->!c.finalized()).map(c->new CaptureDialog.Choice(c.id(),c.toString())).toList()),
                CaptureDialog.Field.choice("basis","Existing award route",true,List.of(new CaptureDialog.Choice("CONSENT","Consent"),new CaptureDialog.Choice("INQUIRY","Inquiry"),new CaptureDialog.Choice("DISPUTED_LIABILITY","Disputed liability inquiry"))),CaptureDialog.Field.area("reasons","Reasoned draft",true)),initial,
                "Claimant response and existing gates remain authoritative. Draft revisions retain all prior records.",v->{Long id=((Number)v.get("computationId")).longValue();return revision?api.revise(current.id(),new Revise(current.draftRevision(),id,v.get("basis").toString(),v.get("reasons").toString()),token()):api.draft(caseId,new Draft(id,v.get("basis").toString(),v.get("reasons").toString()),token());});}
    private void review(){var current=award;capture("Record Tribunal review",List.of(CaptureDialog.Field.choice("decision","Review decision",true,List.of(new CaptureDialog.Choice("CHANGES_REQUESTED","Changes requested"),new CaptureDialog.Choice("APPROVE","Approve this saved draft"))),
                CaptureDialog.Field.area("reviewNote","Review reasons",true),CaptureDialog.Field.area("assumptionsDecision","Evidence / assumptions decision",true),CaptureDialog.Field.money("interestAmount","Operative-order interest amount (INR)",false),
                CaptureDialog.Field.area("interestExplanation","Interest decision and order passage",false),CaptureDialog.Field.choice("sourceKey","Certified operative AWARD copy",false,InjuryScenarioDialog.evidenceChoices(context,true))),Map.of(),
                "Approval requires resolved evidence, explicit assumptions, current route and a certified AWARD order. Enter the order's interest amount, including zero; no rate formula is applied.",v->{var source=v.get("sourceKey")==null?null:InjuryScenarioDialog.findEvidence(context,v.get("sourceKey"));
                    return api.review(current.id(),new ReviewRequest(current.draftRevision(),v.get("decision").toString(),v.get("reviewNote").toString(),v.get("assumptionsDecision").toString(),(BigDecimal)v.get("interestAmount"),(String)v.get("interestExplanation"),source==null?null:source.documentId(),source==null?null:source.versionNumber()),token());});}
    private void finalizeAward(){var current=award;var approved=latestReview();capture("Finalize reviewed award",List.of(CaptureDialog.Field.date("awardDate","Award date from operative order",true)),Map.of(),
            "Finalizes draft r"+current.draftRevision()+" after review #"+approved.id()+" with interest "+money(approved.interestAmount())+". Role, revision, prerequisites and evidence are rechecked by the server.",
            v->api.finalizeAward(current.id(),new Finalize((LocalDate)v.get("awardDate"),approved.interestAmount(),current.draftRevision(),approved.id()),token()));}
    private void milestone(){capture("Record claimant response",List.of(CaptureDialog.Field.area("detail","Recorded response and decision",true),evidenceField(true)),Map.of(),
            "Records the existing CLAIMANT_RESPONSE milestone with its supplied evidence; it does not infer consent or external filing.",v->{var source=source(v);workflow.recordMilestone(caseId,"CLAIMANT_RESPONSE",v.get("detail")+" | "+reference(source),token());return null;});}
    private void route(){capture("Record existing award route",List.of(CaptureDialog.Field.choice("targetStatus","Case route",true,List.of(new CaptureDialog.Choice("CONSENT_AWARD","Consent award"),new CaptureDialog.Choice("INQUIRY","Inquiry"))),
            CaptureDialog.Field.area("reason","Recorded reason and basis",true)),Map.of(),"Follow the existing case-status graph and the recorded claimant response.",v->workflow.transition(caseId,new com.tribunaltrack.desktop.api.workflow.dto.TransitionRequest(v.get("targetStatus").toString(),v.get("reason").toString()),token()));}
    private void deposit(){var current=award;capture("Record award deposit",List.of(CaptureDialog.Field.money("amount","This deposit increment (INR)",true),CaptureDialog.Field.date("depositedAt","Actual deposit date",true)),Map.of(),
            "Outstanding deposit: "+money(finance.payable().subtract(finance.deposited()))+". Includes order-entered interest; this records funds and never initiates a transfer.",v->{api.deposit(current.id(),CaptureDialog.convert(v,Deposit.class),token());return null;});}
    private void protection(){var current=award;capture("Record protection direction",List.of(CaptureDialog.Field.money("protectedAmount","Ordered protected amount (INR)",true),CaptureDialog.Field.text("instrument","Instrument specified in order",true)),Map.of(),
            "Record the supplied order direction. Protected amounts are separately reconciled to recorded instruments.",v->{api.protection(current.id(),CaptureDialog.convert(v,Protection.class),token());return null;});}
    private void allocation(){var current=award;capture("Record injury claimant allocation",List.of(CaptureDialog.Field.choice("claimantPersonId","Verified injured claimant",true,context.claimants().stream().map(o->new CaptureDialog.Choice(o.id(),o.label())).toList()),
            CaptureDialog.Field.money("releasedAmount","Released allocation including ordered interest (INR)",true),CaptureDialog.Field.money("protectedAmount","Protected allocation (INR)",true)),Map.of(),
            "One claimant in this adult injury path. Released + protected must equal "+money(finance.payable())+" and match the protection direction. Allocation does not prove payment.",v->{api.allocate(current.id(),List.of(CaptureDialog.convert(v,AllocationRequest.class)),token());return null;});}
    private void payment(){var current=award;capture("Record uploaded payment evidence",List.of(CaptureDialog.Field.choice("recipientPersonId","Allocated claimant",true,finance.allocations().stream().map(a->new CaptureDialog.Choice(a.claimantPersonId(),a.claimantName())).toList()),
            CaptureDialog.Field.money("amount","Actual payment amount (INR)",true),CaptureDialog.Field.date("paidOn","Actual payment date",true),CaptureDialog.Field.text("payer","Payer from evidence",true),
            CaptureDialog.Field.choice("paymentMethod","Payment method",true,List.of("NEFT","RTGS","IMPS","UPI","CHEQUE","DD","CASH","OTHER").stream().map(s->new CaptureDialog.Choice(s,s)).toList()),CaptureDialog.Field.text("paymentReference","Transaction / receipt reference",true),evidenceField(true)),Map.of(),
            "Records supplied facts and source; no bank verification is implied. Reconciliation checks the released allocation before disbursement.",v->{var source=source(v);Long claimant=((Number)v.get("recipientPersonId")).longValue();String name=finance.allocations().stream().filter(a->a.claimantPersonId().equals(claimant)).findFirst().orElseThrow().claimantName();
                return api.payment(current.id(),new PaymentRequest(claimant,name,(BigDecimal)v.get("amount"),(LocalDate)v.get("paidOn"),v.get("payer").toString(),v.get("paymentMethod").toString(),v.get("paymentReference").toString(),source.documentId(),source.versionNumber()),token());});}
    private void instrument(){var current=award;capture("Record order-directed protected instrument",List.of(CaptureDialog.Field.text("orderReference","Order reference / passage",true),CaptureDialog.Field.text("instrument","Bank / instrument reference",true),
            CaptureDialog.Field.money("principalAmount","Recorded protected amount (INR)",true),CaptureDialog.Field.date("openedOn","Actual opening date",true),CaptureDialog.Field.date("dueDate","Ordered maturity / term date",true),CaptureDialog.Field.area("description","Single term from order",true)),Map.of(),
            "Records one supplied term; no annuity formula or inferred schedule. Complex schedules retain the existing API.",v->{BigDecimal amount=(BigDecimal)v.get("principalAmount");api.instrument(current.id(),new Instrument(v.get("orderReference").toString(),v.get("instrument").toString(),amount,(LocalDate)v.get("openedOn"),List.of(new Term(1,(LocalDate)v.get("dueDate"),amount,v.get("description").toString()))),token());return null;});}
    private void obligation(){var current=award;capture("Record applicable post-award obligation",List.of(CaptureDialog.Field.choice("category","Existing obligation category",true,List.of("DEPOSIT_NOTICE_AND_COMPLIANCE","MODE_OF_RELEASE","AWARD_PROTECTION_DIRECTION","COMPUTATION_AND_COMPLIANCE_SUMMARY","COMPLIANCE_DATE_AND_EXECUTION","AWARD_COPY_TO_CRIMINAL_COURT","IO_COPY_TO_CRIMINAL_COURT","AWARD_COPY_TO_SLSA","AWARD_REGISTER_RECORD_KEEPING").stream().map(s->new CaptureDialog.Choice(s,label(s))).toList()),
            CaptureDialog.Field.text("recipient","Recipient",true),CaptureDialog.Field.date("dueDate","Sourced due date",false),CaptureDialog.Field.text("dueDateSource","Order / validated deadline source",false)),Map.of("awardId",current.id()),
            "Only record applicable duties. An entered deadline needs its source; delivery is not simulated.",v->api.obligation(caseId,CaptureDialog.convert(v,CreateObligation.class),token()));}
    private void obligationTransition(boolean complete){var item=obligationTable.getSelectionModel().getSelectedItem();List<CaptureDialog.Field> fields=new ArrayList<>();fields.add(CaptureDialog.Field.date(complete?"completedAt":"submittedAt",complete?"Actual completion date":"Actual submission date",true));fields.add(evidenceField(true));if(complete)fields.add(CaptureDialog.Field.area("outcome","Recorded outcome",true));
        capture(complete?"Record obligation completion":"Record obligation submission",fields,Map.of(),"Record actual evidence and outcome; no external transmission is performed.",v->{String evidence=reference(source(v));return complete?api.completeObligation(item.id(),new CompleteObligation((LocalDate)v.get("completedAt"),evidence,v.get("outcome").toString()),token()):api.submitObligation(item.id(),new SubmitObligation((LocalDate)v.get("submittedAt"),evidence),token());});}
    private void written(){capture("Record received written submission XIV",List.of(CaptureDialog.Field.date("recordedOn","Actual recorded date",true),CaptureDialog.Field.area("summary","Recorded written submission",true),evidenceField(true)),Map.of(),
            "Uses current Form XIV authority and prerequisites. Record the supplied filing; legal applicability requires domain review.",v->{var source=source(v);api.writtenSubmission(caseId,new WrittenSubmission(v.get("recordedOn").toString(),v.get("summary").toString(),source.documentId(),source.versionNumber(),source.contentHash()),token());return null;});}
    private void summary(String number){run(()->{api.summary(award.id(),number,token());return null;},"Immutable summary "+number+" recorded.");}
    private void download(boolean computation,String kind){ContextMenu formats=new ContextMenu();for(String format:List.of("pdf","html")){MenuItem item=new MenuItem(format.equals("pdf")?"Download paginated PDF":"Download complete UTF-8 HTML");item.setOnAction(e->saveReport(computation,kind,format));formats.getItems().add(item);}formats.show(buttons.get(computation?"computationReport":kind.equals("award")?"awardReport":"complianceReport"),javafx.geometry.Side.BOTTOM,0,0);}
    private void saveReport(boolean computation,String kind,String format){long id=computation?selected().id():award.id();FileChooser chooser=new FileChooser();chooser.setTitle("Save complete "+kind+" report");chooser.setInitialFileName(kind+"-"+id+"."+format);chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(format.toUpperCase(Locale.ROOT),"*."+format));var file=chooser.showSaveDialog(root.getScene().getWindow());if(file==null)return;
        run(()->{DownloadedFile result=computation?api.computationReport(id,format,token()):api.awardReport(id,kind,format,token());AtomicFiles.writeAtomically(file.toPath(),result.content());return null;},"Saved report to "+file.getName());}
    private CaptureDialog.Field evidenceField(boolean required){return CaptureDialog.Field.choice("sourceKey","Uploaded evidence version",required,InjuryScenarioDialog.evidenceChoices(context,false));}
    private EvidenceOption source(Map<String,Object> values){return InjuryScenarioDialog.findEvidence(context,values.get("sourceKey"));}
    private static String reference(EvidenceOption source){return "Document #"+source.documentId()+" v"+source.versionNumber()+" SHA-256 "+source.contentHash();}
    private void capture(String title,List<CaptureDialog.Field> fields,Map<String,Object> initial,String hint,CaptureDialog.Save save){new CaptureDialog(root.getScene().getWindow(),title,fields,initial,hint).useAwardTypeface().saveWith(save,saved->refresh(),this::failure);}
    @FunctionalInterface private interface Work{Object run()throws Exception;}
    private void run(Work work,String message){if(busy)return;busy=true;actions();spinner.setVisible(true);Task<Object> task=new Task<>(){@Override protected Object call()throws Exception{return work.run();}};task.setOnSucceeded(e->{busy=false;spinner.setVisible(false);feedback(message,false);refresh();});task.setOnFailed(e->{busy=false;spinner.setVisible(false);failure(task.getException());actions();});start(task);}
    private void failure(Throwable cause){if(cause instanceof ApiException api&&api.isUnauthorized()){auth.invalidateSession();nav.showLogin();return;}feedback(cause instanceof ApiException api?api.userMessage():cause instanceof IllegalArgumentException?cause.getMessage():"Could not complete this action. Refresh and retry.",true);}
    private void feedback(String message,boolean error){feedback.setText(message);feedback.getStyleClass().setAll("status-label",error?"status-error":"status-info");}
    private Computation selected(){return scenarios.getSelectionModel().getSelectedItem();}private Review latestReview(){return reviews.isEmpty()?null:reviews.get(reviews.size()-1);}private String token(){return auth.accessToken().orElse(null);}
    private Button button(String id,String title,Runnable action){Button b=new Button(title);b.setId(id+"Button");b.setOnAction(e->action.run());buttons.put(id,b);return b;}
    private void disable(String id,boolean disabled){var b=buttons.get(id);if(b!=null)b.setDisable(disabled);}
    private static String financeText(Finance f){return "Principal "+money(f.principal())+"   ·   Order-entered interest "+money(f.orderInterest())+"   ·   Payable "+money(f.payable())
            +"\nDeposited "+money(f.deposited())+" ("+f.depositStatus()+")   ·   Allocated "+money(f.allocated())+"\nReleased allocation "+money(f.released())+"   ·   Protected allocation "+money(f.protectedAmount())+"   ·   Recorded instrument "+money(f.protectedInstrumentRecorded())
            +"\nReported payments "+money(f.reportedPaid())+"   ·   Uploaded-evidence payments "+money(f.evidencedPaid())+"   ·   Release outstanding "+money(f.remainingRelease())+"\n"+String.join("\n",f.blockers());}
    private static String money(BigDecimal value){return CompensationPresentation.money(value);}private static String label(String value){return CompensationPresentation.label(value);}
    private static VBox pane(Node... nodes){VBox p=new VBox(12,nodes);p.setPadding(new Insets(12));return p;}private static FlowPane flow(Node... nodes){return new FlowPane(8,8,nodes);}private static ScrollPane scroll(Node node){ScrollPane p=new ScrollPane(node);p.setFitToWidth(true);return p;}
    private static void readonly(TextArea area,String id,int rows){area.setId(id);area.setEditable(false);area.setWrapText(true);area.setPrefRowCount(rows);AwardTypography.apply(area);}
    private static <T> void column(TableView<T> table,String title,Function<T,String> value,int width){TableColumn<T,String> column=new TableColumn<>(title);column.setCellValueFactory(c->new SimpleStringProperty(Objects.toString(value.apply(c.getValue()),"Not recorded")));column.setPrefWidth(width);table.getColumns().add(column);}
    private static void start(Task<?> task){Thread worker=new Thread(task,"tribunaltrack-award-workspace");worker.setDaemon(true);worker.start();}
    private record Loaded(Context context,List<Computation> computations,Award award,Finance finance,List<Review> reviews,List<DraftHistory> history){}
}

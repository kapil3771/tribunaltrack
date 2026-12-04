package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.compensation.CompensationApi.*;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Consumer;

/** Editing a saved scenario creates another immutable computation; closing on failure never loses inputs. */
final class InjuryScenarioDialog {
    @FunctionalInterface interface Save { Object apply(SaveScenario request)throws Exception; }
    private final Dialog<Void> dialog=new Dialog<>();
    private final TextField name=new TextField();
    private final ComboBox<Option> claimant=new ComboBox<>();
    private final TextArea method=new TextArea();
    private final TableView<InputRequest> table=new TableView<>();
    private final Label error=new Label();
    private final Context context;
    private final Long previous;
    InjuryScenarioDialog(Window owner,Context context,Computation initial,boolean fork) {
        this.context=context;previous=initial==null||fork?null:initial.id();
        dialog.setTitle(previous==null?"New saved injury scenario":"Save scenario revision");dialog.initOwner(owner);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        AwardTypography.apply(dialog.getDialogPane());
        ((Button)dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Save scenario");
        name.setId("scenarioName");claimant.setId("scenarioClaimant");method.setId("scenarioMethod");table.setId("scenarioInputTable");
        claimant.getItems().setAll(context.claimants());name.setPromptText("e.g. Supported costs or Alternative assessment");
        method.setWrapText(true);method.setPrefRowCount(3);method.setPromptText("Record the basis for entered amounts and any unresolved rule decisions. No legal formula is applied.");
        if(initial!=null) {
            name.setText(initial.scenario()==null?"New injury scenario":initial.scenario().name()+(fork?" comparison":""));
            claimant.getItems().stream().filter(o->o.id().equals(initial.victimPersonId())).findFirst().ifPresent(claimant::setValue);
            if(initial.scenario()!=null) {
                method.setText(initial.scenario().methodNote());
                initial.scenario().inputs().forEach(i->table.getItems().add(new InputRequest(i.head(),i.amount(),i.basis(),i.explanation(),i.documentId(),i.versionNumber())));
            }
        }
        if(previous!=null){name.setDisable(true);claimant.setDisable(true);}
        if(claimant.getValue()==null&&claimant.getItems().size()==1)claimant.setValue(claimant.getItems().get(0));
        column("Head",i->CompensationPresentation.label(i.head()),180);column("INR",i->i.amount().toPlainString(),100);
        column("Basis",i->CompensationPresentation.label(i.basis()),145);column("Explanation / evidence",i->i.explanation()
                +(i.documentId()==null?"":" · document #"+i.documentId()+" v"+i.versionNumber()),340);
        table.setPrefHeight(220);table.setPlaceholder(new Label("Add the supported injury heads and their basis."));
        Button add=new Button("Add head"),edit=new Button("Edit head"),remove=new Button("Remove head");
        add.setId("scenarioAddHead");edit.setId("scenarioEditHead");remove.setId("scenarioRemoveHead");
        add.setOnAction(e->head(null));edit.setOnAction(e->{var selected=table.getSelectionModel().getSelectedItem();if(selected!=null)head(selected);});
        remove.setOnAction(e->table.getItems().remove(table.getSelectionModel().getSelectedItem()));
        Label hint=new Label("Entered injury heads are summed by the server. Evidence links record provenance; assumptions remain explicit decisions. Missing evidence blocks award approval. Each save keeps the previous calculation.");
        hint.setWrapText(true);hint.setMaxWidth(850);hint.getStyleClass().add("module-hint");
        error.setWrapText(true);error.getStyleClass().add("status-error");error.setId("scenarioError");
        GridPane fields=new GridPane();fields.setHgap(12);fields.setVgap(10);
        labelled(fields,0,"Scenario name *",name);labelled(fields,1,"Injured claimant *",claimant);labelled(fields,2,"Method / rule decisions *",method);
        VBox content=new VBox(12,hint,fields,new HBox(8,add,edit,remove),table,error);content.setPadding(new Insets(16));
        dialog.getDialogPane().setContent(content);dialog.getDialogPane().setPrefWidth(900);
    }
    void show(Save save,Runnable saved,Consumer<Throwable> failure) {
        var ok=dialog.getDialogPane().lookupButton(ButtonType.OK);var cancel=dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        ok.addEventFilter(ActionEvent.ACTION,event->{
            event.consume();
            if(name.getText().isBlank()||name.getText().length()>120||claimant.getValue()==null||method.getText().isBlank()
                    ||method.getText().length()>8000||table.getItems().isEmpty()){
                error.setText("Enter a name (up to 120 characters), claimant, method and at least one injury head.");return;}
            var request=new SaveScenario(name.getText().trim(),claimant.getValue().id(),previous,method.getText().trim(),List.copyOf(table.getItems()));
            ok.setDisable(true);cancel.setDisable(true);dialog.getDialogPane().getContent().setDisable(true);dialog.setOnCloseRequest(e->e.consume());
            Task<Object> task=new Task<>(){@Override protected Object call()throws Exception{return save.apply(request);}};
            task.setOnSucceeded(e->{dialog.setOnCloseRequest(null);dialog.close();saved.run();});
            task.setOnFailed(e->{ok.setDisable(false);cancel.setDisable(false);dialog.getDialogPane().getContent().setDisable(false);dialog.setOnCloseRequest(null);
                if(task.getException() instanceof ApiException api&&api.isUnauthorized()){dialog.close();failure.accept(api);}
                else error.setText(task.getException() instanceof ApiException api?api.userMessage():"Could not save. Your entries are retained.");});
            Thread worker=new Thread(task,"tribunaltrack-scenario-save");worker.setDaemon(true);worker.start();
        });dialog.showAndWait();
    }
    private void head(InputRequest current) {
        Map<String,Object> initial=current==null?new LinkedHashMap<>():CaptureDialog.snapshot(current);
        if(current!=null&&current.documentId()!=null)initial.put("sourceKey",current.documentId()+":"+current.versionNumber());
        List<CaptureDialog.Field> fields=List.of(
                CaptureDialog.Field.choice("head","Existing injury head",true,context.heads().stream().map(h->new CaptureDialog.Choice(h,CompensationPresentation.label(h))).toList()),
                CaptureDialog.Field.money("amount","Entered amount (INR)",true),
                CaptureDialog.Field.choice("basis","Input basis",true,List.of(new CaptureDialog.Choice("EVIDENCE_LINKED","Linked evidence — value entered from source"),
                        new CaptureDialog.Choice("ASSUMPTION","Explicit assumption / assessment"),new CaptureDialog.Choice("MISSING_EVIDENCE","Missing evidence — blocks approval"))),
                CaptureDialog.Field.area("explanation","Basis / assumptions / source passage",true),
                CaptureDialog.Field.choice("sourceKey","Uploaded evidence version",false,evidenceChoices(context,false)));
        new CaptureDialog(dialog.getDialogPane().getScene().getWindow(),current==null?"Add injury head":"Edit injury head",fields,initial,
                "Enter an amount, never a guessed multiplier or statutory formula. Link a source only for evidence-linked inputs.")
                .useAwardTypeface().saveWith(values->{String basis=values.get("basis").toString();Long doc=null;Integer version=null;
                    if("EVIDENCE_LINKED".equals(basis)){var source=findEvidence(context,values.get("sourceKey"));doc=source.documentId();version=source.versionNumber();}
                    else if(values.get("sourceKey")!=null)throw new IllegalArgumentException("Select evidence-linked basis to attach a document.");
                    return new InputRequest(values.get("head").toString(),(BigDecimal)values.get("amount"),basis,values.get("explanation").toString(),doc,version);
                },result->{var input=(InputRequest)result;
                    if(table.getItems().stream().anyMatch(i->i!=current&&i.head().equals(input.head()))){error.setText("This head is already recorded; edit it instead.");return;}
                    if(current!=null)table.getItems().set(table.getItems().indexOf(current),input);else table.getItems().add(input);
                    error.setText("");},cause->error.setText(cause.getMessage()));
    }
    static List<CaptureDialog.Choice> evidenceChoices(Context context,boolean operativeOnly){return context.evidence().stream()
            .filter(e->!operativeOnly||e.operativeAward()).map(e->new CaptureDialog.Choice(e.documentId()+":"+e.versionNumber(),e.toString())).toList();}
    static EvidenceOption findEvidence(Context context,Object value){return context.evidence().stream()
            .filter(e->Objects.equals(e.documentId()+":"+e.versionNumber(),value)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Select an available uploaded evidence version."));}
    private void column(String title,java.util.function.Function<InputRequest,String> value,double width){
        TableColumn<InputRequest,String> column=new TableColumn<>(title);column.setCellValueFactory(c->new SimpleStringProperty(value.apply(c.getValue())));column.setPrefWidth(width);table.getColumns().add(column);}
    private static void labelled(GridPane grid,int row,String title,javafx.scene.Node control){Label label=new Label(title);label.setLabelFor(control);grid.addRow(row,label,control);GridPane.setHgrow(control,Priority.ALWAYS);}
}

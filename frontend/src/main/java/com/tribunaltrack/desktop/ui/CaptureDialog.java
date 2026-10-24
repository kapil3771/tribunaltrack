package com.tribunaltrack.desktop.ui;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tribunaltrack.desktop.api.ApiException;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;

/** Typed capture shared by the case workflow. Failed saves retain entered values for correction. */
public final class CaptureDialog {
    public enum Kind { TEXT, AREA, DATE, INTEGER, MONEY, CHOICE }
    public record Choice(Object value, String label) {
        @Override public String toString() { return label; }
    }
    public record Field(String key, String label, Kind kind, boolean required, List<Choice> choices) {
        public static Field text(String key, String label, boolean required) {
            return new Field(key, label, Kind.TEXT, required, List.of());
        }
        public static Field area(String key, String label, boolean required) {
            return new Field(key, label, Kind.AREA, required, List.of());
        }
        public static Field date(String key, String label, boolean required) {
            return new Field(key, label, Kind.DATE, required, List.of());
        }
        public static Field integer(String key, String label, boolean required) {
            return new Field(key, label, Kind.INTEGER, required, List.of());
        }
        public static Field money(String key, String label, boolean required) {
            return new Field(key, label, Kind.MONEY, required, List.of());
        }
        public static Field choice(String key, String label, boolean required, List<Choice> choices) {
            return new Field(key, label, Kind.CHOICE, required, List.copyOf(choices));
        }
        public static Field flag(String key, String label) {
            return choice(key, label, false, List.of(new Choice(null, "Not recorded"),
                    new Choice(Boolean.TRUE, "Yes"), new Choice(Boolean.FALSE, "No")));
        }
    }

    @FunctionalInterface public interface Save { Object apply(Map<String, Object> values) throws Exception; }
    private static final ObjectMapper MAPPER = JsonMapper.builder().addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private final Dialog<Void> dialog = new Dialog<>();
    private final List<Field> fields;
    private final Map<String, Node> controls = new LinkedHashMap<>();
    private final Map<String, Object> initial;
    private final Label error = new Label();
    private final GridPane grid = new GridPane();

    public CaptureDialog(Window owner, String title, List<Field> fields, Map<String, Object> initial,
                         String hint) {
        this.fields = List.copyOf(fields);
        this.initial = new LinkedHashMap<>(initial);
        dialog.setTitle(title);
        if (owner != null) dialog.initOwner(owner);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Save");
        grid.setHgap(12); grid.setVgap(10); grid.setPadding(new Insets(16));
        int row = 0;
        for (Field field : fields) {
            Node control = control(field, initial.get(field.key()));
            control.setId(field.key());
            controls.put(field.key(), control);
            Label label = new Label(field.label() + (field.required() ? " *" : ""));
            label.setLabelFor(control);
            label.setWrapText(true); label.setMaxWidth(200);
            grid.addRow(row++, label, control);
        }
        Label help = new Label(hint);
        help.setWrapText(true); help.setMaxWidth(630); help.getStyleClass().add("module-hint");
        error.setWrapText(true); error.setMaxWidth(630);
        error.getStyleClass().addAll("status-label", "status-error");
        error.setVisible(false); error.setManaged(false);
        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true); scroll.setPrefViewportHeight(Math.min(500, 75 + fields.size() * 48));
        VBox content = new VBox(10, help, scroll, error); content.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(content); dialog.getDialogPane().setPrefWidth(720);
    }

    CaptureDialog useAwardTypeface() {
        AwardTypography.apply(dialog.getDialogPane());
        return this;
    }

    public void saveWith(Save save, Consumer<Object> onSaved, Consumer<Throwable> onUnauthorized) {
        Node ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        Node cancel = dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            Map<String, Object> values;
            try { values = values(); }
            catch (IllegalArgumentException ex) { showError(ex.getMessage()); return; }
            ok.setDisable(true); cancel.setDisable(true); grid.setDisable(true);
            dialog.setOnCloseRequest(close -> close.consume());
            error.setText("Saving…"); error.setVisible(true); error.setManaged(true);
            Task<Object> task = new Task<>() {
                @Override protected Object call() throws Exception { return save.apply(values); }
            };
            task.setOnSucceeded(done -> {
                dialog.setOnCloseRequest(null); dialog.close(); onSaved.accept(task.getValue());
            });
            task.setOnFailed(done -> {
                ok.setDisable(false); cancel.setDisable(false); grid.setDisable(false);
                dialog.setOnCloseRequest(null);
                Throwable cause = task.getException();
                if (cause instanceof ApiException api && api.isUnauthorized()) {
                    dialog.close(); onUnauthorized.accept(cause);
                } else showError(cause instanceof ApiException api ? api.userMessage()
                        : cause instanceof IllegalArgumentException ? cause.getMessage()
                        : "Could not save. Your entries are retained; please retry.");
            });
            Thread worker = new Thread(task, "tribunaltrack-capture-save");
            worker.setDaemon(true); worker.start();
        });
        dialog.showAndWait();
    }

    private Map<String, Object> values() {
        Map<String, Object> values = new LinkedHashMap<>(initial);
        for (Field field : fields) {
            Node node = controls.get(field.key());
            Object value;
            if (node instanceof DatePicker date) {
                try {
                    value = date.getEditor().getText().isBlank() ? null
                            : date.getConverter().fromString(date.getEditor().getText());
                } catch (RuntimeException ex) { throw new IllegalArgumentException(field.label() + ": enter a valid date."); }
            } else if (node instanceof ComboBox<?> combo) {
                Choice choice = (Choice) combo.getValue(); value = choice == null ? null : choice.value();
            } else value = parse(field, ((TextInputControl) node).getText());
            if (field.required() && value == null)
                throw new IllegalArgumentException(field.label() + " is required.");
            values.put(field.key(), value);
        }
        return values;
    }

    /** Tested independently of JavaFX: never turn invalid or negative amounts into zero. */
    static Object parse(Field field, String input) {
        String text = input == null ? "" : input.trim();
        if (text.isEmpty()) {
            if (field.required()) throw new IllegalArgumentException(field.label() + " is required.");
            return null;
        }
        try {
            if (field.kind() == Kind.INTEGER) {
                int n = Integer.parseInt(text);
                if (n < 0) throw new NumberFormatException();
                return n;
            }
            if (field.kind() == Kind.MONEY) {
                BigDecimal n = new BigDecimal(text);
                if (n.signum() < 0) throw new NumberFormatException();
                return n;
            }
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(field.label() + ": enter a non-negative "
                    + (field.kind() == Kind.INTEGER ? "whole number." : "amount."));
        }
        return text;
    }

    private Node control(Field field, Object value) {
        if (field.kind() == Kind.DATE) {
            DatePicker date = new DatePicker(value == null ? null : LocalDate.parse(value.toString()));
            date.setMaxWidth(Double.MAX_VALUE); return date;
        }
        if (field.kind() == Kind.CHOICE) {
            ComboBox<Choice> combo = new ComboBox<>(); combo.getItems().setAll(field.choices());
            if (!field.required() && field.choices().stream().noneMatch(c -> c.value() == null))
                combo.getItems().add(0, new Choice(null, "Not linked"));
            combo.setMaxWidth(Double.MAX_VALUE); combo.setPromptText("Select " + field.label().toLowerCase(Locale.ROOT));
            combo.getItems().stream().filter(c -> sameValue(c.value(), value)).findFirst()
                    .ifPresent(combo::setValue);
            return combo;
        }
        TextInputControl text = field.kind() == Kind.AREA ? new TextArea() : new TextField();
        if (text instanceof TextArea area) { area.setWrapText(true); area.setPrefRowCount(3); }
        text.setText(value == null ? "" : value.toString()); text.setPrefWidth(420); return text;
    }
    static boolean sameValue(Object first, Object second) {
        return Objects.equals(first, second) || first instanceof Number && second instanceof Number
                && first.toString().equals(second.toString());
    }
    private void showError(String message) {
        error.setText(message); error.setVisible(true); error.setManaged(true);
    }
    @SuppressWarnings("unchecked")
    public static Map<String, Object> snapshot(Object record) {
        return record == null ? new LinkedHashMap<>() : MAPPER.convertValue(record, LinkedHashMap.class);
    }
    public static <T> T convert(Map<String, Object> values, Class<T> type) {
        return MAPPER.convertValue(values, type);
    }
}

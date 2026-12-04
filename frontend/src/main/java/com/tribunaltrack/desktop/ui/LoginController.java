package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.activation.StakeholderActivationApi;
import com.tribunaltrack.desktop.api.activation.dto.ActivationResultRecord;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.auth.StakeholderPasswords;
import com.tribunaltrack.desktop.config.AppConfig;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.GridPane;

/**
 * Login screen controller. Performs authentication off the JavaFX Application Thread and
 * surfaces loading / error states without blocking the UI.
 */
public final class LoginController {

    private final Navigator navigator;
    private final AuthService authService;
    private final StakeholderActivationApi activationApi;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Button loginButton;
    @FXML private Button activateButton;
    @FXML private Hyperlink serverSettings;
    @FXML private ProgressIndicator progressIndicator;
    @FXML private Label errorLabel;

    public LoginController(Navigator navigator, AuthService authService,
                           StakeholderActivationApi activationApi) {
        this.navigator = navigator;
        this.authService = authService;
        this.activationApi = activationApi;
    }

    @FXML
    private void initialize() {
        clearError();
        usernameField.setOnAction(event -> passwordField.requestFocus());
        passwordField.setOnAction(event -> onLogin());
        usernameField.textProperty().addListener((obs, old, now) -> clearError());
        passwordField.textProperty().addListener((obs, old, now) -> clearError());
        Platform.runLater(usernameField::requestFocus);
    }

    @FXML
    private void onServerSettings() {
        TextInputDialog dialog = new TextInputDialog(navigator.serverAddress());
        dialog.initOwner(serverSettings.getScene().getWindow());
        dialog.setTitle("Server settings");
        dialog.setContentText("Server address");

        boolean editable = AppConfig.serverAddressOverride() == null;
        if (!editable) {
            dialog.setHeaderText("The launch configuration sets this address.");
            dialog.getEditor().setEditable(false);
        } else {
            dialog.setHeaderText("Enter the HTTPS address provided by your administrator.");
            dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
                try {
                    AppConfig.saveServerAddress(dialog.getEditor().getText());
                } catch (IllegalArgumentException | IllegalStateException e) {
                    dialog.setHeaderText(e.getMessage());
                    event.consume();
                }
            });
        }
        if (dialog.showAndWait().isPresent() && editable) {
            navigator.useServer(AppConfig.fromEnvironment());
        }
    }

    @FXML
    private void onLogin() {
        String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Enter both your username and password.");
            return;
        }

        clearError();
        setBusy(true);

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                authService.login(username, password);
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            passwordField.clear();
            navigator.showShell();
        });
        task.setOnFailed(event -> {
            setBusy(false);
            showError(messageFor(task.getException()));
        });

        Thread worker = new Thread(task, "tribunaltrack-login");
        worker.setDaemon(true);
        worker.start();
    }

    private String messageFor(Throwable throwable) {
        if (throwable instanceof ApiException api) {
            if (api.isUnauthorized()) {
                return "Invalid username or password.";
            }
            return api.userMessage();
        }
        return "Sign in failed. Please try again.";
    }

    @FXML
    private void onActivate() {
        Dialog<ActivationCredentials> dialog = new Dialog<>();
        dialog.setTitle("Activate stakeholder account");
        if (usernameField.getScene() != null) {
            dialog.initOwner(usernameField.getScene().getWindow());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField code = new TextField();
        code.setPromptText("One-time activation code issued by staff");
        PasswordField password = new PasswordField();
        password.setPromptText("10–128 characters; a passphrase is welcome");
        PasswordField confirm = new PasswordField();
        confirm.setPromptText("Repeat your password");
        Label error = new Label();
        error.getStyleClass().addAll("status-label", "status-error");
        error.setWrapText(true);
        error.setMaxWidth(420);
        error.setVisible(false);
        error.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.addRow(0, new javafx.scene.control.Label("Activation code"), code);
        grid.addRow(1, new javafx.scene.control.Label("Password"), password);
        grid.addRow(2, new javafx.scene.control.Label("Confirm password"), confirm);
        Label hint = new Label("Use 10–128 characters. Uppercase letters, numbers and symbols are optional.");
        hint.setWrapText(true);
        hint.setMaxWidth(420);
        grid.add(hint, 1, 3);
        grid.add(error, 1, 4);
        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(
                javafx.event.ActionEvent.ACTION, event -> {
                    String validation = validateActivation(code.getText(), password.getText(),
                            confirm.getText());
                    if (validation != null) {
                        error.setText(validation);
                        error.setVisible(true);
                        error.setManaged(true);
                        event.consume();
                    }
                });
        dialog.setResultConverter(button -> button != ButtonType.OK ? null
                : new ActivationCredentials(code.getText().trim(), password.getText()));

        ActivationCredentials credentials = dialog.showAndWait().orElse(null);
        if (credentials == null) {
            return;
        }
        setBusy(true);
        Task<ActivationResultRecord> task = new Task<>() {
            @Override
            protected ActivationResultRecord call() throws Exception {
                return activationApi.activate(credentials.code(), credentials.password());
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            usernameField.setText(task.getValue().username());
            passwordField.requestFocus();
            showNotice("Account activated. Sign in with username " + task.getValue().username() + ".");
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable cause = task.getException();
            showError(cause instanceof ApiException api ? validationMessageFor(api)
                    : "Activation failed. Check the code and try again.");
        });
        Thread worker = new Thread(task, "tribunaltrack-activation");
        worker.setDaemon(true);
        worker.start();
    }

    private static String validateActivation(String code, String password, String confirm) {
        if (code == null || code.isBlank()) {
            return "Enter the activation code issued by staff.";
        }
        String passwordError = StakeholderPasswords.validationMessage(password);
        if (passwordError != null) {
            return passwordError;
        }
        if (!password.equals(confirm)) {
            return "The passwords do not match.";
        }
        return null;
    }

    private static String validationMessageFor(ApiException api) {
        if (api.problem() == null || api.problem().errors().isEmpty()) {
            return api.userMessage();
        }
        return api.userMessage() + "\n" + String.join("\n", api.problem().errors().values());
    }

    private void setBusy(boolean busy) {
        loginButton.setDisable(busy);
        activateButton.setDisable(busy);
        serverSettings.setDisable(busy);
        loginButton.setText(busy ? "Signing in…" : "Sign in");
        progressIndicator.setVisible(busy);
        progressIndicator.setManaged(busy);
        usernameField.setDisable(busy);
        passwordField.setDisable(busy);
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.getStyleClass().setAll("status-label", "status-error");
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void showNotice(String message) {
        errorLabel.setText(message);
        errorLabel.getStyleClass().setAll("status-label", "status-info");
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private record ActivationCredentials(String code, String password) {
    }
}

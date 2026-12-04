package com.tribunaltrack.desktop;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.auth.AuthApi;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.activation.StakeholderActivationApi;
import com.tribunaltrack.desktop.api.documents.DocumentApi;
import com.tribunaltrack.desktop.api.forms.FormApi;
import com.tribunaltrack.desktop.api.forms.FormCopyApi;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.workflow.WorkflowApi;
import com.tribunaltrack.desktop.auth.AuthService;
import com.tribunaltrack.desktop.config.AppConfig;
import com.tribunaltrack.desktop.ui.ControllerFactory;
import com.tribunaltrack.desktop.ui.Navigator;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

/**
 * TribunalTrack desktop shell. Bootstraps configuration, the REST client and the
 * authentication service, then drives top-level navigation between the login screen and
 * the authenticated application shell.
 */
public final class TribunalTrackApp extends Application implements Navigator {

    private static final String LOGIN_VIEW = "/com/tribunaltrack/desktop/ui/login.fxml";
    private static final String SHELL_VIEW = "/com/tribunaltrack/desktop/ui/shell.fxml";
    private static final String STYLESHEET = "/com/tribunaltrack/desktop/css/app.css";

    private Stage stage;
    private Scene scene;
    private AppConfig config;
    private ControllerFactory controllerFactory;

    @Override
    public void start(Stage primaryStage) {
        this.scene = new Scene(new javafx.scene.layout.StackPane(), 1120, 760);
        URL stylesheet = TribunalTrackApp.class.getResource(STYLESHEET);
        if (stylesheet != null) {
            scene.getStylesheets().add(stylesheet.toExternalForm());
        }

        this.stage = primaryStage;
        stage.setTitle("TribunalTrack — MACT Case Management");
        stage.setMinWidth(960);
        stage.setMinHeight(640);
        stage.setScene(scene);

        useServer(AppConfig.fromEnvironment());
        stage.show();
    }

    @Override
    public String serverAddress() {
        return config.baseUrl();
    }

    @Override
    public void useServer(AppConfig config) {
        this.config = config;
        ApiClient apiClient = new ApiClient(config);
        AuthService authService = new AuthService(new AuthApi(apiClient));
        this.controllerFactory = new ControllerFactory(this, authService, new CaseApi(apiClient),
                new InvestigationApi(apiClient), new DocumentApi(apiClient), new FormApi(apiClient),
                new FormCopyApi(apiClient), new WorkflowApi(apiClient), new StakeholderActivationApi(apiClient));
        showLogin();
    }

    @Override
    public void showLogin() {
        setRoot(load(LOGIN_VIEW));
    }

    @Override
    public void showShell() {
        setRoot(load(SHELL_VIEW));
    }

    private void setRoot(Parent root) {
        scene.setRoot(root);
    }

    private Parent load(String fxml) {
        URL resource = Objects.requireNonNull(TribunalTrackApp.class.getResource(fxml),
                "Missing FXML resource: " + fxml);
        FXMLLoader loader = new FXMLLoader(resource);
        loader.setControllerFactory(controllerFactory::create);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load view " + fxml, e);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

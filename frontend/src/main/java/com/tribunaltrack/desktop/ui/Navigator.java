package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.config.AppConfig;

/** Lets controllers request top-level navigation without depending on the JavaFX Application. */
public interface Navigator {

    void showLogin();

    void showShell();

    String serverAddress();

    void useServer(AppConfig config);
}

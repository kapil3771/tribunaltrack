package com.tribunaltrack.desktop.ui;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;

/** Small helper that drives a loading / empty / error state pane inside a module view. */
final class LoadState {

    private final VBox pane;
    private final ProgressIndicator spinner;
    private final Label title;
    private final Label message;
    private final Button retry;

    LoadState(VBox pane, ProgressIndicator spinner, Label title, Label message, Button retry) {
        this.pane = pane;
        this.spinner = spinner;
        this.title = title;
        this.message = message;
        this.retry = retry;
    }

    void showLoading(String text) {
        visible(true);
        spinner.setVisible(true);
        spinner.setManaged(true);
        title.setText(text);
        setMessage(null);
        setRetry(false);
    }

    void showMessage(String heading, String body, boolean withRetry) {
        visible(true);
        spinner.setVisible(false);
        spinner.setManaged(false);
        title.setText(heading);
        setMessage(body);
        setRetry(withRetry);
    }

    void hide() {
        visible(false);
    }

    private void visible(boolean value) {
        pane.setVisible(value);
        pane.setManaged(value);
    }

    private void setMessage(String body) {
        boolean hasBody = body != null && !body.isBlank();
        message.setText(hasBody ? body : "");
        message.setVisible(hasBody);
        message.setManaged(hasBody);
    }

    private void setRetry(boolean value) {
        retry.setVisible(value);
        retry.setManaged(value);
    }
}

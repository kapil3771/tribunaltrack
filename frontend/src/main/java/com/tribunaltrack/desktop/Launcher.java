package com.tribunaltrack.desktop;

/**
 * Process entry point.
 *
 * <p>Deliberately does <em>not</em> extend {@link javafx.application.Application} so the
 * JavaFX toolkit can be bootstrapped from the classpath and from a jpackage-produced
 * native launcher without the "JavaFX runtime components are missing" error.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        TribunalTrackApp.main(args);
    }
}

package com.tribunaltrack.desktop.ui;

import javafx.scene.Node;
import javafx.scene.text.Font;

/** Bundled Devanagari face prevents host script-font fallback from corrupting award narratives. */
final class AwardTypography {
    static final String RESOURCE = "/fonts/NotoSansDevanagari-Regular.ttf";
    private AwardTypography() {}
    private static final class Loaded {
        static final String FAMILY = load();
        private static String load() {
            try (var input = AwardTypography.class.getResourceAsStream(RESOURCE)) {
                if (input == null) throw new IllegalStateException("The bundled award font is missing");
                var font = Font.loadFont(input, 13);
                if (font == null) throw new IllegalStateException("The bundled award font could not be loaded");
                return font.getFamily();
            } catch (java.io.IOException error) {
                throw new IllegalStateException("The bundled award font could not be read", error);
            }
        }
    }
    static void apply(Node node) {
        node.setStyle(node.getStyle() + "; -fx-font-family: \"" + Loaded.FAMILY + "\";");
    }
}

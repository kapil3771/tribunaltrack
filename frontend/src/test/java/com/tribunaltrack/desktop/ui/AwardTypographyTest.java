package com.tribunaltrack.desktop.ui;

import java.awt.Font;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AwardTypographyTest {
    @Test void packagedFontCoversDevanagariAndInrAmountsWithoutHostScriptFonts() throws Exception {
        try (var source = getClass().getResourceAsStream(AwardTypography.RESOURCE)) {
            assertNotNull(source);
            var font = Font.createFont(Font.TRUETYPE_FONT, source);
            assertEquals(-1, font.canDisplayUpTo("पुरावा आणि नुकसानभरपाई — ₹ 125000.25"));
        }
    }
}

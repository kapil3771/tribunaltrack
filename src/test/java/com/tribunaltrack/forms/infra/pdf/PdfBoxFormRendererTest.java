package com.tribunaltrack.forms.infra.pdf;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfBoxFormRendererTest {
    private final PdfBoxFormRenderer renderer=new PdfBoxFormRenderer();
    @Test void longLatinAndDevanagariContentIsPaginatedAndPreserved() throws Exception {
        String narrative="पुरावा आणि नुकसानभरपाई — café ₹ 125000.25";
        var lines=new ArrayList<String>();lines.add(narrative);
        for(int i=0;i<120;i++)lines.add("Recorded head "+i+" "+"The full reason and linked document version must remain in the output. ".repeat(6));
        lines.add("END-OF-SAVED-COMPUTATION-REVISION-7");
        try(var pdf=Loader.loadPDF(renderer.renderReport("Saved computation #77",lines))) {
            assertTrue(pdf.getNumberOfPages()>5);
            String text=new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("Saved computation #77"),text.substring(0,Math.min(text.length(),500)));
            assertTrue(text.contains(narrative),text.substring(0,Math.min(text.length(),500)));
            assertTrue(text.contains("Recorded head 119"));assertTrue(text.contains("END-OF-SAVED-COMPUTATION-REVISION-7"));
            assertFalse(text.contains("?"));
        }
    }
    @Test void unsupportedGlyphFailsExplicitlyInsteadOfReplacingText() {
        var error=assertThrows(ValidationException.class,()->renderer.renderReport("Report",List.of("Unsupported 🦉")));
        assertTrue(error.getMessage().contains("UTF-8 HTML"));
    }
}

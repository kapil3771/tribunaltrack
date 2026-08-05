package com.tribunaltrack.forms.infra.pdf;

import com.tribunaltrack.forms.app.port.FormPdfRenderer;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

@Component
public class PdfBoxFormRenderer implements FormPdfRenderer {
    @Override
    public byte[] render(FormSubmission submission, List<String> displayLines) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                content.setLeading(14);
                content.newLineAtOffset(50, 750);
                content.showText("TribunalTrack - Form " + submission.formNumber());
                content.newLine();
                content.showText("Case: " + submission.caseId() + "  Submitted: " + submission.submittedAt());
                for (String line : displayLines.stream().limit(45).toList()) {
                    content.newLine();
                    content.showText(sanitize(line));
                }
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to render form PDF", exception);
        }
    }

    private String sanitize(String value) {
        String ascii = value.replaceAll("[^\\x20-\\x7E]", "?");
        return ascii.length() <= 100 ? ascii : ascii.substring(0, 100);
    }
}

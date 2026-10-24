package com.tribunaltrack.forms.infra.pdf;

import com.tribunaltrack.forms.app.port.FormPdfRenderer;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import java.io.*;
import java.awt.Font;
import java.awt.font.*;
import java.awt.geom.*;
import java.text.AttributedString;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.pdmodel.documentinterchange.markedcontent.PDPropertyList;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import com.tribunaltrack.shared.exception.ValidationException;
import org.springframework.stereotype.Component;

@Component
public class PdfBoxFormRenderer implements FormPdfRenderer {
    @Override
    public byte[] render(FormSubmission submission, List<String> displayLines) {
        List<String> lines=new ArrayList<>();
        lines.add("Case: " + submission.caseId() + "  Submitted: " + submission.submittedAt());
        lines.addAll(displayLines);
        return renderReport("TribunalTrack - Form " + submission.formNumber(),lines);
    }

    /** All pages and text are retained. Bundled OFL fonts support Latin and Devanagari;
     * Java's TextLayout shapes the visible glyphs while Unicode text remains selectable/extractable. */
    public byte[] renderReport(String title,List<String> displayLines) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            List<Face> faces=new ArrayList<>();
            for (String name:List.of("NotoSans-Regular.ttf","NotoSansDevanagari-Regular.ttf")) {
                byte[] bytes;
                try (var input=getClass().getResourceAsStream("/fonts/"+name)) {
                    if(input==null) throw new IOException("Report font is missing: "+name);
                    bytes=input.readAllBytes();
                }
                faces.add(new Face(Font.createFont(Font.TRUETYPE_FONT,new ByteArrayInputStream(bytes)).deriveFont(10f),
                        PDType0Font.load(document,new ByteArrayInputStream(bytes))));
            }
            document.getDocumentInformation().setTitle(title);
            List<String> lines=new ArrayList<>(); lines.add(title); lines.add(""); lines.addAll(displayLines);
            PDPageContentStream content=null;
            float y=0;
            try {
                for (String value:lines) for (String paragraph:Objects.toString(value,"").split("\\R",-1)) {
                    String text=paragraph.replace("\t","    ");
                    if(text.isEmpty()) {
                        if(content==null || y<55) { if(content!=null) content.close(); var page=new PDPage();document.addPage(page);content=new PDPageContentStream(document,page);y=750; }
                        y-=15; continue;
                    }
                    AttributedString attributed=new AttributedString(text);
                    for(int offset=0;offset<text.length();) {
                        int cp=text.codePointAt(offset),end=offset+Character.charCount(cp);
                        attributed.addAttribute(TextAttribute.FONT,face(faces,cp).awt(),offset,end);offset=end;
                    }
                    var measurer=new LineBreakMeasurer(attributed.getIterator(),new FontRenderContext(null,true,true));
                    while(measurer.getPosition()<text.length()) {
                        int start=measurer.getPosition(); TextLayout layout=measurer.nextLayout(510);
                        int end=measurer.getPosition();
                        if(content==null || y-layout.getDescent()<55) {
                            if(content!=null) content.close();var page=new PDPage();document.addPage(page);content=new PDPageContentStream(document,page);y=750;
                        }
                        var properties=new COSDictionary();
                        properties.setString(COSName.ACTUAL_TEXT,text.substring(start,end));
                        content.beginMarkedContent(COSName.getPDFName("Span"),PDPropertyList.create(properties));
                        drawOutline(content,layout.getOutline(null).getPathIterator(null),50,y);
                        // Invisible Unicode text accompanies the shaped outlines, without replacing unsupported characters.
                        content.beginText();content.setRenderingMode(RenderingMode.NEITHER);content.newLineAtOffset(50,y);
                        for(int offset=start;offset<end;) {
                            Face face=face(faces,text.codePointAt(offset));int runEnd=offset;
                            while(runEnd<end && face(faces,text.codePointAt(runEnd))==face)runEnd+=Character.charCount(text.codePointAt(runEnd));
                            content.setFont(face.pdf(),10);content.showText(text.substring(offset,runEnd));offset=runEnd;
                        }
                        content.endText();content.setRenderingMode(RenderingMode.FILL);content.endMarkedContent();
                        y-=Math.max(15,layout.getAscent()+layout.getDescent()+3);
                    }
                }
            } finally { if(content!=null) content.close(); }
            document.save(output);
            return output.toByteArray();
        } catch (IOException | java.awt.FontFormatException exception) {
            throw new IllegalStateException("Unable to render form PDF", exception);
        }
    }
    private record Face(Font awt,PDType0Font pdf) {}
    private static Face face(List<Face> faces,int cp) {
        return faces.stream().filter(f -> f.awt().canDisplay(cp)).findFirst().orElseThrow(() ->
                new ValidationException("PDF font does not support Unicode U+"+Integer.toHexString(cp).toUpperCase(Locale.ROOT)
                        +"; download the complete UTF-8 HTML report instead"));
    }
    private static void drawOutline(PDPageContentStream c,PathIterator path,float x,float y) throws IOException {
        double[] p=new double[6];double lastX=0,lastY=0;
        while(!path.isDone()) {
            switch(path.currentSegment(p)) {
                case PathIterator.SEG_MOVETO -> { c.moveTo(x+(float)p[0],y-(float)p[1]);lastX=p[0];lastY=p[1]; }
                case PathIterator.SEG_LINETO -> { c.lineTo(x+(float)p[0],y-(float)p[1]);lastX=p[0];lastY=p[1]; }
                case PathIterator.SEG_QUADTO -> {
                    c.curveTo(x+(float)(lastX+2*(p[0]-lastX)/3),y-(float)(lastY+2*(p[1]-lastY)/3),
                            x+(float)(p[2]+2*(p[0]-p[2])/3),y-(float)(p[3]+2*(p[1]-p[3])/3),x+(float)p[2],y-(float)p[3]);lastX=p[2];lastY=p[3];
                }
                case PathIterator.SEG_CUBICTO -> { c.curveTo(x+(float)p[0],y-(float)p[1],x+(float)p[2],y-(float)p[3],x+(float)p[4],y-(float)p[5]);lastX=p[4];lastY=p[5]; }
                case PathIterator.SEG_CLOSE -> c.closePath();
                default -> throw new IllegalStateException("Unsupported font outline");
            }
            path.next();
        }
        c.fill();
    }
}

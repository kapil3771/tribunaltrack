package com.tribunaltrack.forms.app.port;

import com.tribunaltrack.forms.domain.model.FormSubmission;
import java.util.List;

public interface FormPdfRenderer {
    byte[] render(FormSubmission submission, List<String> displayLines);
}

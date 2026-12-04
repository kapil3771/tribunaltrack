package com.tribunaltrack.desktop.api.forms;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.forms.dto.FormRecord;
import com.tribunaltrack.desktop.api.forms.dto.SubmitFormRequest;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Bindings for the statutory-forms endpoints. Submission payloads are free-form JSON objects
 * validated by the backend (see {@code docs/FRONTEND_INTEGRATION_GUIDE.md}); the client must
 * not assume a fixed field schema. The rendered PDF is fetched as raw bytes.
 */
public final class FormApi {

    private static final String CASES = "/api/v1/cases";
    private static final String FORMS = "/api/v1/forms";

    private final ApiClient client;

    public FormApi(ApiClient client) {
        this.client = client;
    }

    public List<FormRecord> listForms(long caseId, String accessToken) throws ApiException {
        FormRecord[] result = client.getJson(
                CASES + "/" + caseId + "/forms", FormRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    public FormRecord getForm(long submissionId, String accessToken) throws ApiException {
        return client.getJson(FORMS + "/" + submissionId, FormRecord.class, accessToken);
    }

    public com.tribunaltrack.desktop.api.forms.dto.FormCaptureContext captureContext(long caseId, String token)
            throws ApiException {
        return client.getJson(CASES + "/" + caseId + "/forms/capture-context",
                com.tribunaltrack.desktop.api.forms.dto.FormCaptureContext.class, token);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> content(long submissionId, String token) throws ApiException {
        return client.getJson(FORMS + "/" + submissionId + "/content", Map.class, token);
    }

    /**
     * Submits a statutory form. {@code payload} is the free-form body the backend validates;
     * {@code insurancePolicyId} is only relevant for Form XI.
     */
    public FormRecord submit(long caseId, String formNumber, Map<String, Object> payload,
                             Long insurancePolicyId, String accessToken) throws ApiException {
        SubmitFormRequest request = new SubmitFormRequest(payload, insurancePolicyId);
        return client.postJson(CASES + "/" + caseId + "/forms/" + formNumber, request,
                FormRecord.class, accessToken);
    }

    /** Downloads the rendered PDF for a submission (requires {@code FORM_PDF_READ}). */
    public DownloadedFile getPdf(long submissionId, String accessToken) throws ApiException {
        return client.getBinary(FORMS + "/" + submissionId + "/pdf", accessToken);
    }
}

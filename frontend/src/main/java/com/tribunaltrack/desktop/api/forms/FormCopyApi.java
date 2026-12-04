package com.tribunaltrack.desktop.api.forms;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.forms.dto.CopyRecord;
import com.tribunaltrack.desktop.api.forms.dto.CreateCopyRequest;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Bindings for the statutory form copy endpoints. Routing requires {@code FORM_COPY_MANAGE};
 * reading requires {@code FORM_COPY_READ}. The backend scopes reads to the case (for case readers)
 * or to the named recipient — a copy never grants access to an unrelated case.
 */
public final class FormCopyApi {

    private static final String FORMS = "/api/v1/forms";
    private static final String COPIES = "/api/v1/copies";

    private final ApiClient client;

    public FormCopyApi(ApiClient client) {
        this.client = client;
    }

    /** Copies recorded against a submission (case readers see all; a recipient sees only their own). */
    public List<CopyRecord> listForSubmission(long submissionId, String accessToken) throws ApiException {
        CopyRecord[] result = client.getJson(FORMS + "/" + submissionId + "/copies", CopyRecord[].class,
                accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    /** Copies addressed to the authenticated recipient, across all cases. */
    public List<CopyRecord> listMine(String accessToken) throws ApiException {
        CopyRecord[] result = client.getJson(COPIES + "/me", CopyRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    public CopyRecord route(long submissionId, CreateCopyRequest request, String accessToken)
            throws ApiException {
        return client.postJson(FORMS + "/" + submissionId + "/copies", request, CopyRecord.class,
                accessToken);
    }

    public CopyRecord acknowledge(long copyId, String accessToken) throws ApiException {
        return client.patchJson(COPIES + "/" + copyId + "/acknowledge", Map.of(), CopyRecord.class,
                accessToken);
    }

    /**
     * Downloads the rendered form behind one copy. Authorized by the copy itself for its named
     * recipient; it does not require or grant general form-read or case access.
     */
    public DownloadedFile getPdf(long copyId, String accessToken) throws ApiException {
        return client.getBinary(COPIES + "/" + copyId + "/pdf", accessToken);
    }
}

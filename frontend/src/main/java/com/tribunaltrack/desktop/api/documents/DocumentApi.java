package com.tribunaltrack.desktop.api.documents;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.documents.dto.DocumentRecord;
import com.tribunaltrack.desktop.api.documents.dto.DocumentVersionRecord;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bindings for the document endpoints. Upload is multipart/form-data; download returns raw
 * bytes. Visibility uses the existing recipient/policy-scoped authorization.
 */
public final class DocumentApi {

    private static final String CASES = "/api/v1/cases";
    private static final String DOCUMENTS = "/api/v1/documents";

    private final ApiClient client;

    public DocumentApi(ApiClient client) {
        this.client = client;
    }

    public List<DocumentRecord> listDocuments(long caseId, String accessToken) throws ApiException {
        DocumentRecord[] result = client.getJson(
                CASES + "/" + caseId + "/documents", DocumentRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    public List<DocumentVersionRecord> listVersions(long documentId, String accessToken) throws ApiException {
        DocumentVersionRecord[] result = client.getJson(
                DOCUMENTS + "/" + documentId + "/versions", DocumentVersionRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    public DocumentRecord changeVisibility(long documentId, String visibility, Long policyId, String token)
            throws ApiException {
        Map<String,Object> request = new LinkedHashMap<>();
        request.put("visibility", visibility); request.put("insurancePolicyId", policyId);
        return client.patchJson(DOCUMENTS + "/" + documentId + "/visibility", request, DocumentRecord.class, token);
    }

    public com.tribunaltrack.desktop.api.cases.CaseApi cases() {
        return new com.tribunaltrack.desktop.api.cases.CaseApi(client);
    }

    /** Uploads a new document (version 1) to a case. */
    public DocumentVersionRecord upload(long caseId, String category, String title,
                                        String filename, String mimeType, byte[] content,
                                        String accessToken) throws ApiException {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("category", category);
        fields.put("title", title);
        return client.postMultipart(CASES + "/" + caseId + "/documents", fields, "file",
                filename, mimeType, content, DocumentVersionRecord.class, accessToken);
    }

    /** Uploads a new version of an existing document. */
    public DocumentVersionRecord uploadVersion(long documentId, String filename, String mimeType,
                                               byte[] content, String accessToken) throws ApiException {
        return client.postMultipart(DOCUMENTS + "/" + documentId + "/versions", Map.of(), "file",
                filename, mimeType, content, DocumentVersionRecord.class, accessToken);
    }

    public DownloadedFile download(long documentId, int versionNumber, String accessToken) throws ApiException {
        return client.getBinary(
                DOCUMENTS + "/" + documentId + "/versions/" + versionNumber + "/download", accessToken);
    }
}

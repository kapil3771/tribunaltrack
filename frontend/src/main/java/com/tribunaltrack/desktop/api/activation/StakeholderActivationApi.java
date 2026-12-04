package com.tribunaltrack.desktop.api.activation;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.activation.dto.ActivationIssuedRecord;
import com.tribunaltrack.desktop.api.activation.dto.ActivationResultRecord;

import java.util.Map;

/**
 * Staff-issued stakeholder activation. Issuing requires {@code PARTICIPANT_ASSIGN} and case
 * record scope; activation itself is the public exchange of a single-use code for credentials.
 */
public final class StakeholderActivationApi {

    private static final String ACTIVATIONS = "/api/v1/stakeholder-activations";

    private final ApiClient client;

    public StakeholderActivationApi(ApiClient client) {
        this.client = client;
    }

    public ActivationIssuedRecord initiate(long caseId, long personId, String username,
                                           String accessToken) throws ApiException {
        return client.postJson("/api/v1/cases/" + caseId + "/stakeholder-activations",
                Map.of("personId", personId, "username", username),
                ActivationIssuedRecord.class, accessToken);
    }

    /** Public: the activation code is the credential and the request carries no bearer token. */
    public ActivationResultRecord activate(String code, String password) throws ApiException {
        return client.postJson(ACTIVATIONS + "/activate",
                Map.of("code", code, "password", password),
                ActivationResultRecord.class, null, ApiClient.SERVER_START_TIMEOUT);
    }
}

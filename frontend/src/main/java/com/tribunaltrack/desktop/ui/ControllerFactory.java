package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.activation.StakeholderActivationApi;
import com.tribunaltrack.desktop.api.documents.DocumentApi;
import com.tribunaltrack.desktop.api.forms.FormApi;
import com.tribunaltrack.desktop.api.forms.FormCopyApi;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.workflow.WorkflowApi;
import com.tribunaltrack.desktop.auth.AuthService;

/** Wires FXML controllers with their collaborators. */
public final class ControllerFactory {

    private final Navigator navigator;
    private final AuthService authService;
    private final CaseApi caseApi;
    private final InvestigationApi investigationApi;
    private final DocumentApi documentApi;
    private final FormApi formApi;
    private final FormCopyApi formCopyApi;
    private final WorkflowApi workflowApi;
    private final StakeholderActivationApi activationApi;

    public ControllerFactory(Navigator navigator, AuthService authService, CaseApi caseApi,
                             InvestigationApi investigationApi, DocumentApi documentApi, FormApi formApi,
                             FormCopyApi formCopyApi, WorkflowApi workflowApi,
                             StakeholderActivationApi activationApi) {
        this.navigator = navigator;
        this.authService = authService;
        this.caseApi = caseApi;
        this.investigationApi = investigationApi;
        this.documentApi = documentApi;
        this.formApi = formApi;
        this.formCopyApi = formCopyApi;
        this.workflowApi = workflowApi;
        this.activationApi = activationApi;
    }

    public Object create(Class<?> type) {
        if (type == LoginController.class) {
            return new LoginController(navigator, authService, activationApi);
        }
        if (type == ShellController.class) {
            return new ShellController(navigator, authService, caseApi, investigationApi, documentApi, formApi,
                    formCopyApi, workflowApi, activationApi);
        }
        throw new IllegalArgumentException("No controller registered for " + type.getName());
    }
}

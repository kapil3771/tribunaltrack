package com.tribunaltrack.desktop.ui;

/** Lets the case screens request navigation within the shell without coupling to it. */
public interface CaseNavigation {

    void openCase(long caseId);

    void backToCaseRegistry();

    /** Compatible drill-down entry point; the shell also handles recipient/admin destinations. */
    default void openLink(com.tribunaltrack.desktop.api.workbench.WorkbenchApi.Link link) {
        if (link != null && link.caseId() != null) openCase(link.caseId());
    }
}

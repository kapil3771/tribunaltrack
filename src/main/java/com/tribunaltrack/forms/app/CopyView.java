package com.tribunaltrack.forms.app;

import com.tribunaltrack.forms.domain.model.FormCopy;

/**
 * A copy plus the display metadata needed by a recipient inbox (form number, case reference,
 * submitter). All enrichment is derived from the copy's own submission/case — it never widens the
 * copy's authorization scope.
 */
public record CopyView(
        FormCopy copy,
        String formNumber,
        String caseReference,
        Long submittedBy) {
}

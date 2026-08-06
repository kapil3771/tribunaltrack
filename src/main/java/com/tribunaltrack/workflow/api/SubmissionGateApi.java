package com.tribunaltrack.workflow.api;
import com.tribunaltrack.forms.domain.vo.FormNumber;
public interface SubmissionGateApi { void validate(Long caseId, FormNumber formNumber); }

package com.tribunaltrack.forms.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.*;
import com.tribunaltrack.caseregistry.domain.vo.*;
import com.tribunaltrack.documents.app.DocumentRetrievalService;
import com.tribunaltrack.documents.domain.repository.DocumentVersionRepository;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.*;
import com.tribunaltrack.support.TestPrincipals;
import com.tribunaltrack.workflow.api.SubmissionGateApi;
import java.time.LocalDate;
import org.junit.jupiter.api.*;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Read previews reuse the real role/gate contracts and never validate payloads or save records. */
class FormPrerequisitePreviewTest {
    private final CaseAccessService access=mock(CaseAccessService.class);
    private final FormSubmissionRepository submissions=mock(FormSubmissionRepository.class);
    private final FormValidationService validation=mock(FormValidationService.class);
    private final FormProjectionService projection=mock(FormProjectionService.class);
    private final ApplicationEventPublisher events=mock(ApplicationEventPublisher.class);
    private final SubmissionGateApi gates=mock(SubmissionGateApi.class);
    private final FormSubmissionService forms=new FormSubmissionService(access,submissions,validation,projection,JsonMapper.builder().build(),events,gates,new FormSubmitterPolicy());
    private final DocumentRetrievalService documents=mock(DocumentRetrievalService.class);
    private final FormCaptureService capture=new FormCaptureService(access,mock(PersonRepository.class),mock(CaseStakeholderRepository.class),mock(VehicleRepository.class),
            mock(InsurancePolicyRepository.class),documents,submissions,mock(DocumentVersionRepository.class));
    @BeforeEach void fixture(){TestPrincipals.authenticateAs(9L,"io","IO","FORM_SUBMIT");}
    @AfterEach void clear(){TestPrincipals.clear();}
    @Test void availablePreviewDoesNotLockValidatePayloadProjectOrWrite() {
        forms.validateSubmissionPrerequisites(1L,FormNumber.I,null);
        verify(access).requireCase(1L);verify(gates).validate(1L,FormNumber.I);
        verify(access,never()).lockCaseForSubmission(anyLong());verify(submissions,never()).save(any());
        verifyNoInteractions(validation,projection,events);
    }
    @Test void immutableSubmittedFormRemainsLockedInPreview() {
        when(submissions.existsByCaseIdAndFormNumber(1L,FormNumber.I)).thenReturn(true);
        assertThrows(FormLockedException.class,()->forms.validateSubmissionPrerequisites(1L,FormNumber.I,null));verifyNoInteractions(gates);
    }
    @Test void adminCannotPreviewStatutorySubmissionAsPermitted() {
        TestPrincipals.authenticateAs(9L,"admin","ADMIN","FORM_SUBMIT");
        assertThrows(AuthorizationException.class,()->forms.validateSubmissionPrerequisites(1L,FormNumber.I,null));verifyNoInteractions(gates);
    }
    @Test void guidedPreviewSharesStageAndDriverBeforeOwnerRulesWithoutDocumentPayloadReads() {
        var entity=Case.rehydrate(1L,FirIdentifier.of("Synthetic",null,"Synthetic",null),LocalDate.of(2026,10,22),null,"Synthetic",NatureOfAccident.INJURY,CaseStatus.RIGHTS_DELIVERED,"io");
        when(access.requireCaseRead(1L)).thenReturn(entity);
        assertThrows(WorkflowGateException.class,()->capture.validateWorkflowPrerequisites(1L,FormNumber.IV));
        when(submissions.existsByCaseIdAndFormNumber(1L,FormNumber.III)).thenReturn(true);
        assertDoesNotThrow(()->capture.validateWorkflowPrerequisites(1L,FormNumber.IV));
        assertThrows(WorkflowGateException.class,()->capture.validateWorkflowPrerequisites(1L,FormNumber.VII));
        verifyNoInteractions(documents);verify(submissions,never()).save(any());
    }
}

package com.tribunaltrack.documents.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.documents.app.port.*;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.documents.domain.model.*;
import com.tribunaltrack.documents.domain.repository.*;
import com.tribunaltrack.documents.domain.vo.*;
import com.tribunaltrack.shared.exception.*;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class DocumentUploadServiceTest {
 private CaseRepository cases; private DocumentDescriptorRepository documents; private DocumentVersionRepository versions;
 private ObjectStorage storage; private MalwareScanner scanner; private ContentInspector inspector; private ApplicationEventPublisher events;
 private DocumentUploadService service; private final byte[] pdf={0x25,0x50,0x44,0x46,1};
 @BeforeEach void setUp(){
  cases=mock(CaseRepository.class);documents=mock(DocumentDescriptorRepository.class);versions=mock(DocumentVersionRepository.class);
  storage=mock(ObjectStorage.class);scanner=mock(MalwareScanner.class);inspector=mock(ContentInspector.class);events=mock(ApplicationEventPublisher.class);
  service=new DocumentUploadService(cases,documents,versions,storage,scanner,inspector,new IntegrityService(),events);
  when(cases.findById(10L)).thenReturn(Optional.of(mock(Case.class)));when(inspector.detectMimeType(any())).thenReturn("application/pdf");when(scanner.isClean(any())).thenReturn(true);
  when(documents.save(any())).thenAnswer(inv->{DocumentDescriptor d=inv.getArgument(0);return d.id()==null?new DocumentDescriptor(20L,d.caseId(),d.category(),d.title(),d.uploadedBy(),d.status(),d.latestVersionNumber(),d.createdAt()):d;});
  when(versions.save(any())).thenAnswer(inv->{DocumentVersion v=inv.getArgument(0);return new DocumentVersion(30L,v.documentId(),v.versionNumber(),v.originalFilename(),v.mimeType(),v.sizeBytes(),v.storageKey(),v.contentHash(),v.uploadedBy(),v.uploadedAt());});
 }
 @Test void uploadsValidatedFirstVersion(){var result=service.upload(10L,DocumentCategory.FIR_COPY,"FIR","fir.pdf","application/pdf",pdf,5L);assertEquals(1,result.versionNumber());assertEquals(20L,result.documentId());verify(storage).put(any(),eq(pdf));verify(events).publishEvent(any(DocumentUploadedEvent.class));}
 @Test void rejectsDeclaredMimeMismatchBeforeStorage(){assertThrows(ValidationException.class,()->service.upload(10L,DocumentCategory.FIR_COPY,"FIR","fir.pdf","image/png",pdf,5L));verifyNoInteractions(storage);}
 @Test void rejectsMalwareBeforeStorage(){when(scanner.isClean(any())).thenReturn(false);assertThrows(IntegrityException.class,()->service.upload(10L,DocumentCategory.FIR_COPY,"FIR","fir.pdf","application/pdf",pdf,5L));verifyNoInteractions(storage);}
}

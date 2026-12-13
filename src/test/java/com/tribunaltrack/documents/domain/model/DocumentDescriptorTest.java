package com.tribunaltrack.documents.domain.model;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.documents.domain.vo.*;
import com.tribunaltrack.shared.exception.DomainException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class DocumentDescriptorTest {
 @Test void advancesVersionsSequentially(){var d=new DocumentDescriptor(1L,2L,DocumentCategory.FIR_COPY,"FIR",3L,DocumentStatus.AVAILABLE,0,Instant.now(),DocumentVisibility.OWNER_OVERSIGHT_ONLY,null);assertEquals(1,d.advanceTo(1).latestVersionNumber());}
 @Test void archivedDocumentRejectsVersions(){var d=new DocumentDescriptor(1L,2L,DocumentCategory.FIR_COPY,"FIR",3L,DocumentStatus.AVAILABLE,1,Instant.now(),DocumentVisibility.OWNER_OVERSIGHT_ONLY,null).archive();assertThrows(DomainException.class,()->d.advanceTo(2));}
 @Test void rejectsSkippedVersion(){var d=new DocumentDescriptor(1L,2L,DocumentCategory.FIR_COPY,"FIR",3L,DocumentStatus.AVAILABLE,1,Instant.now(),DocumentVisibility.OWNER_OVERSIGHT_ONLY,null);assertThrows(DomainException.class,()->d.advanceTo(3));}
}

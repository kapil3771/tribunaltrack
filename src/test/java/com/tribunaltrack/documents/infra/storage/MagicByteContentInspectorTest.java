package com.tribunaltrack.documents.infra.storage;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class MagicByteContentInspectorTest {
 private final MagicByteContentInspector inspector=new MagicByteContentInspector();
 @Test void detectsPdf(){assertEquals("application/pdf",inspector.detectMimeType(new byte[]{0x25,0x50,0x44,0x46,1}));}
 @Test void rejectsUnknownBytes(){assertThrows(ValidationException.class,()->inspector.detectMimeType(new byte[]{1,2,3}));}
}

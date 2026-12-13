package com.tribunaltrack.documents.app;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.documents.domain.vo.ContentHash;
import com.tribunaltrack.shared.exception.IntegrityException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class IntegrityServiceTest {
 private final IntegrityService service=new IntegrityService();
 @Test void createsDeterministicSha256(){assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",service.hash("abc".getBytes(StandardCharsets.UTF_8)).value());}
 @Test void blocksMismatchedContent(){ContentHash hash=service.hash("a".getBytes());assertThrows(IntegrityException.class,()->service.verify("b".getBytes(),hash));}
}

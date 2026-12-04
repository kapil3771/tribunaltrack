package com.tribunaltrack.documents.app;

import com.tribunaltrack.documents.domain.vo.ContentHash;
import com.tribunaltrack.shared.exception.IntegrityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
public class IntegrityService {
    public ContentHash hash(byte[] content) {
        try { return new ContentHash(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content))); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException("SHA-256 is unavailable", exception); }
    }
    public void verify(byte[] content, ContentHash expected) {
        if (!MessageDigest.isEqual(hash(content).value().getBytes(), expected.value().getBytes()))
            throw new IntegrityException("Stored document content failed SHA-256 verification");
    }
}

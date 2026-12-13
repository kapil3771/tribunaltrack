package com.tribunaltrack.documents.infra.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tribunaltrack.documents.app.IntegrityService;
import com.tribunaltrack.documents.domain.vo.ContentHash;
import com.tribunaltrack.documents.domain.vo.StorageKey;
import com.tribunaltrack.shared.exception.ValidationException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * P0 durable-storage adapter: bytes must survive adapter reconstruction (a
 * stand-in for an application restart), preserve SHA-256 integrity, surface
 * missing objects as errors, and reject any key that could escape the root.
 */
class FilesystemObjectStorageTest {

    private final IntegrityService integrity = new IntegrityService();
    private final byte[] content = {0x25, 0x50, 0x44, 0x46, 0x2D, 1, 2, 3};
    private final StorageKey key = new StorageKey("cases/10/documents/20/versions/1/abc");

    @Test
    void persistsBytesAcrossAdapterReconstruction(@TempDir Path root) {
        new FilesystemObjectStorage(root).put(key, content);

        // A second adapter over the same root stands in for a restart: the only
        // surviving state is what reached the filesystem.
        byte[] reloaded = new FilesystemObjectStorage(root).get(key);
        assertArrayEquals(content, reloaded);
    }

    @Test
    void preservesSha256IntegrityAcrossReconstruction(@TempDir Path root) {
        ContentHash expected = integrity.hash(content);
        new FilesystemObjectStorage(root).put(key, content);

        byte[] reloaded = new FilesystemObjectStorage(root).get(key);
        assertDoesNotThrow(() -> integrity.verify(reloaded, expected));
    }

    @Test
    void roundTripsEmptyAndLargePayloads(@TempDir Path root) throws IOException {
        FilesystemObjectStorage storage = new FilesystemObjectStorage(root);
        StorageKey empty = new StorageKey("cases/1/documents/1/versions/1/empty");
        storage.put(empty, new byte[0]);
        assertArrayEquals(new byte[0], new FilesystemObjectStorage(root).get(empty));

        byte[] large = new byte[512 * 1024];
        for (int i = 0; i < large.length; i++) {
            large[i] = (byte) (i * 31);
        }
        StorageKey bigKey = new StorageKey("cases/1/documents/1/versions/1/big");
        storage.put(bigKey, large);
        assertArrayEquals(large, new FilesystemObjectStorage(root).get(bigKey));
    }

    @Test
    void missingObjectThrowsInsteadOfReturningEmptyContent(@TempDir Path root) {
        FilesystemObjectStorage storage = new FilesystemObjectStorage(root);
        IllegalStateException error =
                assertThrows(IllegalStateException.class, () -> storage.get(key));
        assertTrue(error.getMessage().contains("not found"), error.getMessage());
    }

    @Test
    void rejectsTraversalAndAbsoluteKeysOnPut(@TempDir Path root) {
        FilesystemObjectStorage storage = new FilesystemObjectStorage(root);
        assertThrows(ValidationException.class,
                () -> storage.put(new StorageKey("a/../../escape"), content));
        assertThrows(ValidationException.class,
                () -> storage.put(new StorageKey("/etc/passwd"), content));
        assertThrows(ValidationException.class, () -> storage.put(new StorageKey(".."), content));
        // Nothing may land outside the configured root.
        assertFalse(Files.exists(root.getParent().resolve("escape")));
    }

    @Test
    void rejectsTraversalAndAbsoluteKeysOnGet(@TempDir Path root) {
        FilesystemObjectStorage storage = new FilesystemObjectStorage(root);
        assertThrows(ValidationException.class, () -> storage.get(new StorageKey("a/../../escape")));
        assertThrows(ValidationException.class, () -> storage.get(new StorageKey("/etc/passwd")));
    }

    @Test
    void rejectsNullAndBlankKeysNullSafely(@TempDir Path root) {
        FilesystemObjectStorage storage = new FilesystemObjectStorage(root);
        assertThrows(ValidationException.class, () -> storage.put(null, content));
        assertThrows(ValidationException.class, () -> storage.get(null));
    }

    @Test
    void resolveWithinRootRejectsEscapesAndAcceptsNestedKeys(@TempDir Path root) {
        assertThrows(ValidationException.class, () -> FilesystemObjectStorage.resolveWithinRoot(root, ""));
        assertThrows(ValidationException.class, () -> FilesystemObjectStorage.resolveWithinRoot(root, " "));
        assertThrows(ValidationException.class, () -> FilesystemObjectStorage.resolveWithinRoot(root, "/abs"));
        assertThrows(ValidationException.class, () -> FilesystemObjectStorage.resolveWithinRoot(root, "a/../../b"));
        assertThrows(ValidationException.class, () -> FilesystemObjectStorage.resolveWithinRoot(root, ".."));

        Path nested = FilesystemObjectStorage.resolveWithinRoot(root, "cases/1/documents/2");
        assertTrue(nested.startsWith(root));
        assertEquals(root.resolve("cases/1/documents/2"), nested);
    }
}

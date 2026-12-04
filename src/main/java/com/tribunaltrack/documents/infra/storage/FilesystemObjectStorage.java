package com.tribunaltrack.documents.infra.storage;

import com.tribunaltrack.documents.app.port.ObjectStorage;
import com.tribunaltrack.documents.domain.vo.StorageKey;
import com.tribunaltrack.shared.exception.ValidationException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Durable {@link ObjectStorage} adapter (P0): object bytes are written beneath a
 * configured root directory and therefore survive application restarts. The root
 * must be a persistent, backed-up location.
 *
 * <p>Every key is re-validated here (defence in depth on top of
 * {@link StorageKey}): the resolved, normalised path must stay inside the root,
 * so a key can never read or write outside it. File-system failures and missing
 * objects surface as unchecked exceptions, which the document services already
 * map to the existing {@code IntegrityException} (HTTP 502) convention rather
 * than ever returning empty or corrupt content.
 */
public class FilesystemObjectStorage implements ObjectStorage {

    private final Path root;

    public FilesystemObjectStorage(Path root) {
        if (root == null) {
            throw new ValidationException("Document storage root is required");
        }
        this.root = root.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Document storage root could not be created: " + this.root, exception);
        }
    }

    @Override
    public void put(StorageKey key, byte[] content) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            throw new IllegalStateException("Object storage write failed: " + key.value(), exception);
        }
    }

    @Override
    public byte[] get(StorageKey key) {
        Path target = resolve(key);
        try {
            return Files.readAllBytes(target);
        } catch (NoSuchFileException exception) {
            throw new IllegalStateException("Object not found: " + key.value(), exception);
        } catch (IOException exception) {
            throw new IllegalStateException("Object storage read failed: " + key.value(), exception);
        }
    }

    private Path resolve(StorageKey key) {
        if (key == null) {
            throw new ValidationException("Invalid object storage key");
        }
        return resolveWithinRoot(root, key.value());
    }

    /** Resolves {@code key} under {@code root}, rejecting absolute or escaping paths. */
    static Path resolveWithinRoot(Path root, String key) {
        if (key == null || key.isBlank() || key.startsWith("/")) {
            throw new ValidationException("Invalid object storage key");
        }
        Path resolved = root.resolve(key).normalize();
        if (resolved.equals(root) || !resolved.startsWith(root)) {
            throw new ValidationException("Object storage key escapes the configured root");
        }
        return resolved;
    }
}

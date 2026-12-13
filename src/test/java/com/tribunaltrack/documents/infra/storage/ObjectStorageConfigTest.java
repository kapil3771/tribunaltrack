package com.tribunaltrack.documents.infra.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tribunaltrack.documents.app.port.ObjectStorage;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * The adapter selection must be mutually exclusive: exactly one
 * {@link ObjectStorage} bean is active for a supported {@code type}, and an
 * unknown value activates none (so the context fails fast instead of silently
 * falling back).
 */
class ObjectStorageConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner()
                    .withUserConfiguration(ObjectStorageConfig.class, InMemoryObjectStorage.class);

    @Test
    void memoryIsTheDefaultAdapter() {
        runner.run(context -> {
            Map<String, ObjectStorage> beans = context.getBeansOfType(ObjectStorage.class);
            assertEquals(1, beans.size());
            assertInstanceOf(InMemoryObjectStorage.class, beans.values().iterator().next());
        });
    }

    @Test
    void filesystemSelectionActivatesOnlyTheFilesystemAdapter(@TempDir Path root) {
        runner.withPropertyValues(
                        "app.documents.storage.type=filesystem",
                        "app.documents.storage.root=" + root)
                .run(context -> {
                    Map<String, ObjectStorage> beans = context.getBeansOfType(ObjectStorage.class);
                    assertEquals(1, beans.size());
                    assertInstanceOf(FilesystemObjectStorage.class, beans.values().iterator().next());
                });
    }

    @Test
    void unknownSelectionActivatesNeitherAdapter() {
        runner.withPropertyValues("app.documents.storage.type=cloud")
                .run(context -> assertTrue(context.getBeansOfType(ObjectStorage.class).isEmpty()));
    }
}

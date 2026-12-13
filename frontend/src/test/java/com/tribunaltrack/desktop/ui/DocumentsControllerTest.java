package com.tribunaltrack.desktop.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocumentsControllerTest {

    @Test
    void writeAtomicallyCreatesFileWithExactBytes(@TempDir Path dir) throws IOException {
        Path target = dir.resolve("download.bin");
        byte[] content = new byte[] {1, 2, 3, 4, 5};

        DocumentsController.writeAtomically(target, content);

        assertArrayEquals(content, Files.readAllBytes(target));
    }

    @Test
    void writeAtomicallyReplacesExistingFileAndLeavesNoTempFiles(@TempDir Path dir) throws IOException {
        Path target = dir.resolve("document.pdf");
        Files.writeString(target, "original-content", StandardCharsets.UTF_8);
        byte[] replacement = "replacement".getBytes(StandardCharsets.UTF_8);

        DocumentsController.writeAtomically(target, replacement);

        assertArrayEquals(replacement, Files.readAllBytes(target));
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> leftovers = files.filter(p -> p.getFileName().toString().startsWith(".tt-download-")).toList();
            assertTrue(leftovers.isEmpty(), "temporary download files should be cleaned up");
        }
    }

    @Test
    void failedWriteTowardsMissingDirectoryDoesNotCreateTarget(@TempDir Path dir) {
        Path target = dir.resolve("missing-subdir").resolve("file.bin");

        assertThrows(IOException.class, () -> DocumentsController.writeAtomically(target, new byte[] {9}));
        assertFalse(Files.exists(target));
    }
}

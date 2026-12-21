package com.slecic.slecic_management.document;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentStorageTest {
    @TempDir java.nio.file.Path root;

    @Test
    void storesEachUploadUnderUniqueGeneratedKeyAndReadsBytes() throws Exception {
        DocumentStorageProperties properties = new DocumentStorageProperties();
        properties.setStorageRoot(root);
        DocumentStorage storage = new FileSystemDocumentStorage(properties);
        String first = storage.write("first".getBytes());
        String second = storage.write("second".getBytes());

        assertNotEquals(first, second);
        assertFalse(first.contains("/"));
        assertArrayEquals("first".getBytes(), storage.read(first));
        assertTrue(Files.exists(root.resolve(second)));
    }

    @Test
    void refusesTraversalAndMalformedKeys() {
        DocumentStorageProperties properties = new DocumentStorageProperties();
        properties.setStorageRoot(root);
        DocumentStorage storage = new FileSystemDocumentStorage(properties);

        assertThrows(java.io.IOException.class, () -> storage.read("../../secret"));
        assertThrows(java.io.IOException.class, () -> storage.read("../" + "a".repeat(34)));
    }
}

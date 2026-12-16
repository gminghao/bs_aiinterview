package com.muyulu.aijavainterviewer.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ResumeFileStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void saveAndLoadRoundTrip() throws Exception {
        ResumeFileStorage storage = new ResumeFileStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "郭明昊_简历.pdf",
                "application/pdf", "hello".getBytes());
        String stored = storage.save(42L, file);
        assertTrue(stored.startsWith("42_"));
        assertTrue(stored.endsWith(".pdf"));
        Path loaded = storage.load(stored);
        assertNotNull(loaded);
        assertEquals("hello", Files.readString(loaded));
    }

    @Test
    void loadRejectsPathTraversal() {
        ResumeFileStorage storage = new ResumeFileStorage(tempDir.toString());
        assertNull(storage.load("../etc/passwd"));
        assertNull(storage.load(null));
        assertNull(storage.load("not-exist.pdf"));
    }

    @Test
    void deleteQuietlyRemovesFile() {
        ResumeFileStorage storage = new ResumeFileStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "a.md", "text/markdown", "x".getBytes());
        String stored = storage.save(1L, file);
        storage.deleteQuietly(stored);
        assertNull(storage.load(stored));
        storage.deleteQuietly(null); // 不抛异常
    }

    @Test
    void extensionOfHandlesEdgeCases() {
        assertEquals("pdf", ResumeFileStorage.extensionOf("a.PDF"));
        assertEquals("", ResumeFileStorage.extensionOf("noext"));
        assertEquals("", ResumeFileStorage.extensionOf(null));
        assertEquals("", ResumeFileStorage.extensionOf("a.verylongextname"));
    }
}

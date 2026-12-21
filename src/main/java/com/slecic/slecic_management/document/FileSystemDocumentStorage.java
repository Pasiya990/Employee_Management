package com.slecic.slecic_management.document;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class FileSystemDocumentStorage implements DocumentStorage {
    private final DocumentStorageProperties properties;

    public FileSystemDocumentStorage(DocumentStorageProperties properties) { this.properties = properties; }

    @Override
    public String write(byte[] content) throws IOException {
        String key = UUID.randomUUID().toString();
        Path root = properties.getStorageRoot();
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) throw new IOException("Invalid storage key");
        Files.createDirectories(root);
        Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return key;
    }

    @Override
    public byte[] read(String key) throws IOException {
        if (key == null || !key.matches("[0-9a-fA-F-]{36}")) throw new IOException("Invalid storage key");
        Path root = properties.getStorageRoot();
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root) || !Files.isRegularFile(target)) throw new IOException("File not found");
        return Files.readAllBytes(target);
    }

    @Override
    public void delete(String key) {
        if (key == null || !key.matches("[0-9a-fA-F-]{36}")) return;
        try { Files.deleteIfExists(properties.getStorageRoot().resolve(key).normalize()); }
        catch (IOException ignored) { }
    }
}

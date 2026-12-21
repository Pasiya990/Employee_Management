package com.slecic.slecic_management.document;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.documents")
public class DocumentStorageProperties {
    private Path storageRoot = Path.of("var", "documents").toAbsolutePath().normalize();
    private long maxFileSize = 10L * 1024 * 1024;
    public Path getStorageRoot() { return storageRoot; }
    public void setStorageRoot(Path storageRoot) { this.storageRoot = storageRoot.toAbsolutePath().normalize(); }
    public long getMaxFileSize() { return maxFileSize; }
    public void setMaxFileSize(long maxFileSize) { this.maxFileSize = maxFileSize; }
}

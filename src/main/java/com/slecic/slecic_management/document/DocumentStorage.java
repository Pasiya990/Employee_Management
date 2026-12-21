package com.slecic.slecic_management.document;

import java.io.IOException;

public interface DocumentStorage {
    String write(byte[] content) throws IOException;
    byte[] read(String storageKey) throws IOException;
    void delete(String storageKey);
}

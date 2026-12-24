package com.clienttrack.common.storage;

/** File storage behind an interface, so cloud storage can replace local disk. */
public interface StorageService {
    /** Stores the bytes under a server-generated name and returns the key. */
    String store(String folder, String extension, byte[] content);
    byte[] load(String key);
    void delete(String key);
}

package com.clienttrack.common.storage;

import java.util.Arrays;
import java.util.Optional;

/** Identifies an image by its first bytes; the file name and declared type are not trusted. */
public enum ImageType {
    JPEG("jpg", "image/jpeg"), PNG("png", "image/png"), WEBP("webp", "image/webp");

    public final String extension;
    public final String mediaType;

    ImageType(String extension, String mediaType) {
        this.extension = extension;
        this.mediaType = mediaType;
    }

    public static Optional<ImageType> detect(byte[] b) {
        if (starts(b, 0, 0xFF, 0xD8, 0xFF)) return Optional.of(JPEG);
        if (starts(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return Optional.of(PNG);
        if (starts(b, 0, 'R', 'I', 'F', 'F') && starts(b, 8, 'W', 'E', 'B', 'P')) return Optional.of(WEBP);
        return Optional.empty();
    }

    public static Optional<ImageType> ofKey(String key) {
        return Arrays.stream(values()).filter(t -> key.endsWith("." + t.extension)).findFirst();
    }

    private static boolean starts(byte[] b, int offset, int... signature) {
        if (b.length < offset + signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((b[offset + i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }
}

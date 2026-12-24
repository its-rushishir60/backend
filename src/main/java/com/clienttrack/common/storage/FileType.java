package com.clienttrack.common.storage;

import java.util.Optional;

/** A payment proof type, identified by content: any supported image, or PDF. */
public record FileType(String extension, String mediaType) {

    public static Optional<FileType> detectProof(byte[] b) {
        if (b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') {
            return Optional.of(new FileType("pdf", "application/pdf"));
        }
        return ImageType.detect(b).map(t -> new FileType(t.extension, t.mediaType));
    }
}

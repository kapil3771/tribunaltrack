package com.tribunaltrack.desktop.api;

/**
 * A binary response body together with the filename and content type advertised by the
 * server via {@code Content-Disposition} / {@code Content-Type}.
 */
public record DownloadedFile(byte[] content, String filename, String contentType) {
}

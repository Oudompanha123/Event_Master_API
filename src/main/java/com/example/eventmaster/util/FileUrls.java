package com.example.eventmaster.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.regex.Pattern;

/**
 * Links to files served by {@code GET /api/file/getFile}.
 *
 * <p>The database keeps them host-independent, as {@code /api/file/getFile?fileName=...}. They
 * used to be stored as absolute URLs built from whatever host the upload request came in on,
 * e.g. {@code http://host.docker.internal:8899/...} when the web container called the API, which
 * browsers can't open. Responses turn the stored path back into an absolute URL using
 * {@code app.file.public-base-url} (env {@code FILE_PUBLIC_BASE_URL}): the address browsers use
 * to reach this API. When that is unset, the current request's host is used.
 *
 * <p>Old rows that still hold an absolute URL to this endpoint (any host) are rewritten the same
 * way, so no data migration is needed. Links to other servers (Firebase, etc.) are left alone.
 */
@Component
public class FileUrls {

    /** path of the file download endpoint, relative to the context root */
    public static final String FILE_PATH = "/api/file/getFile";

    private static final Pattern ORIGIN = Pattern.compile("https?://[^/?#]+");

    private final String publicBaseUrl;

    public FileUrls(@Value("${app.file.public-base-url:}") String publicBaseUrl) {
        String base = publicBaseUrl == null ? "" : publicBaseUrl.trim();
        this.publicBaseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    /** Stored form of a link to one of our files: {@code /api/file/getFile?fileName=x.png}. */
    public static String pathFor(String fileName) {
        return FILE_PATH + "?fileName=" + fileName;
    }

    /**
     * The form to store: {@code http(s)://any-host/api/file/getFile?...} becomes
     * {@code /api/file/getFile?...}; anything else (null, blank, external URLs) is returned as is.
     */
    public String toStored(String url) {
        if (url == null || url.isBlank()) return url;
        int at = url.indexOf(FILE_PATH);
        if (at <= 0) return url; // not ours, or already relative
        String origin = url.substring(0, at);
        return ORIGIN.matcher(origin).matches() ? url.substring(at) : url;
    }

    /** The form to send to clients: stored paths (and old absolute links) on the public base URL. */
    public String toPublic(String stored) {
        String path = toStored(stored);
        if (path == null || !path.startsWith(FILE_PATH)) return stored;
        String base = baseUrl();
        return base == null ? path : base + path;
    }

    private String baseUrl() {
        if (!publicBaseUrl.isEmpty()) return publicBaseUrl;
        try {
            return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
        } catch (IllegalStateException noRequest) {
            return null; // outside a web request (e.g. a scheduled job): keep the path
        }
    }
}

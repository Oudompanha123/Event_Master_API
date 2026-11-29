package com.example.eventmaster.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class FileUrlsTest {

    private static final String PATH = "/api/file/getFile?fileName=a1.jpeg";

    private final FileUrls configured = new FileUrls("https://api.example.com/");
    private final FileUrls unconfigured = new FileUrls("");

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    /** Links to our own files are stored without a host, whatever host they arrived with. */
    @Test
    void storesOwnFileLinksAsPaths() {
        assertThat(configured.toStored("http://localhost:8080" + PATH)).isEqualTo(PATH);
        assertThat(configured.toStored("http://host.docker.internal:8899" + PATH)).isEqualTo(PATH);
        assertThat(configured.toStored("https://api.example.com" + PATH)).isEqualTo(PATH);
        assertThat(configured.toStored(PATH)).isEqualTo(PATH);
    }

    @Test
    void leavesOtherValuesAlone() {
        String firebase = "https://firebasestorage.googleapis.com/v0/b/x/o/poster.jpg?alt=media";
        assertThat(configured.toStored(firebase)).isEqualTo(firebase);
        assertThat(configured.toStored(null)).isNull();
        assertThat(configured.toStored("")).isEmpty();
        // the path appearing somewhere other than right after scheme://host isn't ours
        String proxied = "https://cdn.example.com/proxy/api/file/getFile?fileName=a1.jpeg";
        assertThat(configured.toStored(proxied)).isEqualTo(proxied);
    }

    /** Responses use the configured public base URL, also for rows saved with a wrong host. */
    @Test
    void sendsLinksOnThePublicBaseUrl() {
        assertThat(configured.toPublic(PATH)).isEqualTo("https://api.example.com" + PATH);
        assertThat(configured.toPublic("http://host.docker.internal:8899" + PATH)).isEqualTo("https://api.example.com" + PATH);
        assertThat(configured.toPublic("https://firebasestorage.googleapis.com/x.jpg")).isEqualTo("https://firebasestorage.googleapis.com/x.jpg");
        assertThat(configured.toPublic(null)).isNull();
    }

    /** Without a configured base URL the request's own host is used (local development). */
    @Test
    void fallsBackToTheRequestHost() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setScheme("http");
        request.setServerName("localhost");
        request.setServerPort(8081);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(unconfigured.toPublic(PATH)).isEqualTo("http://localhost:8081" + PATH);
    }

    /** Outside a web request (scheduled jobs, tests) the path is returned unchanged. */
    @Test
    void keepsThePathWithoutARequest() {
        assertThat(unconfigured.toPublic(PATH)).isEqualTo(PATH);
    }

    @Test
    void buildsTheStoredPathForAnUpload() {
        assertThat(FileUrls.pathFor("a1.jpeg")).isEqualTo(PATH);
    }
}

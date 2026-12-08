package com.example.eventmaster.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSendException;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

/**
 * Sends mail through the Gmail REST API over HTTPS (port 443) instead of SMTP.
 *
 * <p>Hosts such as Render's free plan block outbound SMTP ports, but not HTTPS. The sender is the
 * Gmail account that granted the refresh token; the message's From should be that address.
 *
 * <p>Credentials: an OAuth client (id + secret) from Google Cloud and a refresh token for the
 * {@code https://www.googleapis.com/auth/gmail.send} scope. Access tokens are fetched from the
 * refresh token and cached until shortly before they expire.
 */
@Slf4j
@Component
public class GmailApiSender {
    private static final URI TOKEN_URI = URI.create("https://oauth2.googleapis.com/token");
    private static final URI SEND_URI = URI.create("https://gmail.googleapis.com/gmail/v1/users/me/messages/send");

    private final HttpClient http;
    private final ObjectMapper json = new ObjectMapper();
    private final Duration timeout;
    private final String clientId;
    private final String clientSecret;
    private final String refreshToken;

    private String accessToken;
    private Instant accessTokenExpiresAt = Instant.EPOCH;

    public GmailApiSender(
            @Value("${app.mail.gmail.client-id:}") String clientId,
            @Value("${app.mail.gmail.client-secret:}") String clientSecret,
            @Value("${app.mail.gmail.refresh-token:}") String refreshToken,
            @Value("${app.mail.gmail.timeout-ms:10000}") long timeoutMs) {
        this.clientId = clientId.trim();
        this.clientSecret = clientSecret.trim();
        this.refreshToken = refreshToken.trim();
        this.timeout = Duration.ofMillis(timeoutMs);
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public boolean isConfigured() {
        return !clientId.isEmpty() && !clientSecret.isEmpty() && !refreshToken.isEmpty();
    }

    /** Sends the message; any failure is thrown as a {@link MailSendException}, like JavaMailSender. */
    public void send(MimeMessage message) {
        if (!isConfigured()) {
            throw new MailSendException("Gmail API is not configured: set GMAIL_CLIENT_ID, GMAIL_CLIENT_SECRET and GMAIL_REFRESH_TOKEN");
        }
        try {
            String body = json.writeValueAsString(Map.of("raw", encode(message)));
            HttpResponse<String> response = post(body, accessToken());
            if (response.statusCode() == 401) {
                // The cached token was revoked or expired early: get a fresh one and try once more.
                clearAccessToken();
                response = post(body, accessToken());
            }
            if (response.statusCode() / 100 != 2) {
                throw new MailSendException("Gmail API send failed (HTTP " + response.statusCode() + "): " + response.body());
            }
        } catch (MailSendException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MailSendException("Gmail API send interrupted", e);
        } catch (IOException | MessagingException e) {
            throw new MailSendException("Gmail API send failed: " + e.getMessage(), e);
        }
    }

    private static String encode(MimeMessage message) throws IOException, MessagingException {
        message.saveChanges();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        message.writeTo(out);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    private HttpResponse<String> post(String body, String token) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(SEND_URI)
                .timeout(timeout)
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private synchronized void clearAccessToken() {
        accessToken = null;
        accessTokenExpiresAt = Instant.EPOCH;
    }

    private synchronized String accessToken() throws IOException, InterruptedException {
        if (accessToken != null && Instant.now().isBefore(accessTokenExpiresAt)) {
            return accessToken;
        }
        String form = "grant_type=refresh_token"
                + "&client_id=" + urlEncode(clientId)
                + "&client_secret=" + urlEncode(clientSecret)
                + "&refresh_token=" + urlEncode(refreshToken);
        HttpRequest request = HttpRequest.newBuilder(TOKEN_URI)
                .timeout(timeout)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            // The body is Google's error code (e.g. invalid_grant), never a credential.
            throw new MailSendException("Gmail token refresh failed (HTTP " + response.statusCode() + "): " + response.body());
        }
        JsonNode node = json.readTree(response.body());
        String token = node.path("access_token").asText("");
        if (token.isEmpty()) {
            throw new MailSendException("Gmail token refresh returned no access_token");
        }
        long expiresIn = node.path("expires_in").asLong(3600);
        accessToken = token;
        accessTokenExpiresAt = Instant.now().plusSeconds(Math.max(0, expiresIn - 60));
        return accessToken;
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}

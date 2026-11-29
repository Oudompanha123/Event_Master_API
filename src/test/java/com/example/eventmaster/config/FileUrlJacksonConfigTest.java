package com.example.eventmaster.config;

import com.example.eventmaster.dto.request.event.EventRequest;
import com.example.eventmaster.dto.request.profile.OrganizationRequest;
import com.example.eventmaster.dto.response.Event;
import com.example.eventmaster.dto.response.FileResponse;
import com.example.eventmaster.util.FileUrls;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The module rewrites file links in real request/response DTOs, and nothing else. */
class FileUrlJacksonConfigTest {

    private static final String PATH = "/api/file/getFile?fileName=a1.jpeg";

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .registerModule(FileUrlJacksonConfig.module(new FileUrls("http://localhost:8899")));

    @Test
    void requestsAreStoredWithoutAHost() throws Exception {
        OrganizationRequest org = mapper.readValue(
                "{\"orgName\":\"KOSIGN\",\"address\":\"Phnom Penh\",\"logo\":\"http://host.docker.internal:8899" + PATH + "\"}",
                OrganizationRequest.class);
        assertThat(org.getLogo()).isEqualTo(PATH);
        assertThat(org.getOrgName()).isEqualTo("KOSIGN");

        EventRequest event = mapper.readValue("{\"eventName\":\"Final\",\"poster\":\"http://localhost:8080" + PATH + "\"}", EventRequest.class);
        assertThat(event.getPoster()).isEqualTo(PATH);
        assertThat(event.getEventName()).isEqualTo("Final");
    }

    @Test
    void responsesGetThePublicUrl() throws Exception {
        Event event = new Event();
        event.setEventName("Final");
        event.setPoster("http://localhost:8080" + PATH); // an old row saved with the wrong host
        JsonNode json = mapper.readTree(mapper.writeValueAsString(event));
        assertThat(json.get("poster").asText()).isEqualTo("http://localhost:8899" + PATH);
        assertThat(json.get("eventName").asText()).isEqualTo("Final");

        FileResponse upload = new FileResponse("a1.jpeg", FileUrls.pathFor("a1.jpeg"), "image/jpeg", 10L);
        assertThat(mapper.readTree(mapper.writeValueAsString(upload)).get("fileUrl").asText())
                .isEqualTo("http://localhost:8899" + PATH);
    }

    @Test
    void nullAndExternalLinksPassThrough() throws Exception {
        Event event = new Event();
        assertThat(mapper.readTree(mapper.writeValueAsString(event)).get("poster").isNull()).isTrue();

        event.setPoster("https://firebasestorage.googleapis.com/x.jpg");
        assertThat(mapper.readTree(mapper.writeValueAsString(event)).get("poster").asText())
                .isEqualTo("https://firebasestorage.googleapis.com/x.jpg");
    }
}

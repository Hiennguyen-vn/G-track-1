package com.example.gps.api;

import com.example.gps.api.dto.IngestResponse;
import com.example.gps.api.dto.SessionStateResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static com.example.gps.TestSupport.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StreamingControllerTest {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void ingestAndGetState() {
        String body = """
                {"ViDo":21.0,"KinhDo":105.0,"ThoiGian":"2026-04-20T00:00:00+00:00","MaDoiTuong":"dev-1"}
                """;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<IngestResponse> ingest = rest.postForEntity(
                "/api/stream/devices/dev-1/ingest",
                new HttpEntity<>(body, headers),
                IngestResponse.class);

        assertEquals(HttpStatus.OK, ingest.getStatusCode());
        assertNotNull(ingest.getBody());
        assertTrue(ingest.getBody().accepted());
        assertEquals(1, ingest.getBody().bufferSize());

        ResponseEntity<SessionStateResponse> state = rest.getForEntity(
                "/api/stream/devices/dev-1/state", SessionStateResponse.class);
        assertEquals(HttpStatus.OK, state.getStatusCode());
        assertNotNull(state.getBody());
        assertEquals("dev-1", state.getBody().deviceId());
    }
}

package com.example.gps.api;

import com.example.gps.api.dto.PipelineResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FrequentPlacesControllerTest {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void demoEndpoint_returnsFrequentLocations() {
        ResponseEntity<PipelineResponse> resp =
                rest.getForEntity("/api/demo?days=3", PipelineResponse.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        PipelineResponse body = resp.getBody();
        assertNotNull(body);
        assertTrue(body.rawCount() > 0, "Phai co du lieu mo phong");
        assertTrue(body.frequentLocationCount() >= 1, "Phai tim duoc it nhat 1 dia diem");
    }
}

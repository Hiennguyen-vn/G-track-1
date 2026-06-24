package com.example.gps.api;

import com.example.gps.api.dto.AnalyzeResponse;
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
        ResponseEntity<AnalyzeResponse> resp =
                rest.getForEntity("/api/demo?days=3", AnalyzeResponse.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        AnalyzeResponse body = resp.getBody();
        assertNotNull(body);
        assertTrue(body.deviceCount() >= 1);
        assertNotNull(body.firstDevice());
        assertTrue(body.firstDevice().rawCount() > 0, "Phai co du lieu mo phong");
        assertTrue(body.firstDevice().frequentLocationCount() >= 1,
                "Phai tim duoc it nhat 1 dia diem");
        assertNotNull(body.firstDevice().stayPoints());
        assertTrue(body.firstDevice().stayPointCount() >= 1, "Phai co stay point de expose confidence");
        assertTrue(body.firstDevice().stayPoints().stream().allMatch(sp -> sp.confidence() >= 0.0));
        assertTrue(body.firstDevice().stayPoints().stream().allMatch(sp -> sp.signalQualityScore() >= 0.0));
        assertTrue(body.firstDevice().frequentLocations().stream().allMatch(loc -> loc.signalQualityScore() >= 0.0));
    }
}

package com.example.gps.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PersistenceControllerTest {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void storedLocations_returns503WhenPersistenceDisabled() {
        ResponseEntity<String> resp = rest.getForEntity(
                "/api/devices/device-a/locations", String.class);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resp.getStatusCode());
    }

    @Test
    void storedRoutes_returns503WhenPersistenceDisabled() {
        ResponseEntity<String> resp = rest.getForEntity(
                "/api/devices/device-a/routes", String.class);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resp.getStatusCode());
    }
}

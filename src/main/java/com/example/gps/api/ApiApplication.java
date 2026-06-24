package com.example.gps.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Diem khoi dong REST API (Spring Boot) cho pipeline "Tim diem thuong den".
 *
 * <p>Chay:  mvn spring-boot:run   (hoac: java -jar target/gps-frequent-places.jar)</p>
 *
 * <p>LUU Y: API nay chi de demo tren DU LIEU MO PHONG / AN DANH.</p>
 */
@SpringBootApplication(scanBasePackages = "com.example.gps")
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }
}

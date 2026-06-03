package com.example.gps.api;

import com.example.gps.api.dto.PipelineResponse;
import com.example.gps.model.GpsPoint;
import com.example.gps.service.FrequentPlacesPipeline;
import com.example.gps.sim.SimulatedDataGenerator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * REST API cho pipeline "Tim diem thuong den".
 *
 * <ul>
 *   <li>POST /api/frequent-places  - nhan mang GpsPoint (JSON), tra ve dia diem thuong den.</li>
 *   <li>GET  /api/demo             - chay tren du lieu MO PHONG sinh tai cho.</li>
 * </ul>
 *
 * <p>Chi phuc vu demo tren du lieu mo phong/an danh.</p>
 */
@RestController
@RequestMapping("/api")
public class FrequentPlacesController {

    private final FrequentPlacesPipeline pipeline =
            new FrequentPlacesPipeline(FrequentPlacesPipeline.Params.defaults());

    /**
     * Phan tich mot mang diem GPS do client gui len.
     */
    @PostMapping("/frequent-places")
    public PipelineResponse analyze(@RequestBody List<GpsPoint> points) {
        return PipelineResponse.from(pipeline.run(points));
    }

    /**
     * Chay pipeline tren du lieu mo phong sinh tai cho (de thu nhanh).
     *
     * @param days so ngay mo phong (mac dinh 7)
     * @param seed seed ngau nhien (mac dinh 42)
     */
    @GetMapping("/demo")
    public PipelineResponse demo(@RequestParam(name = "days", defaultValue = "7") int days,
                                 @RequestParam(name = "seed", defaultValue = "42") long seed) {
        SimulatedDataGenerator generator = new SimulatedDataGenerator(seed);
        generator.setOutlierProbability(0.001);
        List<GpsPoint> simulated = generator.generate(LocalDate.of(2026, 4, 20), days);
        return PipelineResponse.from(pipeline.run(simulated));
    }
}

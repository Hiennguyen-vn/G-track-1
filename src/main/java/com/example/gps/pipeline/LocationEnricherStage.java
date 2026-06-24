package com.example.gps.pipeline;

import com.example.gps.model.FrequentLocation;

import java.util.List;

/**
 * Stage lam giau dia diem (reverse geocoding, semantic labeling, ...).
 */
public interface LocationEnricherStage {

    void enrich(List<FrequentLocation> locations);
}

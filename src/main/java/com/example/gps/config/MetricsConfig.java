package com.example.gps.config;

import com.example.gps.pipeline.MicrometerPipelineMetrics;
import com.example.gps.pipeline.PipelineMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

    @Bean
    @ConditionalOnBean(MeterRegistry.class)
    public PipelineMetrics pipelineMetrics(MeterRegistry registry) {
        return new MicrometerPipelineMetrics(registry);
    }
}

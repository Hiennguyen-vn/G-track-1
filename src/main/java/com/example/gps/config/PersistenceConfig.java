package com.example.gps.config;

import com.example.gps.infra.persistence.JdbcTrackPersistence;
import com.example.gps.infra.persistence.NoopTrackPersistence;
import com.example.gps.infra.persistence.TrackPersistence;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;

/**
 * Cau hinh persistence tuy chon — chi kich hoat khi {@code persistence.enabled=true}.
 */
@Configuration
@EnableTransactionManagement
public class PersistenceConfig {

    @Bean
    @ConditionalOnProperty(name = "persistence.enabled", havingValue = "false", matchIfMissing = true)
    public TrackPersistence noopTrackPersistence() {
        return new NoopTrackPersistence();
    }

    @Bean
    @ConditionalOnProperty(name = "persistence.enabled", havingValue = "true")
    public DataSource persistenceDataSource(
            @Value("${persistence.datasource.url}") String url,
            @Value("${persistence.datasource.username:}") String username,
            @Value("${persistence.datasource.password:}") String password) {
        if (url == null || url.isBlank()) {
            throw new IllegalStateException(
                    "persistence.enabled=true nhung persistence.datasource.url chua duoc cau hinh");
        }
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(5);
        config.setPoolName("gtrack-persistence");
        return new HikariDataSource(config);
    }

    @Bean
    @ConditionalOnProperty(name = "persistence.enabled", havingValue = "true")
    public JdbcTemplate persistenceJdbcTemplate(DataSource persistenceDataSource) {
        return new JdbcTemplate(persistenceDataSource);
    }

    @Bean
    @ConditionalOnProperty(name = "persistence.enabled", havingValue = "true")
    public TrackPersistence jdbcTrackPersistence(JdbcTemplate persistenceJdbcTemplate,
                                                 ObjectMapper objectMapper) {
        return new JdbcTrackPersistence(persistenceJdbcTemplate, objectMapper);
    }
}

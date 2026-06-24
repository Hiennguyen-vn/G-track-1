package com.example.gps.infra.persistence;

import java.util.Optional;
import java.util.UUID;

/**
 * Chuyen device id string sang UUID (neu hop le) hoac null.
 */
public final class DeviceKeyResolver {

    private DeviceKeyResolver() {
    }

    public static String normalize(String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            return "unknown";
        }
        return deviceId.trim();
    }

    public static Optional<UUID> toUuid(String deviceKey) {
        String normalized = normalize(deviceKey);
        if ("unknown".equals(normalized)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(normalized));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}

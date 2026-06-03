package com.example.gps.util;

import com.example.gps.model.GpsPoint;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Doc / ghi danh sach {@link GpsPoint} duoi dang JSON array.
 */
public final class JsonIO {

    private static final ObjectMapper MAPPER = buildMapper();

    private JsonIO() {
    }

    private static ObjectMapper buildMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        // Khong serialize date thanh timestamp so -> giu dang chuoi ISO
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // Bo qua truong la trong JSON (an toan khi format thay doi)
        mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        return mapper;
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    /** Doc file JSON (mot mang cac ban ghi GPS). */
    public static List<GpsPoint> readPoints(Path path) throws IOException {
        return MAPPER.readValue(path.toFile(),
                MAPPER.getTypeFactory().constructCollectionType(List.class, GpsPoint.class));
    }

    /** Ghi danh sach diem ra file JSON (co thut dong cho de doc). */
    public static void writePoints(Path path, List<GpsPoint> points) throws IOException {
        MAPPER.writeValue(path.toFile(), points);
    }
}

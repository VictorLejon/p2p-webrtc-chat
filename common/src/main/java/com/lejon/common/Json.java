package com.lejon.common;

import com.fasterxml.jackson.databind.ObjectMapper;

public final class Json {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private Json() {}

    public static String toJson(Object o) {
        try {
            return MAPPER.writeValueAsString(o);
        } catch (Exception e) {
            throw new RuntimeException("JSON serialize failed", e);
        }
    }

    public static <T> T fromJson(String s, Class<T> clazz) {
        try {
            return MAPPER.readValue(s, clazz);
        } catch (Exception e) {
            throw new RuntimeException("JSON parse failed: " + s, e);
        }
    }
}

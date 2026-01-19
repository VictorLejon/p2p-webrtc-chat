package com.lejon.common;

import java.util.Map;

public record Envelope(
        String type,
        String room,
        String from,
        Map<String, Object> payload
) {}

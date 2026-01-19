package com.lejon.peer;

import java.util.HashMap;
import java.util.Map;

public record Args(String stunUrl, String wsUrl, String room, String id, String caCert, String cert, String pass) {

    public static Args parse(String[] argv) {
        // defaults
        String ws = "ws://localhost:8080";
        String stun = "stun:stun.l.google.com:19302";
        String room = "test";
        String id = "anon";
        String cert = "";
        String pass = "";
        String caCert = "";

        Map<String, String> kv = parseFlags(argv);

        if (kv.containsKey("--ws")) ws = kv.get("--ws");
        if (kv.containsKey("--stun")) stun = kv.get("--stun");
        if (kv.containsKey("--room")) room = kv.get("--room");
        if (kv.containsKey("--id")) id = kv.get("--id");
        if (kv.containsKey("--caCert")) caCert = kv.get("--caCert");
        if (kv.containsKey("--cert")) cert = kv.get("--cert");
        if (kv.containsKey("--pass")) pass = kv.get("--pass");

        return new Args(stun, ws, room, id, caCert, cert, pass);
    }

    private static Map<String, String> parseFlags(String[] argv) {
        Map<String, String> out = new HashMap<>();

        for (int i = 0; i < argv.length; i++) {
            String a = argv[i];

            if (!a.startsWith("--")) {
                continue; // ignore non-flag args
            }

            int eq = a.indexOf('=');
            if (eq > 0) {
                out.put(a.substring(0, eq), a.substring(eq + 1));
                continue;
            }

            if (i + 1 >= argv.length) {
                throw new IllegalArgumentException("Missing value for " + a);
            }
            out.put(a, argv[++i]);
        }

        return out;
    }
}

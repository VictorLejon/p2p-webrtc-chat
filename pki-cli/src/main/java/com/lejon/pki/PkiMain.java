package com.lejon.pki;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class PkiMain {
    
    public static void main(String[] argv) throws Exception {
        if (argv.length == 0){
            usageAndExit();
            return;
        }

        String cmd = argv[0];
        Map<String, String> args = parseFlags(argv);

        switch (cmd) {
            case "init-ca" -> {
                Path outDir = Path.of(require(args, "--out"));
                String cn = args.getOrDefault("--cn", "Lejon Chat CA");
                int days = Integer.parseInt(args.getOrDefault("--days", "3650"));
                PkiTool.initCa(outDir, cn, days);
                System.out.println("[pki] wrote CA to " + outDir.toAbsolutePath());
            }
            case "issue" -> {
                Path caDir = Path.of(require(args, "--ca"));
                Path outDir = Path.of(require(args, "--out"));
                String id = require(args, "--id");
                int days = Integer.parseInt(args.getOrDefault("--days", "365"));
                String pass = args.getOrDefault("--p12-pass", ""); 
                PkiTool.issueClient(caDir, outDir, id, days, pass.toCharArray());
                System.out.println("[pki] wrote client bundle to " + outDir.toAbsolutePath());
            }
            default -> usageAndExit();
        }
    }

    private static void usageAndExit() {
        System.out.println("""
            Usage:
              pki-cli init-ca --out <dir> [--cn <name>] [--days <n>]
              pki-cli issue   --ca <caDir> --out <dir> --id <id> [--days <n>] [--p12-pass <pass>]

            Outputs:
              init-ca:
                <out>/ca.key.pem
                <out>/ca.crt.pem

              issue:
                <out>/<id>.crt.pem
                <out>/<id>.p12
            """);
        System.exit(1);
    }
    
    private static Map<String, String> parseFlags(String[] argv) {
        Map<String, String> out = new HashMap<>();
        for (int i = 1; i < argv.length; i++) {
            String a = argv[i];
            if (!a.startsWith("--")) continue;

            int eq = a.indexOf('=');
            if (eq > 0) {
                out.put(a.substring(0, eq), a.substring(eq + 1));
                continue;
            }

            if (i + 1 >= argv.length) throw new IllegalArgumentException("Missing value for " + a);
            out.put(a, argv[++i]);
        }
        return out;
    }

    private static String require(Map<String, String> m, String k) {
        String v = m.get(k);
        if (v == null || v.isBlank()) throw new IllegalArgumentException("Missing " + k);
        return v;
    }
}

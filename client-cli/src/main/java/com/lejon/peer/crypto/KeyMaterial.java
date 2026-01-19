package com.lejon.peer.crypto;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Enumeration;

public record KeyMaterial(PrivateKey privateKey, X509Certificate certificate) {
    
    public static KeyMaterial loadPkcs12(Path p12Path, char[] pass){
        try (InputStream in = Files.newInputStream(p12Path)) {
            KeyStore ks = KeyStore.getInstance("PKCS12");
            ks.load(in, pass);

            String alias = firstKeyAlias(ks);
            PrivateKey key = (PrivateKey) ks.getKey(alias, pass);
            X509Certificate cert = (X509Certificate) ks.getCertificate(alias);

            if (key == null || cert == null) throw new IllegalStateException("Missing key/cert in pkcs12");
            return new KeyMaterial(key, cert);
        } catch (Exception e){
            throw new RuntimeException("Failed to load p12: " + e.getMessage());
        }
    }

    private static String firstKeyAlias(KeyStore ks) throws Exception {
        Enumeration<String> aliases = ks.aliases();
        while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            if (ks.isKeyEntry(alias)) return alias;
        }
        throw new IllegalStateException("No key entry in pkcs12");
    }
}

package com.lejon.pki;

import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.*;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

public final class PemUtil {

    private PemUtil() {}

    public static void writePrivateKeyPem(Path path, PrivateKey key) throws Exception {
        Files.createDirectories(path.getParent());
        try (Writer w = Files.newBufferedWriter(path);
             JcaPEMWriter pw = new JcaPEMWriter(w)) {
            pw.writeObject(key);
        }
    }

    public static void writeCertPem(Path path, X509Certificate cert) throws Exception {
        Files.createDirectories(path.getParent());
        try (Writer w = Files.newBufferedWriter(path);
             JcaPEMWriter pw = new JcaPEMWriter(w)) {
            pw.writeObject(cert);
        }
    }

    public static X509Certificate readCertPem(Path path) throws Exception {
        try (InputStream in = Files.newInputStream(path)) {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            return (X509Certificate) cf.generateCertificate(in);
        }
    }

    public static PrivateKey readPrivateKeyPem(Path path) throws Exception {
        try (Reader r = Files.newBufferedReader(path);
             PEMParser parser = new PEMParser(r)) {

            Object obj = parser.readObject();
            JcaPEMKeyConverter conv = new JcaPEMKeyConverter();

            if (obj instanceof PrivateKeyInfo pki) {
                return conv.getPrivateKey(pki);
            }

            if (obj instanceof PEMKeyPair kp) {
                PrivateKeyInfo priv = kp.getPrivateKeyInfo();
                if (priv == null) throw new IllegalArgumentException("PEMKeyPair has no private key info: " + path);
                return conv.getPrivateKey(priv);
            }

            throw new IllegalArgumentException("Unsupported PEM key format: " + obj);
        }
    }
}

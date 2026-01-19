package com.lejon.peer.crypto;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertPath;
import java.security.cert.CertPathValidator;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;


public final class Verifier {
    private final X509Certificate trustedCa;

    public Verifier(X509Certificate trustedCa){
        this.trustedCa = Objects.requireNonNull(trustedCa, "trustedCa must not be null");
    }

    public static X509Certificate loadPemCert(Path path){
        String pem;
        try {
            pem = Files.readString(path);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read CA cert: " + path);
        }

        X509Certificate cert = PemCodec.parseCertPem(pem);
        if (cert == null) throw new IllegalStateException("Failed to parse CA cert: " + path);
        return cert;
    }

    public boolean verifyPeer(X509Certificate leafCert, String expectedId) {
        if (leafCert == null || expectedId == null){
            System.out.println("[cert] peer cert or id is null");
            return false;
        }

        if (!verifyTrustedCa(leafCert)) return false;
        if (!verifyIdentity(leafCert, expectedId)) return false;
        
        return true;
    }

    private boolean verifyIdentity(X509Certificate leafCert, String expectedId) {
        if (hasCorrectSanUri(leafCert, "lejon:" + expectedId)) return true;
        return false;
    }

    private boolean verifyTrustedCa(X509Certificate leafCert) {
                try{
            leafCert.checkValidity(); // Date

            // See if leaf points to correct CA
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            CertPath path = cf.generateCertPath(List.of(leafCert));

            TrustAnchor anchor = new TrustAnchor(trustedCa, null);
            PKIXParameters params = new PKIXParameters(Set.of(anchor));
            params.setRevocationEnabled(false);

            CertPathValidator.getInstance("PKIX").validate(path, params);
            return true;
        } catch (Exception e){
            System.out.println("[cert] chain validation failed: " + e.getMessage());
            return false;
        }
    }

    private boolean hasCorrectSanUri(X509Certificate cert, String expectedUri) {
        try {
            Collection<List<?>> sans = cert.getSubjectAlternativeNames();
            if (sans == null) return false;

            for (List<?> entry : sans) {
                Integer type = (Integer) entry.get(0);
                Object value = entry.get(1);

                // 6 = URI
                if (type != null && type == 6 && value instanceof String s) {
                    if (s.equals(expectedUri)) return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

}

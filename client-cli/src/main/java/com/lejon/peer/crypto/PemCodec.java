package com.lejon.peer.crypto;

import java.io.ByteArrayInputStream;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;

public final class PemCodec {

    private PemCodec() {}

    public static X509Certificate parseCertPem(String pem) {
        if (pem == null) return null;

        String body = pem
                    .replace("-----BEGIN CERTIFICATE-----", "")
                    .replace("-----END CERTIFICATE-----", "");

        if (body.isBlank()) return null;

        try {
            byte[] der = Base64.getMimeDecoder().decode(body);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            return (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(der));
        } catch (Exception e) {
            System.out.println("[cert] failed to parse PEM: " + e.getMessage());
            return null;
        }
    }

    public static String toCertPem(X509Certificate cert){
        try {
            byte[] der = cert.getEncoded();

            String b64 = Base64.getMimeEncoder(64, new byte[]{'\r', '\n'}).encodeToString(der);
            return "-----BEGIN CERTIFICATE-----\r\n" + b64 + "\r\n-----END CERTIFICATE-----\r\n";
        } catch (CertificateEncodingException e) {
            System.out.println("[cert] failed to encode PEM: " + e.getMessage());
            return null;
        }
    }
    
}

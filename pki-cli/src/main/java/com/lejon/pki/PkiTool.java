package com.lejon.pki;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.*;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.*;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

public final class PkiTool {

    static {
        if (Security.getProvider("BC") == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    private PkiTool() {}

    public static void initCa(Path outDir, String caCn, int days) throws Exception {
        Files.createDirectories(outDir);

        KeyPair caKeyPair = generateEcP256();
        X500Name subject = new X500Name("CN=" + caCn);

        X509Certificate caCert = buildCertificate(
                subject,              //Issuer is subject, Self signed
                subject,               
                caKeyPair.getPublic(),
                caKeyPair.getPrivate(),
                days,
                true,
                null
        );

        // write outputs
        PemUtil.writePrivateKeyPem(outDir.resolve("ca.key.pem"), caKeyPair.getPrivate());
        PemUtil.writeCertPem(outDir.resolve("ca.crt.pem"), caCert);

        // sanity, check that its valid against itself
        caCert.verify(caKeyPair.getPublic());
    }

    public static void issueClient(Path caDir, Path outDir, String id, int days, char[] p12Password) throws Exception {
        Files.createDirectories(outDir);

        // load CA
        X509Certificate caCert = PemUtil.readCertPem(caDir.resolve("ca.crt.pem"));
        PrivateKey caKey = PemUtil.readPrivateKeyPem(caDir.resolve("ca.key.pem"));

        X500Name issuer = new X500Name(caCert.getSubjectX500Principal().getName());

        // client keypair
        KeyPair clientKeyPair = generateEcP256();

        // subject
        X500Name subject = new X500Name("CN=" + id);

        // SAN URI lejon:<id> 
        GeneralNames san = new GeneralNames(new GeneralName(GeneralName.uniformResourceIdentifier, "lejon:" + id));

        X509Certificate clientCert = buildCertificate(
                issuer,
                subject,
                clientKeyPair.getPublic(),
                caKey,
                days,
                false,
                san
        );

        // sanity verify
        clientCert.verify(caCert.getPublicKey());

        PemUtil.writeCertPem(outDir.resolve(id + ".crt.pem"), clientCert);

        // write PKCS#12 containing
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);

        Certificate[] chain = new Certificate[]{clientCert, caCert};
        ks.setKeyEntry(id, clientKeyPair.getPrivate(), p12Password, chain);

        try (OutputStream os = Files.newOutputStream(outDir.resolve(id + ".p12"))) {
            ks.store(os, p12Password);
        }
    }

    private static KeyPair generateEcP256() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC", "BC");
        kpg.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
        return kpg.generateKeyPair();
    }

    private static X509Certificate buildCertificate(
            X500Name issuer,
            X500Name subject,
            PublicKey subjectPublicKey,
            PrivateKey issuerPrivateKey,
            int days,
            boolean isCa,
            GeneralNames subjectAltName
    ) throws Exception {

        Instant now = Instant.now();
        Date notBefore = Date.from(now.minus(1, ChronoUnit.DAYS));
        Date notAfter = Date.from(now.plus(days, ChronoUnit.DAYS));

        BigInteger serial = new BigInteger(64, new SecureRandom()); // Toy-project, not secure

        JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                issuer,
                serial,
                notBefore,
                notAfter,
                subject,
                subjectPublicKey
        );


        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(isCa));

        if (isCa) {
            builder.addExtension(Extension.keyUsage, true,
                    new KeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
        } else {
            builder.addExtension(Extension.keyUsage, true,
                    new KeyUsage(KeyUsage.digitalSignature));
            builder.addExtension(Extension.extendedKeyUsage, false,
                    new ExtendedKeyUsage(new KeyPurposeId[]{
                            KeyPurposeId.id_kp_clientAuth,
                            KeyPurposeId.id_kp_serverAuth
                    }));
        }

        if (subjectAltName != null) {
            builder.addExtension(Extension.subjectAlternativeName, false, subjectAltName);
        }

        ContentSigner signer = new JcaContentSignerBuilder("SHA256withECDSA")
                .setProvider("BC")
                .build(issuerPrivateKey);

        X509CertificateHolder holder = builder.build(signer);

        return new JcaX509CertificateConverter()
                .setProvider("BC")
                .getCertificate(holder);
    }
}

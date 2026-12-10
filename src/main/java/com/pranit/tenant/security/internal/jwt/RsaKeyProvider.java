package com.pranit.tenant.security.internal.jwt;

import com.pranit.tenant.security.internal.properties.JwtProperties;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Loads RS256 RSA key pairs from configured PEM paths, falling back to an ephemeral
 * RSA-2048 key pair when key paths are omitted in local/dev runs.
 */
@Slf4j
@Getter
@Component
public final class RsaKeyProvider {

    private final PrivateKey privateKey;
    private final PublicKey publicKey;

    public RsaKeyProvider(final JwtProperties properties) {
        this(properties, null);
    }

    @Autowired
    public RsaKeyProvider(final JwtProperties properties, final Environment environment) {
        final String privPath = properties.privateKeyPath();
        final String pubPath = properties.publicKeyPath();
        if (privPath != null && !privPath.isBlank() && pubPath != null && !pubPath.isBlank()) {
            this.privateKey = loadPrivateKey(privPath);
            this.publicKey = loadPublicKey(pubPath);
            log.info("Loaded RSA JWT keys from configured PEM paths.");
        } else {
            if (environment != null && environment.acceptsProfiles(Profiles.of("prod"))) {
                throw new IllegalStateException(
                        "JWT RSA PEM key paths (security.jwt.private-key-path and public-key-path) "
                                + "must be configured when 'prod' profile is active.");
            }
            final KeyPair generated = generateEphemeralRsaKeyPair();
            this.privateKey = generated.getPrivate();
            this.publicKey = generated.getPublic();
            log.warn("JWT PEM key paths not configured; generated ephemeral RSA-2048 key pair for this JVM.");
        }
    }

    private static PrivateKey loadPrivateKey(final String path) {
        try {
            final String pem = readPem(path)
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            final byte[] decoded = Base64.getDecoder().decode(pem);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (final IOException | NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("Failed to load RSA private key from " + path, ex);
        }
    }

    private static PublicKey loadPublicKey(final String path) {
        try {
            final String pem = readPem(path)
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            final byte[] decoded = Base64.getDecoder().decode(pem);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
        } catch (final IOException | NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("Failed to load RSA public key from " + path, ex);
        }
    }

    private static String readPem(final String location) throws IOException {
        if (location.startsWith("classpath:")) {
            final String resource = location.substring("classpath:".length());
            try (InputStream is = RsaKeyProvider.class.getClassLoader().getResourceAsStream(resource)) {
                if (is == null) {
                    throw new IOException("Classpath resource not found: " + resource);
                }
                return new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        return Files.readString(Path.of(location), StandardCharsets.UTF_8);
    }

    private static KeyPair generateEphemeralRsaKeyPair() {
        try {
            final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (final NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA KeyPairGenerator unavailable", ex);
        }
    }
}

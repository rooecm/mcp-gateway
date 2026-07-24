package com.mcpgateway.common.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * HMAC-SHA256 hashing utility for API key hashing.
 * The hash is deterministic: the same raw key always produces the same hash,
 * enabling lookup via {@code apiKeyRepository.findByKeyHash(keyHash)}.
 */
@Component
public class HashUtils {

    private final byte[] hmacSecret;

    public HashUtils(@Value("${mcp.gateway.hmac-secret:default-hmac-secret-change-me}") String hmacSecret) {
        this.hmacSecret = hmacSecret.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Hashes a raw API key using HMAC-SHA256 and returns a 64-character hex string.
     *
     * @param rawKey the raw API key plaintext
     * @return 64-character lowercase hex hash
     */
    public String hashApiKey(String rawKey) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacSecret, "HmacSHA256"));
            byte[] hash = mac.doFinal(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Failed to hash API key", e);
        }
    }
}

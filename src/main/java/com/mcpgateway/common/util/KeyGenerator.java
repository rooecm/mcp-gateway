package com.mcpgateway.common.util;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Generates new API keys with the format {@code mg_} + 32-char hex.
 * Also produces the hash, prefix, and salt for storage.
 */
@Component
public class KeyGenerator {

    private final HashUtils hashUtils;
    private final SecureRandom secureRandom = new SecureRandom();

    public KeyGenerator(HashUtils hashUtils) {
        this.hashUtils = hashUtils;
    }

    /**
     * Generates a new API key and its associated storage fields.
     *
     * @return a {@link GeneratedKey} containing the raw key (returned to client once),
     *         keyHash (stored for lookup), keyPrefix (stored for display), and keySalt
     */
    public GeneratedKey generate() {
        // 16 bytes = 32 hex chars
        byte[] randomBytes = new byte[16];
        secureRandom.nextBytes(randomBytes);
        String hexPart = HexFormat.of().formatHex(randomBytes);
        String rawKey = "mg_" + hexPart;

        String keyHash = hashUtils.hashApiKey(rawKey);
        String keyPrefix = rawKey.substring(0, 8); // "mg_xxxxx"

        // 8 bytes = 16 hex chars
        byte[] saltBytes = new byte[8];
        secureRandom.nextBytes(saltBytes);
        String keySalt = HexFormat.of().formatHex(saltBytes);

        return new GeneratedKey(rawKey, keyHash, keyPrefix, keySalt);
    }

    /**
     * Immutable value object holding the generated key material.
     *
     * @param rawKey    the full plaintext key (e.g. {@code mg_abcdef...}); shown to client only once
     * @param keyHash   HMAC-SHA256 hash for database lookup
     * @param keyPrefix first 8 characters for display/identification
     * @param keySalt   16-char random hex salt (reserved for future key-derivation use)
     */
    public record GeneratedKey(String rawKey, String keyHash, String keyPrefix, String keySalt) {}
}

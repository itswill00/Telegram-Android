/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Stores the MCP bearer token encrypted with an Android Keystore AES-GCM key. */
public final class TokenStore {
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "tgmcp_token_key";
    private static final String PREFS_KEY = "token_encrypted";
    private static final int TOKEN_BYTES = 32;
    private final SharedPreferences prefs;
    private String cachedToken;

    public TokenStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(McpConstants.PREFS, Context.MODE_PRIVATE);
    }

    public synchronized String getToken() {
        if (cachedToken != null) {
            return cachedToken;
        }
        String stored = prefs.getString(PREFS_KEY, null);
        if (stored != null) {
            try {
                String token = decrypt(stored);
                if (token != null && token.length() >= 32) {
                    cachedToken = token;
                    return cachedToken;
                }
            } catch (Exception ignored) {
            }
        }
        return rotateToken();
    }

    public synchronized String rotateToken() {
        byte[] random = new byte[TOKEN_BYTES];
        new SecureRandom().nextBytes(random);
        String token = Base64.encodeToString(random, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        Arrays.fill(random, (byte) 0);
        try {
            prefs.edit().putString(PREFS_KEY, encrypt(token)).commit();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to protect MCP token", e);
        }
        cachedToken = token;
        return token;
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }

    private static String encrypt(String plaintext) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] iv = cipher.getIV();
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        byte[] combined = new byte[1 + iv.length + ciphertext.length];
        combined[0] = (byte) iv.length;
        System.arraycopy(iv, 0, combined, 1, iv.length);
        System.arraycopy(ciphertext, 0, combined, 1 + iv.length, ciphertext.length);
        return Base64.encodeToString(combined, Base64.NO_WRAP);
    }

    private static String decrypt(String stored) throws Exception {
        byte[] combined = Base64.decode(stored, Base64.NO_WRAP);
        if (combined.length < 2) {
            return null;
        }
        int ivLength = combined[0] & 0xff;
        if (ivLength < 12 || combined.length <= 1 + ivLength) {
            return null;
        }
        byte[] iv = Arrays.copyOfRange(combined, 1, 1 + ivLength);
        byte[] ciphertext = Arrays.copyOfRange(combined, 1 + ivLength, combined.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }
}

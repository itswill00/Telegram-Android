/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** BYOK API keys are encrypted with an Android Keystore AES-GCM key and never leave the device except to the chosen provider. */
public final class AiKeyStore {
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "mcgram_ai_key";
    private final SharedPreferences prefs;

    public AiKeyStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("mcgram_ai_prefs", Context.MODE_PRIVATE);
    }

    public synchronized String getKey(String provider) {
        String stored = prefs.getString("api_key_" + provider, null);
        if (stored == null || stored.isEmpty()) {
            return "";
        }
        try {
            return decrypt(stored);
        } catch (Exception e) {
            return "";
        }
    }

    public synchronized void setKey(String provider, String key) {
        if (key == null || key.trim().isEmpty()) {
            prefs.edit().remove("api_key_" + provider).commit();
            return;
        }
        try {
            prefs.edit().putString("api_key_" + provider, encrypt(key.trim())).commit();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to protect API key", e);
        }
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
            return "";
        }
        int ivLength = combined[0] & 0xff;
        if (ivLength < 12 || combined.length <= 1 + ivLength) {
            return "";
        }
        byte[] iv = Arrays.copyOfRange(combined, 1, 1 + ivLength);
        byte[] ciphertext = Arrays.copyOfRange(combined, 1 + ivLength, combined.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }
}

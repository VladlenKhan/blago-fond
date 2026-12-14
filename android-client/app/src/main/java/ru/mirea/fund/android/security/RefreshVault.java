package ru.mirea.fund.android.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class RefreshVault implements Sessions.RefreshStorage {
    private static final String PROVIDER = "AndroidKeyStore";
    private static final String ALIAS = "fund-refresh-aes";
    private static final String VALUE = "refresh";
    private final SharedPreferences preferences;
    private final byte[] apiOrigin;

    public RefreshVault(Context context, String baseUrl) {
        preferences = context.getSharedPreferences("fund-session", Context.MODE_PRIVATE);
        apiOrigin = baseUrl.getBytes(StandardCharsets.UTF_8);
    }

    @Override public String read() {
        String stored = preferences.getString(VALUE, null);
        if (stored == null) return null;
        try {
            String[] parts = stored.split(":", -1);
            if (parts.length != 2) throw new GeneralSecurityException("Invalid stored session");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(false),
                    new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            cipher.updateAAD(apiOrigin);
            return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (Exception failure) {
            clear();
            return null;
        }
    }

    @Override public void write(String token) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(true));
            cipher.updateAAD(apiOrigin);
            byte[] data = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
            String sealed = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":"
                    + Base64.encodeToString(data, Base64.NO_WRAP);
            if (!preferences.edit().putString(VALUE, sealed).commit()) {
                throw new GeneralSecurityException("Could not save refresh session");
            }
        } catch (Exception failure) {
            clear();
            throw new IllegalStateException("Не удалось сохранить сессию в Android Keystore", failure);
        }
    }

    @Override public void clear() {
        preferences.edit().remove(VALUE).commit();
    }

    private SecretKey key(boolean create) throws Exception {
        KeyStore store = KeyStore.getInstance(PROVIDER);
        store.load(null);
        KeyStore.Entry entry = store.getEntry(ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        if (!create) throw new GeneralSecurityException("Missing session key");
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }
}

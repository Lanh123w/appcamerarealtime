package com.locketapp.locket_app.core.services;

import android.util.Base64;
import com.locketapp.locket_app.core.Constants;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class EncryptionService {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int TAG_LENGTH_BIT = 128;
    private static final int IV_LENGTH_BYTE = 16;
    private static final String ERROR_MESSAGE = "Errors loading message.";

    private static EncryptionService sInstance;
    private final SecretKeySpec keySpec;

    private EncryptionService() {
        keySpec = new SecretKeySpec(Constants.FIXED_ENCRYPTION_KEY.getBytes(StandardCharsets.UTF_8), "AES");
    }

    public static synchronized EncryptionService getInstance() {
        if (sInstance == null) {
            sInstance = new EncryptionService();
        }
        return sInstance;
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) return plaintext;
        try {
            byte[] iv = new byte[IV_LENGTH_BYTE];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(TAG_LENGTH_BIT, iv);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, spec);

            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            String ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP);
            String encryptedBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP);

            return ivBase64 + ":" + encryptedBase64;
        } catch (Exception e) {
            e.printStackTrace();
            return plaintext;
        }
    }

    public String decrypt(String encryptedText) {
        if (encryptedText == null || !encryptedText.contains(":")) return encryptedText;
        try {
            String[] parts = encryptedText.split(":");
            if (parts.length != 2) return ERROR_MESSAGE;

            byte[] iv = Base64.decode(parts[0], Base64.DEFAULT);
            byte[] ciphertext = Base64.decode(parts[1], Base64.DEFAULT);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(TAG_LENGTH_BIT, iv);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, spec);

            byte[] decrypted = cipher.doFinal(ciphertext);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            e.printStackTrace();
            return ERROR_MESSAGE;
        }
    }
}

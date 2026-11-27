package com.example.gastos.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class Crypto {
    private static final String KEY_ALIAS = "personal-expenses-key";
    private static final String ANDROID_KEY_STORE = "AndroidKeyStore";
    private static final int GCM_TAG_BITS = 128;

    private Crypto() {}

    public static String encrypt(String plaintext) throws Exception {
        return Base64.encodeToString(encryptBytes(plaintext.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
    }

    public static String decrypt(String ciphertext) throws Exception {
        return new String(decryptBytes(Base64.decode(ciphertext, Base64.NO_WRAP)), StandardCharsets.UTF_8);
    }

    public static File encryptReceipt(File original) throws Exception {
        if (original.length() == 0 || original.length() > 20L * 1024 * 1024) {
            throw new java.io.IOException("La fotografía está vacía o supera 20 MB.");
        }
        File encrypted = new File(original.getParentFile(), original.getName() + ".enc");
        byte[] contents = new byte[(int) original.length()];
        try (FileInputStream input = new FileInputStream(original)) {
            int offset = 0;
            while (offset < contents.length) {
                int read = input.read(contents, offset, contents.length - offset);
                if (read < 0) break;
                offset += read;
            }
            if (offset != contents.length) {
                throw new java.io.IOException("No se pudo leer completamente la fotografía.");
            }
        }
        byte[] encryptedContents = encryptBytes(contents);
        try (FileOutputStream output = new FileOutputStream(encrypted)) {
            output.write(encryptedContents);
            output.getFD().sync();
        }
        if (!original.delete()) {
            encrypted.delete();
            throw new java.io.IOException("No se pudo retirar la fotografía sin cifrar.");
        }
        return encrypted;
    }

    private static byte[] encryptBytes(byte[] plaintext) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(plaintext);
        byte[] combined = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
        return combined;
    }

    private static byte[] decryptBytes(byte[] combined) throws Exception {
        int ivLength = 12;
        if (combined.length <= ivLength) {
            throw new IllegalArgumentException("Datos cifrados inválidos");
        }
        byte[] iv = new byte[ivLength];
        byte[] encrypted = new byte[combined.length - ivLength];
        System.arraycopy(combined, 0, iv, 0, ivLength);
        System.arraycopy(combined, ivLength, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
        return cipher.doFinal(encrypted);
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEY_STORE);
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) {
            return (SecretKey) existing;
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE);
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}

package server;

import java.nio.ByteBuffer;
import java.security.InvalidAlgorithmParameterException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KDF;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.HKDFParameterSpec;

public class Crypto {
    public static final String symmetricAlgorithm = "AES";
    public static final String symmetricCipher = "AES/GCM/NoPadding";
    public static final String keyDerivativeAlgorithm = "HKDF-SHA256";
    public static final String hashAlgorithm = "SHA-256";
    public static final int symmetricLength = 256; // bits
    public static final int randomLength = 256; // bits

    private static final int IV_LEN = 12; // bytes, use initialization vector to make non-deterministic
    private static final int TAG_BITS = 128; // bits

    private static final SecureRandom RNG = new SecureRandom();

    public static SecretKey generateSymmetricKey() {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance(symmetricAlgorithm);
            keyGen.init(symmetricLength);
            return keyGen.generateKey();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public static SecretKey deriveKey(SecretKey oldKey) {
        try {
            KDF hkdf = KDF.getInstance(keyDerivativeAlgorithm);

            HKDFParameterSpec params = HKDFParameterSpec.ofExtract()
                    .addIKM(oldKey)
                    .thenExpand(new byte[0], symmetricLength / 8); // Because in byte not in bit, divide by 8

            return hkdf.deriveKey(symmetricAlgorithm, params);
        } catch (NoSuchAlgorithmException | InvalidAlgorithmParameterException e) {
            throw new RuntimeException(e);
        }
    }

    public static byte[] hashTag(byte[] tag){
        try {
            MessageDigest digest = MessageDigest.getInstance(hashAlgorithm);
            return digest.digest(tag);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public static byte[] generateRandomTag() {
        byte[] tag = new byte[randomLength / 8]; // bits to bytes is / 8
        RNG.nextBytes(tag);

        return tag;
    }

    public static int generateRandomInt(int n) {
        return RNG.nextInt(n);
    }

    public static byte[] encrypt(SecretKey key, byte[] plaintext) {
        try {
            byte[] iv = new byte[IV_LEN];
            RNG.nextBytes(iv);                    // fresh IV every time

            Cipher cipher = Cipher.getInstance(symmetricCipher);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] u = cipher.doFinal(plaintext);

            // output = IV || ciphertext
            return ByteBuffer.allocate(iv.length + u.length).put(iv).put(u).array();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static byte[] decrypt(SecretKey key, byte[] ivAndCiphertext) {
        try {
            ByteBuffer buf = ByteBuffer.wrap(ivAndCiphertext);
            byte[] iv = new byte[IV_LEN];
            buf.get(iv);
            byte[] ct = new byte[buf.remaining()];
            buf.get(ct);

            Cipher cipher = Cipher.getInstance(symmetricCipher);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(ct);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

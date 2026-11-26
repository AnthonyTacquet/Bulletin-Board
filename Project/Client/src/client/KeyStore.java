package client;

import bump.ContactInfo;
import server.Crypto;

import javax.crypto.SecretKey;

public class KeyStore {
    // String should be replaced with an actual Symmetric Key object of Hash Object
    private SecretKey K_ab;
    private SecretKey K_ba;
    private int idx_ab;
    private int idx_ba;
    private byte[] tag_ab;
    private byte[] tag_ba;

    public KeyStore(SecretKey K_ab, SecretKey K_ba, int idx_ab, int idx_ba, byte[] tag_ab, byte[] tag_ba) {
        this.K_ab = K_ab;
        this.K_ba = K_ba;
        this.idx_ab = idx_ab;
        this.idx_ba = idx_ba;
        this.tag_ab = tag_ab;
        this.tag_ba = tag_ba;
    }

    public KeyStore(ContactInfo myContact, ContactInfo remoteContact) {
        this.K_ab = myContact.getK();
        this.K_ba = remoteContact.getK();
        this.idx_ab = myContact.getIdx();
        this.idx_ba = remoteContact.getIdx();
        this.tag_ab = myContact.getTag();
        this.tag_ba = remoteContact.getTag();
    }

    public SecretKey getK_ab() {
        return K_ab;
    }

    public void setK_ab(SecretKey k_ab) {
        K_ab = k_ab;
    }

    public SecretKey getK_ba() {
        return K_ba;
    }

    public void setK_ba(SecretKey k_ba) {
        K_ba = k_ba;
    }

    public int getIdx_ab() {
        return idx_ab;
    }

    public void setIdx_ab(int idx_ab) {
        this.idx_ab = idx_ab;
    }

    public int getIdx_ba() {
        return idx_ba;
    }

    public void setIdx_ba(int idx_ba) {
        this.idx_ba = idx_ba;
    }

    public byte[] getTag_ab() {
        return tag_ab;
    }

    public void setTag_ab(byte[] tag_ab) {
        this.tag_ab = tag_ab;
    }

    public byte[] getTag_ba() {
        return tag_ba;
    }

    public void setTag_ba(byte[] tag_ba) {
        this.tag_ba = tag_ba;
    }

    public static KeyStore generateRandom(int n) {
        SecretKey key_ab = Crypto.generateSymmetricKey();
        SecretKey key_ba = Crypto.generateSymmetricKey();

        int idx_ab = Crypto.generateRandomInt(n);
        int idx_ba = Crypto.generateRandomInt(n);

        byte[] tag_ab = Crypto.generateRandomTag();
        byte[] tag_ba = Crypto.generateRandomTag();

        return new KeyStore(key_ab, key_ba, idx_ab, idx_ba, tag_ab, tag_ba);
    }

    public static KeyStore generateInverse(KeyStore ks) {
        return new KeyStore(
            ks.getK_ba(),
            ks.getK_ab(),
            ks.getIdx_ba(),
            ks.getIdx_ab(),
            ks.getTag_ba(),
            ks.getTag_ab());
    }
}

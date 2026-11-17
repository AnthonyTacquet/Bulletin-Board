package org.example;

public class KeyStore {
    // String should be replaced with an actual Symmetric Key object of Hash Object
    private String K_ab;
    private String K_ba;
    private int idx_ab;
    private int idx_ba;
    private String tag_ab;
    private String tag_ba;

    public KeyStore(String K_ab, String K_ba, int idx_ab, int idx_ba, String tag_ab, String tag_ba) {
        this.K_ab = K_ab;
        this.K_ba = K_ba;
        this.idx_ab = idx_ab;
        this.idx_ba = idx_ba;
        this.tag_ab = tag_ab;
        this.tag_ba = tag_ba;
    }
}

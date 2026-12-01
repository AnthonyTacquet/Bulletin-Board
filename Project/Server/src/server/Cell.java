package server;

// TODO maybe make private with setters and getters
public class Cell {
    public byte[] ciphertext;
    public byte[] tag;
    public int lifetime;

    public Cell(byte[] ciphertext, byte[] tag, int lifetime) {
        this.ciphertext = ciphertext;
        this.tag = tag;
        this.lifetime = lifetime;
    }
}

import javax.crypto.SecretKey;
import java.io.Serializable;

public class ContactInfo implements Serializable {
    private String name;
    private SecretKey K;
    private int idx;
    private byte[] tag;

    public ContactInfo(String name, SecretKey K, int idx, byte[] tag) {
        this.name = name;
        this.K = K;
        this.idx = idx;
        this.tag = tag;
    }

    public String getName() {
        return name;
    }

    public SecretKey getK() {
        return K;
    }

    public int getIdx() {
        return idx;
    }

    public byte[] getTag() {
        return tag;
    }
}

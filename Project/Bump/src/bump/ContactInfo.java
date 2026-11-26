package bump;

import javax.crypto.SecretKey;
import java.io.Serializable;
import java.util.UUID;

public class ContactInfo implements Serializable {
    private String name;
    private String UID;
    private SecretKey K;
    private int idx;
    private byte[] tag;

    public ContactInfo(String name, String UID, SecretKey K, int idx, byte[] tag) {
        this.name = name;
        this.UID = UID;
        this.K = K;
        this.idx = idx;
        this.tag = tag;
    }

    public ContactInfo(String name, SecretKey K, int idx, byte[] tag) {
        this.name = name;
        this.UID = UUID.randomUUID().toString();
        this.K = K;
        this.idx = idx;
        this.tag = tag;
    }

    public ContactInfo(ContactInfo contactInfo) {
        this.name = contactInfo.name;
        this.UID = contactInfo.UID;
        this.K = contactInfo.K;
        this.idx = contactInfo.idx;
        this.tag = contactInfo.tag;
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

    public void setK(SecretKey K) {
        this.K = K;
    }

    public void setIdx(int idx) {
        this.idx = idx;
    }

    public void setTag(byte[] tag) {
        this.tag = tag;
    }

    public String getUID() {
        return UID;
    }
}

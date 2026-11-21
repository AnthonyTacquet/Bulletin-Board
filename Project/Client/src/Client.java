import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.HashMap;

public class Client {
    // Has for each contact 2 keys, 2 idx's and 2 tags
    final private int n;
    private HashMap<String, KeyStore> contacts;

    // Security parameter
    // TODO: Here we should also pass RMI server instance or something
    public Client(int n) {
        this.n = n;
        this.contacts = new HashMap<>();
    }

    public int send(String contact, String m) {
        // Check if contact exists
        KeyStore ks = contacts.get(contact);
        if (ks == null)
            return 1;

        // Choose next idx
        int idx_n = Crypto.generateRandomInt(n);
        byte[] tag_n = Crypto.generateRandomTag();

        byte[] plain = ByteBuffer
                .allocate(m.getBytes(StandardCharsets.UTF_8).length + Integer.BYTES + 32)
                .put(m.getBytes(StandardCharsets.UTF_8))
                .putInt(idx_n)
                .put(tag_n)
                .array();

        // Encrypt the plaintext
        byte[] u = Crypto.encrypt(ks.getK_ab(), plain);

        // Call the write(idx_ab, u, tag_ab) using current idx and current tag values
        // TODO: this should use rmi, this server object is temporary
        Server server = new Server(n);
        server.write(ks.getIdx_ab(), u, ks.getTag_ab());

        // Overwrite idx_ab and tag_ab for idx_n and tag_n
        ks.setIdx_ab(idx_n);
        ks.setTag_ab(tag_n);

        // Generate new symmetric key
        ks.setK_ab(Crypto.deriveKey(ks.getK_ab()));

        return 0;
    }

    public String receive(String contact) {
        // Check
        KeyStore ks = contacts.get(contact);

        if (ks == null)
            return null;

        // Call the get(idx, tag)
        // TODO: Again temporary, this should be replaced with RMI
        Server server = new Server(n);
        byte[] u = server.get(ks.getIdx_ba(), ks.getTag_ba());

        // Check if new message
        if (u != null) {
            byte[] r = Crypto.decrypt(ks.getK_ba(), u); // Call decrypt using Kab of u

            // Split r, r contains m, idx_n and tag_n
            ByteBuffer buf = ByteBuffer.wrap(r);
            int mLen = r.length - Integer.BYTES - Crypto.randomLength;

            byte[] mBytes = new byte[mLen];
            buf.get(mBytes);
            String m = new String(mBytes, StandardCharsets.UTF_8);

            int idx_n = buf.getInt();

            byte[] tag_n = new byte[Crypto.randomLength];
            buf.get(tag_n);

            // Overwrite idx_ab with idx_n and tag_ab with tag_n
            ks.setIdx_ba(idx_n);
            ks.setTag_ba(tag_n);

            // Generate new symmetric key
            ks.setK_ba(Crypto.deriveKey(ks.getK_ba()));

            return m;
        }

        return null;
    }

    public int addContact(String name, KeyStore keyStore) {
        // TODO: return 1 if failed (maybe duplicate name or something else)

        this.contacts.put(name, keyStore);

        return 0;
    }

    public static void main(String[] args) {
        try {
            Registry myRegistry = LocateRegistry.getRegistry("localhost", 1099);
            Server impl = (Server) myRegistry.lookup("ServerService");

            // Read from import loop
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

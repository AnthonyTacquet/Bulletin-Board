import javax.crypto.SecretKey;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Scanner;

public class Client {
    private static final int TAG_BYTES = Crypto.randomLength / 8; // bits to bytes

    // Has for each contact 2 keys, 2 idx's and 2 tags
    private final int n;
    private final String name;
    private final List<IServer> servers;
    private final HashMap<String, KeyStore> contacts;

    // Security parameter
    public Client(String name, int n, List<IServer> servers) {
        if (n <= 0) {
            throw new IllegalArgumentException("n must be positieve");
        }
        if (servers == null || servers.isEmpty()) {
            throw new IllegalArgumentException("at least one partition server is required");
        }
        this.name = name;
        this.n = n;
        this.servers = List.copyOf(servers);
        this.contacts = new HashMap<>();
    }

    private IServer serverFor(int idx) {
        return servers.get(Math.floorMod(idx, servers.size()));
    }

    public int send(String contact, String m) {
        // Check if contact exists
        if (m == null) {
            return 1;
        }

        KeyStore ks = contacts.get(contact);
        if (ks == null) {
            return 1;
        }

        // Choose next idx
        int idx_n = Crypto.generateRandomInt(n);
        byte[] tag_n = Crypto.generateRandomTag();
        byte[] mBytes = m.getBytes(StandardCharsets.UTF_8);

        byte[] plain = ByteBuffer
                .allocate(mBytes.length + Integer.BYTES + TAG_BYTES)
                .put(mBytes)
                .putInt(idx_n)
                .put(tag_n)
                .array();

        // Encrypt the plaintext
        byte[] u = Crypto.encrypt(ks.getK_ab(), plain);
        byte[] hashedTag = Crypto.hashTag(ks.getTag_ab());

        // Call the write(idx_ab, u, tag_ab) using current idx and current tag values
        try {
            int status = serverFor(ks.getIdx_ab()).write(ks.getIdx_ab(), u, hashedTag);
            if (status != 0) {
                return  1;
            }
        } catch (RemoteException e) {
            e.printStackTrace();
            return 1;
        }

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
        byte[] u;
        try {
            u = serverFor(ks.getIdx_ba()).get(ks.getIdx_ba(), ks.getTag_ba());
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }

        // Check if new message
        if (u == null) {
            return null;
        }

        byte[] r = Crypto.decrypt(ks.getK_ba(), u); // Call decrypt using Kab of u
        int mLen = r.length - Integer.BYTES - TAG_BYTES;
        if (mLen < 0) {
            throw new IllegalStateException("Decrypted payload is shorter than expected header");
        }

        // Split r and r contains m, idx_n and tag_n
        ByteBuffer buf = ByteBuffer.wrap(r);
        byte[] mBytes = new byte[mLen];
        buf.get(mBytes);
        String m = new String(mBytes, StandardCharsets.UTF_8);

        int idx_n = buf.getInt();
        byte[] tag_n = new byte[TAG_BYTES];
        buf.get(tag_n);

        // Overwrite idx_ab with idx_n and tag_ab with tag_n
        ks.setIdx_ba(idx_n);
        ks.setTag_ba(tag_n);

        // Generate new symmetric key
        ks.setK_ba(Crypto.deriveKey(ks.getK_ba()));

        return m;
    }

    public int addContact(String name, KeyStore keyStore) {
        if (name == null || name.isBlank() || keyStore == null) {
            return 1;
        }
        if (contacts.containsKey(name)) {
            return 1;
        }

        this.contacts.put(name, keyStore);

        return 0;
    }

    public String lookup(IBump bump) throws RemoteException {
        // My own contact information
        SecretKey myKey = Crypto.generateSymmetricKey();
        int myIdx = Crypto.generateRandomInt(n);
        byte[] myTag = Crypto.generateRandomTag();

        ContactInfo myContact = new ContactInfo(name, myKey, myIdx, myTag);

        // Get remote conact information
        ContactInfo remoteContact = bump.exchange(myContact);

        // If contact not yet exists, add contact
        if (contacts.get(remoteContact.getName()) == null) {
            KeyStore ks = new KeyStore(myContact, remoteContact);
            addContact(remoteContact.getName(), ks);

            return remoteContact.getName();
        }

        return null;
    }

    private void chatAutomatically(IBump bump) throws Exception {
        String partner = lookup(bump);
        System.out.printf("%s paired with %s%n", name, partner);
        for (long number = 1; ; number++) {
            if (send(partner, "Hello " + number + " from " + name) != 0) {
                throw new IllegalStateException("Could not send to " + partner);
            }
            String message;
            do {
                Thread.sleep(2000);
                message = receive(partner);
            } while (message == null);
            System.out.printf("%s received: %s%n", name, message);
        }
    }

    public static void main(String[] args) {
        String serverList = args.length > 0 ? args[0] : ClusterConfig.defaultServerList();
        int n = args.length > 1 ? Integer.parseInt(args[1]) : ClusterConfig.DEFAULT_CELL_COUNT;

        String bumpHost = System.getenv().getOrDefault("BUMP_HOST", ClusterConfig.DEFAULT_HOST);
        int bumpPort = ClusterConfig.BUMP_REGISTRY_PORT;

        try {
            List<IServer> servers = new ArrayList<>();
            for (String endpoint : serverList.split(",")) {
                String[] address = endpoint.trim().split(":", 2);
                if (address.length != 2) {
                    throw new IllegalArgumentException("Server must be specified as host:port: " + endpoint);
                }
                Registry serverReg = LocateRegistry.getRegistry(address[0], Integer.parseInt(address[1]));
                servers.add((IServer) serverReg.lookup(ClusterConfig.SERVER_BINDING));
            }
            for (int i = 0; i < servers.size(); i++) {
                IServer server = servers.get(i);
                if (server.partition() != i || server.partitionCount() != servers.size()
                        || server.cellCount() != n) {
                    throw new IllegalStateException("Server list entry " + i + " must be partition " + i
                            + " of " + servers.size() + " and use " + n + " cells");
                }
            }

            Registry bumpReg = LocateRegistry.getRegistry(bumpHost, bumpPort);
            IBump bump = (IBump) bumpReg.lookup(ClusterConfig.BUMP_BINDING);

            if (args.length > 2 && args[2].equals("bot")) {
                String name = "bot-" + java.util.UUID.randomUUID();
                new Client(name, n, servers).chatAutomatically(bump);
                return;
            }

            // Choose your own name
            Scanner scanner = new Scanner(System.in);
            String name;
            System.out.println("Enter your name:");

            do {
                name = scanner.nextLine().trim();
            } while (name.isEmpty());

            Client client = new Client(name, n, servers);

            System.out.println("Command: send <contact> <bericht> | receive <contact> | lookup | exit");
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.equalsIgnoreCase("exit")) {
                    break;
                }

                if (line.startsWith("send ")) {
                    String[] parts = line.split("\\s+", 3);
                    if (parts.length < 3) {
                        System.out.println("User: send <contact> <message>");
                        continue;
                    }
                    int res = client.send(parts[1], parts[2]);
                    System.out.println(res == 0 ? "Send." : "Send error");
                } else if (line.startsWith("receive ")) {
                    String[] parts = line.split("\\s+", 2);
                    if (parts.length < 2) {
                        System.out.println("User: receive <contacts>");
                        continue;
                    }
                    String msg = client.receive(parts[1]);
                    System.out.println(msg != null ? "Receiver: " + msg : "No new message");
                } else if (line.startsWith("lookup")) {
                    String newContact = client.lookup(bump);

                    if (newContact == null)
                        System.out.println("Contact already exists.");
                    else
                        System.out.println("Made contact to " + newContact);

                } else {
                    System.out.println("Unknown command");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}

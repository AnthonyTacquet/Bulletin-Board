package client;

import bump.ContactInfo;
import bump.IBump;
import client.messages.*;
import client.utils.SerializationUtils;
import org.w3c.dom.Text;
import server.ClusterConfig;
import server.Crypto;
import server.IServer;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.*;

// TODO unify the error codes
public class Client {
    private static final int TAG_BYTES = Crypto.randomLength / 8; // bits to bytes

    // Has for each contact 2 keys, 2 idx's and 2 tags
    // TODO maybe change contact name and groupname id to UID
    private final int n;
    private final String name;
    private final String UID;
    private final List<IServer> servers;
    private final HashMap<String, KeyStore> contacts; // uses contact name as id
    private final HashMap<String, Group> groups; // uses groupname as id

    // Security parameter
    public Client(String name, int n, List<IServer> servers) {
        if (n <= 0) {
            throw new IllegalArgumentException("n must be positieve");
        }
        if (servers == null || servers.isEmpty()) {
            throw new IllegalArgumentException("at least one partition server is required");
        }
        this.name = name;
        this.UID = UUID.randomUUID().toString();
        this.n = n;
        this.servers = List.copyOf(servers);
        this.contacts = new HashMap<>();
        this.groups = new HashMap<>();
    }

    private IServer serverFor(int idx) {
        return servers.get(Math.floorMod(idx, servers.size()));
    }

    // TODO with entering and exiting a chat, to make reading message from a person/group more structured
    public int send(String something, IMessage message) throws IOException {
        if (contacts.get(something) == null)
            return sendGroup(something, message);

        return sendContact(something, message);
    }

    public int sendGroup(String groupname, IMessage message) throws IOException {
        // Check if contact exists
        if (message == null) {
            return 1;
        }

        Group group = groups.get(groupname);
        if (group == null) {
            return 1;
        }

        // Choose next idx
        int idx_n = Crypto.generateRandomInt(n);
        byte[] tag_n = Crypto.generateRandomTag();
        byte[] mBytes = SerializationUtils.toByteArray(message);

        byte[] plain = ByteBuffer
                .allocate(mBytes.length + Integer.BYTES + TAG_BYTES)
                .put(mBytes)
                .putInt(idx_n)
                .put(tag_n)
                .array();

        // Encrypt the plaintext
        byte[] u = Crypto.encrypt(group.getPersonalInfo().getK(), plain);
        byte[] hashedTag = Crypto.hashTag(group.getPersonalInfo().getTag());

        // Call the write(idx_ab, u, tag_ab) using current idx and current tag values
        try {
            int status = serverFor(group.getPersonalInfo().getIdx()).write(group.getPersonalInfo().getIdx(), u, hashedTag, group.countMembers() - 1);
            if (status != 0) {
                return  1;
            }
        } catch (RemoteException e) {
            e.printStackTrace();
            return 1;
        }

        // Overwrite idx_ab and tag_ab for idx_n and tag_n
        group.getPersonalInfo().setIdx(idx_n);
        group.getPersonalInfo().setTag(tag_n);

        // Generate new symmetric key
        group.getPersonalInfo().setK(Crypto.deriveKey(group.getPersonalInfo().getK()));

        return 0;
    }

    public int sendContact(String contact, IMessage message) throws IOException {
        // Check if contact exists
        if (message == null) {
            return 1;
        }

        KeyStore ks = contacts.get(contact);
        if (ks == null) {
            return 1;
        }

        // Choose next idx
        int idx_n = Crypto.generateRandomInt(n);
        byte[] tag_n = Crypto.generateRandomTag();
        byte[] mBytes = SerializationUtils.toByteArray(message);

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
            int status = serverFor(ks.getIdx_ab()).write(ks.getIdx_ab(), u, hashedTag, 1);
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

    // TODO check if possible to send accept message to coordinator via groupchat channels
    private String handleMessage(IMessage message) throws IOException {
        if (message instanceof TextMessage) {
            TextMessage m = (TextMessage) message;
            return m.getContent();
        } else if (message instanceof AddMemberMessage) {
            AddMemberMessage m = (AddMemberMessage) message;
            String groupname = m.getGroupname();

            // Add member to the group
            System.out.println("AddMember " + groupname);
            System.out.println("Groups " + groups.keySet());
            Group group = groups.get(groupname);
            group.addMember(m.getMemberContactInfo());

            // Send back accept message with personal output channel
            IMessage m1 = new AcceptMessage(groupname, m.getMemberName(), group.getPersonalInfo());
            sendGroup(groupname, m1);
            return "Received acceptance message from X for member Y in group Z";
        } else if (message instanceof AcceptMessage) {
            AcceptMessage m = (AcceptMessage) message;
            // Check if you are coordinator of group from accept message
            Group group = groups.get(m.getGroupname());

            // If not the coordinator of the group skip this message
            if (!group.getCoordinatorName().equals(name))
                return "Acceptance of member X, but I am not the coordinator of this group";

            // Add acceptance to invite
            if (!group.getCoordinator().getInviteName().equals(m.getInviteName()))
                return "Received acceptance of member, but member is not currently being invited";

            // If so add keys
            boolean status = group.getCoordinator().addAcceptanceAllReceived(m.getMemberContactInfo());

            if (status) {
                // Send invite message
                IMessage m1 = new InviteMessage(m.getGroupname(), group.getCoordinator().getInviteGroup());

                sendContact(m.getInviteName(), m1);

                return "Accepted entering of member X into group Y";
            }

            return "Acceptance received from X, but not all acceptances received to add member Y";
        } else if (message instanceof InviteMessage) {
            InviteMessage m = (InviteMessage) message;
            // The group inside invite message is the new chatgroup
            groups.put(m.getGroupname(), m.getGroup());

            return "Received invite to group X";
        } else if (message instanceof LeaveGroupChatMessage) {
            // Remove output channel of this member from the input channels in the group
            // TODO

            return "Received leave of member X from group Y";
        } else {
            throw new RuntimeException("Message type is not recognized");
        }
    }

    public String receive(String something) throws Exception {
        if (contacts.get(something) == null)
            return receiveGroup(something);
        return receiveContact(something);
    }

    public String receiveContact(String contact) throws IOException, ClassNotFoundException {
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

        IMessage message = (IMessage) SerializationUtils.fromByteArray(mBytes);
        String m = handleMessage(message);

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

    public String receiveGroup(String groupname) throws IOException, ClassNotFoundException {
        // Check
        Group group = groups.get(groupname);

        if (group == null)
            return null;

        List<String> messages = new ArrayList<>();
        for (ContactInfo memberContact : new ArrayList<>(group.getMembers().values())) {
            // Call the get(idx, tag)
            byte[] u;
            try {
                u = serverFor(memberContact.getIdx()).get(memberContact.getIdx(), memberContact.getTag());
            } catch (Exception e) {
                e.printStackTrace();
                return null;
            }

            // Check if new message
            if (u == null) {
                continue;
            }

            byte[] r = Crypto.decrypt(memberContact.getK(), u); // Call decrypt using Kab of u
            int mLen = r.length - Integer.BYTES - TAG_BYTES;
            if (mLen < 0) {
                throw new IllegalStateException("Decrypted payload is shorter than expected header");
            }

            // Split r and r contains m, idx_n and tag_n
            ByteBuffer buf = ByteBuffer.wrap(r);
            byte[] mBytes = new byte[mLen];
            buf.get(mBytes);

            IMessage message = (IMessage) SerializationUtils.fromByteArray(mBytes);
            String m = handleMessage(message);

            int idx_n = buf.getInt();
            byte[] tag_n = new byte[TAG_BYTES];
            buf.get(tag_n);

            // Overwrite idx_ab with idx_n and tag_ab with tag_n
            memberContact.setIdx(idx_n);
            memberContact.setTag(tag_n);

            // Generate new symmetric key
            memberContact.setK(Crypto.deriveKey(memberContact.getK()));

            messages.add(m);
        }

        return messages.isEmpty() ? null : messages.toString();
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

    public String doBump(IBump bump) throws RemoteException {
        // My own contact information
        SecretKey myKey = Crypto.generateSymmetricKey();
        int myIdx = Crypto.generateRandomInt(n);
        byte[] myTag = Crypto.generateRandomTag();

        ContactInfo myContact = new ContactInfo(name, UID, myKey, myIdx, myTag);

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

    private void createGroup(String name) {
        SecretKey myKey = Crypto.generateSymmetricKey();
        int idx_n = Crypto.generateRandomInt(n);
        byte[] tag_n = Crypto.generateRandomTag();

        ContactInfo myOutChannel = new ContactInfo(this.name, this.UID, myKey, idx_n, tag_n);
        Group group = new Group(name, myOutChannel, this.name);
        Coordinator coordinator = new Coordinator();

        group.setCoordinator(coordinator);

        groups.put(name, group);
    }

    private String status(String invite, String groupname) {
        Group group = groups.get(groupname);

        if (!group.getCoordinatorName().equals(name))
            return null;

        if (!group.getCoordinator().getInviteName().equals(invite))
            return "Invite does not have an active invite pending";

        boolean status = group.getCoordinator().getStatus();
        int required = group.getCoordinator().getRequiredAccepts();
        int current = group.getCoordinator().getCurrentAccepts();

        return status ? "The invite was accepted" : "Currently " + current + "/" + required + " have accepted";
    }

    // TODO: make queue for following invites
    private int invite(String contact, String groupname) throws IOException {
        Group group = groups.get(groupname);

        if (!group.getCoordinatorName().equals(name))
            return 1;

        KeyStore ks = contacts.get(contact);

        if (ks == null)
            return 2;

        // First send add member messages to everyone
        Coordinator coordinator = group.getCoordinator();
        if (!coordinator.getStatus())
            return 3;

        // Output stream for the invite
        SecretKey key = Crypto.generateSymmetricKey();
        int idx = Crypto.generateRandomInt(n);
        byte[] tag = Crypto.generateRandomTag();

        ContactInfo inviteOutChannel = new ContactInfo(contact, key, idx, tag);
        int requiredAccepts = group.countMembers();

        Group inviteGroup = group.createSendableGroup(inviteOutChannel);
        coordinator.invite(contact, inviteGroup , requiredAccepts);


        // Send acceptance message to each member
        // Also send accept message to oneself
        AcceptMessage acceptm = new AcceptMessage(groupname, contact, group.getPersonalInfo());
        handleMessage(acceptm);

        // If there is more member than myself in the group
        if (requiredAccepts != 1) {
            IMessage message = new AddMemberMessage(groupname, contact, inviteOutChannel);
            sendGroup(groupname, message);
        }

        group.addMember(inviteOutChannel);

        return 0;
    }

    private void console(Scanner scanner, IBump bump) throws Exception {
        System.out.println(
                """
                        Commandss:
                            send <contact/group> <message>
                            receive <contact>
                            bump
                            group <groupname>
                            invite <contact> <groupname>
                            status <contact> <groupname>
                            leave <groupname>
                            exit
                """
        );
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
                IMessage m = new TextMessage(parts[2]);
                int res = send(parts[1], m);
                System.out.println(res == 0 ? "Send." : "Send error");
            } else if (line.startsWith("receive ")) {
                String[] parts = line.split("\\s+", 2);
                if (parts.length < 2) {
                    System.out.println("User: receive <contacts>");
                    continue;
                }
                String msg = receive(parts[1]);
                System.out.println(msg != null ? "Receiver: " + msg : "No new message");
            } else if (line.startsWith("group ")) {
                String[] parts = line.split("\\s+", 2);
                if (parts.length < 2) {
                    System.out.println("User: group <groupname>");
                    continue;
                }
                createGroup(parts[1]);
                System.out.println("Created group: " + parts[1]);

            } else if (line.startsWith("invite ")) {
                String[] parts = line.split("\\s+", 3);
                if (parts.length < 3) {
                    System.out.println("User: invite <contact> <groupname>");
                    continue;
                }
                invite(parts[1], parts[2]);
                System.out.println("Invited: " + parts[1] + " to: " + parts[2]);
            } else if (line.startsWith("status ")) {
                String[] parts = line.split("\\s+", 3);
                if (parts.length < 3) {
                    System.out.println("User: status <contact> <groupname>");
                    continue;
                }
                String status = status(parts[1], parts[2]);
                System.out.println("Status: " + parts[1] + " into: " + parts[2] + " is " + status);
            } else if (line.startsWith("bump")) {
                String newContact = doBump(bump);

                if (newContact == null)
                    System.out.println("Contact already exists.");
                else
                    System.out.println("Made contact to " + newContact);

            } else {
                System.out.println("Unknown command");
            }
        }
    }

    public static void main(String[] args) {
        String serverList = args.length > 0 ? args[0] : ClusterConfig.defaultServerList();
        int n = args.length > 1 ? Integer.parseInt(args[1]) : ClusterConfig.DEFAULT_CELL_COUNT;

        String bumpHost = ClusterConfig.DEFAULT_HOST;
        int bumpPort = ClusterConfig.BUMP_REGISTRY_PORT;

        try {
            List<IServer> servers = new ArrayList<>();
            for (String endpoint : serverList.split(",")) {
                String[] address = endpoint.trim().split(":", 2);
                if (address.length != 2) {
                    throw new IllegalArgumentException("server.Server must be specified as host:port: " + endpoint);
                }
                Registry serverReg = LocateRegistry.getRegistry(address[0], Integer.parseInt(address[1]));
                servers.add((IServer) serverReg.lookup(ClusterConfig.SERVER_BINDING));
            }
            for (int i = 0; i < servers.size(); i++) {
                IServer server = servers.get(i);
                if (server.partition() != i || server.partitionCount() != servers.size()
                        || server.cellCount() != n) {
                    throw new IllegalStateException("server.Server list entry " + i + " must be partition " + i
                            + " of " + servers.size() + " and use " + n + " cells");
                }
            }

            Registry bumpReg = LocateRegistry.getRegistry(bumpHost, bumpPort);
            IBump bump = (IBump) bumpReg.lookup(ClusterConfig.BUMP_BINDING);

            // Choose your own name
            Scanner scanner = new Scanner(System.in);
            String name;
            System.out.println("Enter your name:");

            do {
                name = scanner.nextLine().trim();
            } while (name.isEmpty());

            Client client = new Client(name, n, servers);
            client.console(scanner, bump);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}

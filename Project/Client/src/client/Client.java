package client;

import bump.ContactInfo;
import bump.IBump;
import client.messages.*;
import client.utils.SerializationUtils;
import server.ClusterConfig;
import server.Crypto;
import server.IServer;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Client {
    public enum StatusCode {
        OK(0),
        INVALID_ARGUMENT(1),
        NOT_FOUND(2),
        NOT_COORDINATOR(3),
        ALREADY_EXISTS(4),
        SERVER_ERROR(5);

        private final int code;

        StatusCode(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    private record ChatEntry(Instant timestamp, String sender, String groupName, String content) {
        String format(DateTimeFormatter formatter) {
            String time = formatter.format(timestamp);
            String origin = (groupName == null) ? sender : sender + "@" + groupName;
            return "[" + time + "] " + origin + " > " + content;
        }
    }

    private static final int TAG_BYTES = Crypto.randomLength / 8; // bits to bytes
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private final int n;
    private final String name;
    private final String UID;
    private final List<IServer> servers;

    // Keyed by UID internally, with name -> UID lookup maps
    private final Map<String, KeyStore> contactsByUid;
    private final Map<String, String> contactUidByName;
    private final Map<String, String> contactNameByUid;

    private final Map<String, Group> groupsByUid;
    private final Map<String, String> groupUidByName;
    private final Map<String, String> groupNameByUid;

    // Chat history keyed by conversation UID (contact UID or group UID)
    private final Map<String, List<ChatEntry>> chatHistory;

    // Active chat state (stores conversation UID)
    private String activeChatUid;

    public Client(String name, int n, List<IServer> servers) {
        if (n <= 0) {
            throw new IllegalArgumentException("n must be positive");
        }
        if (servers == null || servers.isEmpty()) {
            throw new IllegalArgumentException("at least one partition server is required");
        }
        this.name = name;
        this.UID = UUID.randomUUID().toString();
        this.n = n;
        this.servers = List.copyOf(servers);
        this.contactsByUid = new HashMap<>();
        this.contactUidByName = new HashMap<>();
        this.contactNameByUid = new HashMap<>();
        this.groupsByUid = new HashMap<>();
        this.groupUidByName = new HashMap<>();
        this.groupNameByUid = new HashMap<>();
        this.chatHistory = new HashMap<>();
        this.activeChatUid = null;
    }

    private IServer serverFor(int idx) {
        return servers.get(Math.floorMod(idx, servers.size()));
    }

    private String resolveContactUid(String nameOrUid) {
        if (nameOrUid == null) {
            return null;
        }
        if (contactsByUid.containsKey(nameOrUid)) {
            return nameOrUid;
        }
        return contactUidByName.get(nameOrUid);
    }

    private KeyStore resolveContact(String nameOrUid) {
        String uid = resolveContactUid(nameOrUid);
        return uid != null ? contactsByUid.get(uid) : null;
    }

    private String resolveGroupUid(String nameOrUid) {
        if (nameOrUid == null) {
            return null;
        }
        if (groupsByUid.containsKey(nameOrUid)) {
            return nameOrUid;
        }
        return groupUidByName.get(nameOrUid);
    }

    private Group resolveGroup(String nameOrUid) {
        String uid = resolveGroupUid(nameOrUid);
        return uid != null ? groupsByUid.get(uid) : null;
    }

    private String getActiveChatLabel() {
        if (activeChatUid == null) {
            return null;
        }
        if (contactNameByUid.containsKey(activeChatUid)) {
            return contactNameByUid.get(activeChatUid);
        }
        return groupNameByUid.getOrDefault(activeChatUid, activeChatUid);
    }

    private void recordEntry(String conversationUid, ChatEntry entry) {
        List<ChatEntry> entries = chatHistory.computeIfAbsent(conversationUid, k -> new ArrayList<>());
        entries.add(entry);
        entries.sort(Comparator.comparing(ChatEntry::timestamp));
    }

    // --- Chat enter / exit / history ---

    public String enterChat(String target) throws Exception {
        String contactUid = resolveContactUid(target);
        String groupUid = resolveGroupUid(target);
        if (contactUid == null && groupUid == null) {
            return null;
        }
        this.activeChatUid = (contactUid != null) ? contactUid : groupUid;

        // Fetch any newly arrived messages first
        receive(this.activeChatUid);

        return formatHistory(this.activeChatUid);
    }

    public void exitChat() {
        this.activeChatUid = null;
    }

    public String formatHistory(String target) {
        String uid = resolveContactUid(target);
        if (uid == null) {
            uid = resolveGroupUid(target);
        }
        if (uid == null) {
            return null;
        }
        List<ChatEntry> entries = chatHistory.getOrDefault(uid, List.of());
        if (entries.isEmpty()) {
            return "(No messages yet)";
        }
        List<ChatEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing(ChatEntry::timestamp));

        StringBuilder sb = new StringBuilder();
        for (ChatEntry entry : sorted) {
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            sb.append(entry.format(TIME_FORMATTER));
        }
        return sb.toString();
    }

    // --- Sending ---

    public int send(String target, IMessage message) throws IOException {
        if (resolveContact(target) == null) {
            return sendGroup(target, message);
        }
        return sendContact(target, message);
    }

    public int sendGroup(String groupIdentifier, IMessage message) throws IOException {
        if (message == null || groupIdentifier == null || groupIdentifier.isBlank()) {
            return StatusCode.INVALID_ARGUMENT.code();
        }

        String groupUid = resolveGroupUid(groupIdentifier);
        Group group = groupUid != null ? groupsByUid.get(groupUid) : null;
        if (group == null) {
            return StatusCode.NOT_FOUND.code();
        }

        int status = writeEncryptedPayload(
                group.getPersonalInfo().getIdx(),
                group.getPersonalInfo().getTag(),
                group.getPersonalInfo().getK(),
                group.countMembers() - 1,
                message,
                (nextIdx, nextTag, nextKey) -> {
                    group.getPersonalInfo().setIdx(nextIdx);
                    group.getPersonalInfo().setTag(nextTag);
                    group.getPersonalInfo().setK(nextKey);
                }
        );

        if (status == StatusCode.OK.code() && message instanceof TextMessage tm) {
            String gName = groupNameByUid.getOrDefault(groupUid, groupIdentifier);
            ChatEntry entry = new ChatEntry(tm.getTimestamp(), this.name, gName, tm.getContent());
            recordEntry(groupUid, entry);
        }

        return status;
    }

    public int sendContact(String contactIdentifier, IMessage message) throws IOException {
        if (message == null || contactIdentifier == null || contactIdentifier.isBlank()) {
            return StatusCode.INVALID_ARGUMENT.code();
        }

        String contactUid = resolveContactUid(contactIdentifier);
        KeyStore ks = contactUid != null ? contactsByUid.get(contactUid) : null;
        if (ks == null) {
            return StatusCode.NOT_FOUND.code();
        }

        int status = writeEncryptedPayload(
                ks.getIdx_ab(),
                ks.getTag_ab(),
                ks.getK_ab(),
                1,
                message,
                (nextIdx, nextTag, nextKey) -> {
                    ks.setIdx_ab(nextIdx);
                    ks.setTag_ab(nextTag);
                    ks.setK_ab(nextKey);
                }
        );

        if (status == StatusCode.OK.code() && message instanceof TextMessage tm) {
            ChatEntry entry = new ChatEntry(tm.getTimestamp(), this.name, null, tm.getContent());
            recordEntry(contactUid, entry);
        }

        return status;
    }

    @FunctionalInterface
    private interface ChannelUpdater {
        void update(int nextIdx, byte[] nextTag, SecretKey nextKey);
    }

    private int writeEncryptedPayload(
            int currentIdx,
            byte[] currentTag,
            SecretKey currentKey,
            int readCount,
            IMessage message,
            ChannelUpdater updater
    ) throws IOException {
        int idx_n = Crypto.generateRandomInt(n);
        byte[] tag_n = Crypto.generateRandomTag();
        byte[] mBytes = SerializationUtils.toByteArray(message);

        byte[] plain = ByteBuffer
                .allocate(mBytes.length + Integer.BYTES + TAG_BYTES)
                .put(mBytes)
                .putInt(idx_n)
                .put(tag_n)
                .array();

        byte[] u = Crypto.encrypt(currentKey, plain);
        byte[] hashedTag = Crypto.hashTag(currentTag);

        try {
            int status = serverFor(currentIdx).write(currentIdx, u, hashedTag, readCount);
            if (status != 0) {
                return StatusCode.SERVER_ERROR.code();
            }
        } catch (RemoteException e) {
            e.printStackTrace();
            return StatusCode.SERVER_ERROR.code();
        }

        updater.update(idx_n, tag_n, Crypto.deriveKey(currentKey));
        return StatusCode.OK.code();
    }

    // --- Message handling ---

    private String handleControlMessage(IMessage message) throws IOException {
        if (message instanceof AddMemberMessage m) {
            String groupname = m.getGroupname();
            Group group = resolveGroup(groupname);
            if (group == null) {
                return "Received AddMember for unknown group " + groupname;
            }

            group.addMember(m.getMemberContactInfo());

            IMessage acceptMsg = new AcceptMessage(groupname, m.getMemberName(), group.getPersonalInfo());
            int sendStatus = sendGroup(groupname, acceptMsg);
            if (sendStatus != StatusCode.OK.code()) {
                return "Failed to send acceptance for member " + m.getMemberName() + " in group " + groupname;
            }
            return "Sent acceptance for member " + m.getMemberName() + " in group " + groupname;

        } else if (message instanceof AcceptMessage m) {
            Group group = resolveGroup(m.getGroupname());
            if (group == null) {
                return "Received acceptance for unknown group " + m.getGroupname();
            }

            if (!group.getCoordinatorName().equals(name)) {
                return "Acceptance of member " + m.getInviteName() + ", but I am not the coordinator of this group";
            }

            Coordinator coordinator = group.getCoordinator();
            if (coordinator == null || !m.getInviteName().equals(coordinator.getInviteName())) {
                return "Received acceptance of member " + m.getInviteName() + ", but member is not currently being invited";
            }

            boolean allAccepted = coordinator.addAcceptanceAllReceived(m.getMemberContactInfo());
            if (allAccepted) {
                IMessage inviteMsg = new InviteMessage(m.getGroupname(), coordinator.getInviteGroup());
                sendContact(m.getInviteName(), inviteMsg);

                startNextQueuedInvite(m.getGroupname(), group);
                return "Accepted entering of member " + m.getInviteName() + " into group " + m.getGroupname();
            }

            return "Acceptance received from " + m.getMemberContactInfo().getName()
                    + " (" + coordinator.getCurrentAccepts() + "/" + coordinator.getRequiredAccepts() + ")";

        } else if (message instanceof InviteMessage m) {
            Group invitedGroup = m.getGroup();
            String uid = UUID.randomUUID().toString();
            groupsByUid.put(uid, invitedGroup);
            groupUidByName.put(m.getGroupname(), uid);
            groupNameByUid.put(uid, m.getGroupname());

            return "Received invite to group " + m.getGroupname();

        } else if (message instanceof LeaveGroupChatMessage m) {
            Group group = resolveGroup(m.getGroupname());
            if (group == null) {
                return "Received leave for unknown group " + m.getGroupname();
            }
            group.getMembers().remove(m.getMemberName());
            return "Received leave of member " + m.getMemberName() + " from group " + m.getGroupname();

        } else {
            throw new RuntimeException("Message type is not recognized: " + message.getClass().getName());
        }
    }

    // --- Receiving (follows full chain until no new messages) ---

    public String receive(String target) throws Exception {
        if (resolveContact(target) == null) {
            return receiveGroup(target);
        }
        return receiveContact(target);
    }

    public String receiveContact(String contactIdentifier) throws IOException, ClassNotFoundException {
        String contactUid = resolveContactUid(contactIdentifier);
        KeyStore ks = contactUid != null ? contactsByUid.get(contactUid) : null;
        if (ks == null) {
            return null;
        }

        String senderName = contactNameByUid.getOrDefault(contactUid, contactIdentifier);
        List<ChatEntry> receivedEntries = new ArrayList<>();
        List<String> systemNotices = new ArrayList<>();

        // Follow the entire message chain until get() returns null
        while (true) {
            byte[] u;
            try {
                u = serverFor(ks.getIdx_ba()).get(ks.getIdx_ba(), ks.getTag_ba());
            } catch (Exception e) {
                e.printStackTrace();
                break;
            }

            if (u == null) {
                break;
            }

            byte[] r = Crypto.decrypt(ks.getK_ba(), u);
            int mLen = r.length - Integer.BYTES - TAG_BYTES;
            if (mLen < 0) {
                throw new IllegalStateException("Decrypted payload is shorter than expected header");
            }

            ByteBuffer buf = ByteBuffer.wrap(r);
            byte[] mBytes = new byte[mLen];
            buf.get(mBytes);

            IMessage message = (IMessage) SerializationUtils.fromByteArray(mBytes);

            int idx_n = buf.getInt();
            byte[] tag_n = new byte[TAG_BYTES];
            buf.get(tag_n);

            ks.setIdx_ba(idx_n);
            ks.setTag_ba(tag_n);
            ks.setK_ba(Crypto.deriveKey(ks.getK_ba()));

            if (message instanceof TextMessage tm) {
                ChatEntry entry = new ChatEntry(tm.getTimestamp(), senderName, null, tm.getContent());
                receivedEntries.add(entry);
                recordEntry(contactUid, entry);
            } else {
                systemNotices.add(handleControlMessage(message));
            }
        }

        if (receivedEntries.isEmpty() && systemNotices.isEmpty()) {
            return null;
        }

        receivedEntries.sort(Comparator.comparing(ChatEntry::timestamp));

        List<String> output = new ArrayList<>();
        for (ChatEntry entry : receivedEntries) {
            output.add(entry.format(TIME_FORMATTER));
        }
        output.addAll(systemNotices);
        return String.join("\n", output);
    }

    public String receiveGroup(String groupIdentifier) throws IOException, ClassNotFoundException {
        String groupUid = resolveGroupUid(groupIdentifier);
        Group group = groupUid != null ? groupsByUid.get(groupUid) : null;
        if (group == null) {
            return null;
        }

        String gName = groupNameByUid.getOrDefault(groupUid, groupIdentifier);
        List<ChatEntry> receivedEntries = new ArrayList<>();
        List<String> systemNotices = new ArrayList<>();

        // Keep polling until no member channel yields any new message
        boolean progress;
        do {
            progress = false;
            for (ContactInfo memberContact : new ArrayList<>(group.getMembers().values())) {
                while (true) {
                    byte[] u;
                    try {
                        u = serverFor(memberContact.getIdx()).get(memberContact.getIdx(), memberContact.getTag());
                    } catch (Exception e) {
                        e.printStackTrace();
                        break;
                    }

                    if (u == null) {
                        break;
                    }

                    progress = true;

                    byte[] r = Crypto.decrypt(memberContact.getK(), u);
                    int mLen = r.length - Integer.BYTES - TAG_BYTES;
                    if (mLen < 0) {
                        throw new IllegalStateException("Decrypted payload is shorter than expected header");
                    }

                    ByteBuffer buf = ByteBuffer.wrap(r);
                    byte[] mBytes = new byte[mLen];
                    buf.get(mBytes);

                    IMessage message = (IMessage) SerializationUtils.fromByteArray(mBytes);

                    int idx_n = buf.getInt();
                    byte[] tag_n = new byte[TAG_BYTES];
                    buf.get(tag_n);

                    memberContact.setIdx(idx_n);
                    memberContact.setTag(tag_n);
                    memberContact.setK(Crypto.deriveKey(memberContact.getK()));

                    if (message instanceof TextMessage tm) {
                        ChatEntry entry = new ChatEntry(tm.getTimestamp(), memberContact.getName(), gName, tm.getContent());
                        receivedEntries.add(entry);
                        recordEntry(groupUid, entry);
                    } else {
                        systemNotices.add(handleControlMessage(message));
                    }
                }
            }
        } while (progress);

        if (receivedEntries.isEmpty() && systemNotices.isEmpty()) {
            return null;
        }

        // Order all collected group messages chronologically by their timestamp
        receivedEntries.sort(Comparator.comparing(ChatEntry::timestamp));

        List<String> output = new ArrayList<>();
        for (ChatEntry entry : receivedEntries) {
            output.add(entry.format(TIME_FORMATTER));
        }
        output.addAll(systemNotices);
        return String.join("\n", output);
    }

    // --- Contacts & Groups ---

    public int addContact(String contactName, KeyStore keyStore) {
        if (contactName == null || contactName.isBlank() || keyStore == null) {
            return StatusCode.INVALID_ARGUMENT.code();
        }
        if (contactUidByName.containsKey(contactName)) {
            return StatusCode.ALREADY_EXISTS.code();
        }

        String contactUid = UUID.randomUUID().toString();
        contactsByUid.put(contactUid, keyStore);
        contactUidByName.put(contactName, contactUid);
        contactNameByUid.put(contactUid, contactName);

        return StatusCode.OK.code();
    }

    public String doBump(IBump bump) throws RemoteException {
        SecretKey myKey = Crypto.generateSymmetricKey();
        int myIdx = Crypto.generateRandomInt(n);
        byte[] myTag = Crypto.generateRandomTag();

        ContactInfo myContact = new ContactInfo(name, UID, myKey, myIdx, myTag);
        ContactInfo remoteContact = bump.exchange(myContact);

        if (resolveContact(remoteContact.getName()) == null) {
            KeyStore ks = new KeyStore(myContact, remoteContact);
            addContact(remoteContact.getName(), ks);
            return remoteContact.getName();
        }

        return null;
    }

    private void createGroup(String groupName) {
        SecretKey myKey = Crypto.generateSymmetricKey();
        int idx_n = Crypto.generateRandomInt(n);
        byte[] tag_n = Crypto.generateRandomTag();

        ContactInfo myOutChannel = new ContactInfo(this.name, this.UID, myKey, idx_n, tag_n);
        Group group = new Group(groupName, myOutChannel, this.name);
        Coordinator coordinator = new Coordinator();
        group.setCoordinator(coordinator);

        String groupUid = UUID.randomUUID().toString();
        groupsByUid.put(groupUid, group);
        groupUidByName.put(groupName, groupUid);
        groupNameByUid.put(groupUid, groupName);
    }

    public int leaveGroup(String groupIdentifier) throws IOException {
        String groupUid = resolveGroupUid(groupIdentifier);
        Group group = groupUid != null ? groupsByUid.get(groupUid) : null;
        if (group == null) {
            return StatusCode.NOT_FOUND.code();
        }

        if (group.countMembers() > 1) {
            IMessage leaveMsg = new LeaveGroupChatMessage(groupIdentifier, this.name);
            int res = sendGroup(groupIdentifier, leaveMsg);
            if (res != StatusCode.OK.code()) {
                return res;
            }
        }

        groupsByUid.remove(groupUid);
        groupUidByName.values().removeIf(uid -> uid.equals(groupUid));
        groupNameByUid.remove(groupUid);
        chatHistory.remove(groupUid);

        if (groupUid.equals(activeChatUid)) {
            exitChat();
        }

        return StatusCode.OK.code();
    }

    private String status(String invitee, String groupIdentifier) {
        Group group = resolveGroup(groupIdentifier);
        if (group == null) {
            return "Group does not exist";
        }
        if (!group.getCoordinatorName().equals(name)) {
            return null;
        }

        Coordinator coordinator = group.getCoordinator();
        if (invitee.equals(coordinator.getInviteName())) {
            boolean done = coordinator.getStatus();
            int required = coordinator.getRequiredAccepts();
            int current = coordinator.getCurrentAccepts();
            return done ? "The invite was accepted" : "Currently " + current + "/" + required + " have accepted";
        }
        if (coordinator.isQueued(invitee)) {
            return "Invite is queued (waiting for " + coordinator.getInviteName() + ")";
        }
        return "Invitee does not have an active or queued invite pending";
    }

    private int invite(String contactIdentifier, String groupIdentifier) throws IOException {
        Group group = resolveGroup(groupIdentifier);
        if (group == null) {
            return StatusCode.NOT_FOUND.code();
        }
        if (!group.getCoordinatorName().equals(name)) {
            return StatusCode.NOT_COORDINATOR.code();
        }
        if (resolveContact(contactIdentifier) == null) {
            return StatusCode.NOT_FOUND.code();
        }

        Coordinator coordinator = group.getCoordinator();

        SecretKey key = Crypto.generateSymmetricKey();
        int idx = Crypto.generateRandomInt(n);
        byte[] tag = Crypto.generateRandomTag();
        ContactInfo inviteOutChannel = new ContactInfo(contactIdentifier, key, idx, tag);

        if (!coordinator.getStatus()) {
            coordinator.queueInvite(contactIdentifier, inviteOutChannel);
            return StatusCode.OK.code();
        }

        startInviteProcess(groupIdentifier, group, contactIdentifier, inviteOutChannel);
        return StatusCode.OK.code();
    }

    private void startInviteProcess(
            String groupIdentifier,
            Group group,
            String contactIdentifier,
            ContactInfo inviteOutChannel
    ) throws IOException {
        Coordinator coordinator = group.getCoordinator();
        int requiredAccepts = group.countMembers();
        Group inviteGroup = group.createSendableGroup(inviteOutChannel);

        coordinator.invite(contactIdentifier, inviteGroup, requiredAccepts);

        AcceptMessage selfAccept = new AcceptMessage(groupIdentifier, contactIdentifier, group.getPersonalInfo());
        handleControlMessage(selfAccept);

        if (requiredAccepts > 1) {
            IMessage addMsg = new AddMemberMessage(groupIdentifier, contactIdentifier, inviteOutChannel);
            sendGroup(groupIdentifier, addMsg);
        }

        group.addMember(inviteOutChannel);
    }

    private void startNextQueuedInvite(String groupIdentifier, Group group) throws IOException {
        Coordinator coordinator = group.getCoordinator();
        Coordinator.QueuedInvite next = coordinator.pollNextInvite();
        if (next != null) {
            startInviteProcess(groupIdentifier, group, next.contactName(), next.inviteOutChannel());
        }
    }

    // --- CLI / TUI ---

    private void console(Scanner scanner, IBump bump) throws Exception {
        System.out.println(
                """
                Commands:
                    enter <contact/group>
                    back
                    history [contact/group]
                    send <contact/group> <message>   (or: send <message> inside a chat)
                    receive [contact/group]          (optional target when inside a chat)
                    bump
                    group <groupname>
                    invite <contact> <groupname>
                    status <contact> <groupname>
                    leave <groupname>
                    exit
                """
        );
        while (scanner.hasNextLine()) {
            String activeLabel = getActiveChatLabel();
            String prompt = activeLabel != null ? "[" + activeLabel + "] > " : "> ";
            System.out.print(prompt);

            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.equalsIgnoreCase("exit")) {
                break;
            }

            if (line.startsWith("enter ")) {
                String[] parts = line.split("\\s+", 2);
                if (parts.length < 2) {
                    System.out.println("Usage: enter <contact/group>");
                    continue;
                }
                String historyView = enterChat(parts[1]);
                if (historyView == null) {
                    System.out.println("Unknown contact or group: " + parts[1]);
                    continue;
                }
                System.out.println("=== Chat: " + getActiveChatLabel() + " ===");
                System.out.println(historyView);

            } else if (line.equalsIgnoreCase("back")) {
                if (activeChatUid == null) {
                    System.out.println("Not currently in a chat.");
                } else {
                    System.out.println("Exited chat: " + getActiveChatLabel());
                    exitChat();
                }

            } else if (line.equals("history") || line.startsWith("history ")) {
                String[] parts = line.split("\\s+", 2);
                String target = parts.length == 2 ? parts[1] : activeChatUid;
                if (target == null) {
                    System.out.println("Usage: history <contact/group>");
                    continue;
                }
                String historyView = formatHistory(target);
                System.out.println(historyView != null ? historyView : "Unknown contact or group: " + target);

            } else if (line.startsWith("send ")) {
                String target;
                String content;
                if (activeChatUid != null) {
                    target = activeChatUid;
                    content = line.substring(5).trim();
                } else {
                    String[] parts = line.split("\\s+", 3);
                    if (parts.length < 3) {
                        System.out.println("Usage: send <contact/group> <message>");
                        continue;
                    }
                    target = parts[1];
                    content = parts[2];
                }
                TextMessage tm = new TextMessage(content);
                int res = send(target, tm);
                if (res == StatusCode.OK.code()) {
                    String gName = groupNameByUid.get(resolveGroupUid(target));
                    ChatEntry sentEntry = new ChatEntry(tm.getTimestamp(), this.name, gName, tm.getContent());
                    System.out.println(sentEntry.format(TIME_FORMATTER));
                } else {
                    System.out.println("Send error (code " + res + ")");
                }

            } else if (line.equals("receive") || line.startsWith("receive ")) {
                String[] parts = line.split("\\s+", 2);
                String target = parts.length == 2 ? parts[1] : activeChatUid;
                if (target == null) {
                    System.out.println("Usage: receive <contact/group>");
                    continue;
                }
                String msg = receive(target);
                System.out.println(msg != null ? msg : "No new message");

            } else if (line.startsWith("group ")) {
                String[] parts = line.split("\\s+", 2);
                if (parts.length < 2) {
                    System.out.println("Usage: group <groupname>");
                    continue;
                }
                createGroup(parts[1]);
                System.out.println("Created group: " + parts[1]);

            } else if (line.startsWith("invite ")) {
                String[] parts = line.split("\\s+", 3);
                if (parts.length < 3) {
                    System.out.println("Usage: invite <contact> <groupname>");
                    continue;
                }
                int res = invite(parts[1], parts[2]);
                if (res == StatusCode.OK.code()) {
                    System.out.println("Invited (or queued): " + parts[1] + " to: " + parts[2]);
                } else {
                    System.out.println("Invite failed with code: " + res);
                }

            } else if (line.startsWith("status ")) {
                String[] parts = line.split("\\s+", 3);
                if (parts.length < 3) {
                    System.out.println("Usage: status <contact> <groupname>");
                    continue;
                }
                String status = status(parts[1], parts[2]);
                System.out.println("Status: " + parts[1] + " into: " + parts[2] + " is " + status);

            } else if (line.startsWith("leave ")) {
                String[] parts = line.split("\\s+", 2);
                if (parts.length < 2) {
                    System.out.println("Usage: leave <groupname>");
                    continue;
                }
                int res = leaveGroup(parts[1]);
                System.out.println(res == StatusCode.OK.code()
                        ? "Left group: " + parts[1]
                        : "Leave failed with code: " + res);

            } else if (line.startsWith("bump")) {
                String newContact = doBump(bump);
                if (newContact == null) {
                    System.out.println("Contact already exists.");
                } else {
                    System.out.println("Made contact to " + newContact);
                }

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
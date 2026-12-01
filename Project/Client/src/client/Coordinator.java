package client;

import bump.ContactInfo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

public class Coordinator {
    public record QueuedInvite(String contactName, ContactInfo inviteOutChannel) {}

    private boolean inviteStatus;
    private int requiredAccepts;
    private String inviteName;
    private Group inviteGroup;
    private final Set<String> acceptedBy = new HashSet<>();
    private final Deque<QueuedInvite> inviteQueue = new ArrayDeque<>();

    public Coordinator() {
        inviteStatus = true;
    }

    public void queueInvite(String contactName, ContactInfo inviteOutChannel) {
        inviteQueue.addLast(new QueuedInvite(contactName, inviteOutChannel));
    }

    public QueuedInvite pollNextInvite() {
        return inviteQueue.pollFirst();
    }

    public boolean isQueued(String contactName) {
        return inviteQueue.stream().anyMatch(q -> q.contactName().equals(contactName));
    }

    public void invite(String inviteName, Group group, int requiredAccepts) {
        if (!inviteStatus) {
            throw new RuntimeException("Cannot invite while other member is being invited");
        }
        this.inviteName = inviteName;
        this.inviteGroup = group;
        this.requiredAccepts = requiredAccepts;
        this.acceptedBy.clear();
        this.inviteStatus = false;
    }

    public boolean addAcceptanceAllReceived(ContactInfo contactInfo) {
        if (!acceptedBy.add(contactInfo.getName())) {
            return false;
        }

        inviteGroup.addMember(contactInfo);

        if (acceptedBy.size() >= requiredAccepts) {
            inviteStatus = true;
            return true;
        }

        return false;
    }

    public boolean getStatus() {
        return inviteStatus;
    }

    public int getRequiredAccepts() {
        return requiredAccepts;
    }

    public String getInviteName() {
        return inviteName;
    }

    public int getCurrentAccepts() {
        return acceptedBy.size();
    }

    public Group getInviteGroup() {
        return inviteGroup;
    }
}
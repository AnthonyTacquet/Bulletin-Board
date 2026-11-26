package client;

import bump.ContactInfo;

import java.util.HashMap;

public class Coordinator {
    // MAINTAIN A LIST OF INVITES AND STATUSES
    private boolean inviteStatus; // True if can send invite, false if current invite still active
    private int requiredAccepts;
    private String inviteName;
    private Group inviteGroup;

    public Coordinator() {
        inviteStatus = true;
    }

    public void invite(String inviteName, Group group, int requiredAccepts) {
        if (!inviteStatus)
            throw new RuntimeException("Cannot invite while other member is being invited");
        this.inviteName = inviteName;
        this.inviteGroup = group;
        this.requiredAccepts = requiredAccepts;
        this.inviteStatus = false;
    }

    public boolean addAcceptanceAllReceived(ContactInfo contactInfo) {
        inviteGroup.addMember(contactInfo);

        if (inviteGroup.countMembers() == requiredAccepts) {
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
        return inviteGroup.countMembers();
    }

    public Group getInviteGroup() {
        return inviteGroup;
    }
}

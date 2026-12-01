package client.messages;

import bump.ContactInfo;

// Use UID of request message to indicate what the acceptance indicates
public class AcceptMessage implements IMessage {
    String groupname;
    String inviteName;
    ContactInfo memberContactInfo;

    public AcceptMessage(String groupname, String inviteName, ContactInfo memberContactInfo) {
        this.groupname = groupname;
        this.inviteName = inviteName;
        this.memberContactInfo = memberContactInfo;
    }

    public String getGroupname() {
        return groupname;
    }

    public void setGroupname(String groupname) {
        this.groupname = groupname;
    }

    public String getInviteName() {
        return inviteName;
    }

    public void setInviteName(String inviteName) {
        this.inviteName = inviteName;
    }

    public ContactInfo getMemberContactInfo() {
        return memberContactInfo;
    }

    public void setMemberContactInfo(ContactInfo memberContactInfo) {
        this.memberContactInfo = memberContactInfo;
    }
}

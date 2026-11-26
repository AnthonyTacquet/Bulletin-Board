package client.messages;

import bump.ContactInfo;

// client.Coordinator sends this message to each member
public class AddMemberMessage implements IMessage {
    String groupname;
    String memberName;
    ContactInfo memberContactInfo;

    public AddMemberMessage(String groupname, String memberName, ContactInfo memberContactInfo) {
        this.groupname = groupname;
        this.memberName = memberName;
        this.memberContactInfo = memberContactInfo;
    }

    public String getGroupname() {
        return groupname;
    }

    public void setGroupname(String groupname) {
        this.groupname = groupname;
    }

    public String getMemberName() {
        return memberName;
    }

    public void setMemberName(String memberName) {
        this.memberName = memberName;
    }

    public ContactInfo getMemberContactInfo() {
        return memberContactInfo;
    }

    public void setMemberContactInfo(ContactInfo memberContactInfo) {
        this.memberContactInfo = memberContactInfo;
    }
}

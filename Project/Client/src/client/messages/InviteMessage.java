package client.messages;
import client.Group;

import java.util.UUID;

public class InviteMessage implements IMessage {
    private String groupname;
    private Group group;
    private String UID;

    public InviteMessage(String groupname, Group group) {
        this.groupname = groupname;
        this.group = group;
        this.UID = UUID.randomUUID().toString();
    }

    public String getGroupname() {
        return groupname;
    }

    public void setGroupname(String groupname) {
        this.groupname = groupname;
    }

    public Group getGroup() {
        return group;
    }

    public void setGroup(Group group) {
        this.group = group;
    }

    public String getUID() {
        return UID;
    }

    public void setUID(String UID) {
        this.UID = UID;
    }
}

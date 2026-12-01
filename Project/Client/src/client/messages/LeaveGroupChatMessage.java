package client.messages;

public class LeaveGroupChatMessage implements IMessage {
    private final String groupname;
    private final String memberName;

    public LeaveGroupChatMessage(String groupname, String memberName) {
        this.groupname = groupname;
        this.memberName = memberName;
    }

    public String getGroupname() {
        return groupname;
    }

    public String getMemberName() {
        return memberName;
    }
}
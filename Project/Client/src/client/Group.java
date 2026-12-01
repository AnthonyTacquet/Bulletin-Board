package client;

import bump.ContactInfo;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class Group implements Serializable {
    private final String name;
    private final String UID;
    private final ContactInfo personalInfo;
    private final String coordinatorName;
    private HashMap<String, ContactInfo> members;
    private Coordinator coordinator;

    public Group(String name, ContactInfo personalInfo, String coordinatorName) {
        this.name = name;
        this.UID = UUID.randomUUID().toString();
        this.personalInfo = personalInfo;
        this.coordinatorName = coordinatorName;
        this.members = new HashMap<>();
        this.coordinator = null;
    }

    public Group(String name, String UID, ContactInfo personalInfo, String coordinatorName) {
        this.name = name;
        this.UID = UID;
        this.personalInfo = personalInfo;
        this.coordinatorName = coordinatorName;
        this.members = new HashMap<>();
        this.coordinator = null;
    }

    public Coordinator getCoordinator() {
        return coordinator;
    }

    public void setCoordinator(Coordinator coordinator) {
        this.coordinator = coordinator;
    }

    public void addMember(ContactInfo contactInfo) {
        this.members.put(contactInfo.getName(), contactInfo);
    }

    public void setMembers(HashMap<String, ContactInfo> members) {
        this.members = members;
    }

    public int countMembers() {
        return members.size() + 1; // Also count yourself
    }

    public String getCoordinatorName() {
        return coordinatorName;
    }

    public ContactInfo getPersonalInfo() {
        return personalInfo;
    }

    public HashMap<String, ContactInfo> getCloneMembers() {
        HashMap<String, ContactInfo> newMap = new HashMap<>();
        for (Map.Entry<String, ContactInfo> entry : members.entrySet()) {
            newMap.put(new String(entry.getKey()), new ContactInfo(entry.getValue()));
        }
        return newMap;
    }

    public HashMap<String, ContactInfo> getMembers() {
        return members;
    }

    public Group createSendableGroup(ContactInfo contactInfo) {
        return new Group(name, UID, contactInfo, coordinatorName);
    }
}

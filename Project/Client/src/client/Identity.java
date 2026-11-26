package client;

import java.util.UUID;

public class Identity {
    private final String name;
    private final String UID;

    public Identity(String name) {
        this.name = name;
        this.UID = UUID.randomUUID().toString();
    }
}

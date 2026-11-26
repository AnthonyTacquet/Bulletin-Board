package client.messages;

import java.io.*;
import java.time.Instant;
import java.util.UUID;

public class TextMessage implements IMessage {

    private final Instant timestamp;
    private final String UID;
    private final String content;

    public TextMessage(String content) {
        this.timestamp = Instant.now();
        this.UID = UUID.randomUUID().toString();
        this.content = content;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getUID() {
        return UID;
    }

    public String getContent() {
        return content;
    }
}
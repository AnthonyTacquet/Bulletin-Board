package org.example;

import java.util.HashMap;

public class Client {
    // Has for each contact 2 keys, 2 idx's and 2 tags
    final private int l;
    private HashMap<String, KeyStore> contacts;

    // Security parameter
    public Client(int l) {
        this.l = l;
        this.contacts = new HashMap<>();
    }

    public void send(String contact, String m) {
        // Choose next idx
        int idx_n = generateNewIdx();
        String tag_n = generateNewTag();

        String u = m + idx_n + tag_n;

        // Choose next tag (use the hash function)

        // Call the write(idx_ab, u, tag_ab) using current idx and current tag values

        // Overwrite idx_ab and tag_ab for idx_n and tag_n

        // Generate new symmetric key
    }

    public String receive(String contact) {
        // Call the get(idx, tag)
        String u = null;

        // Check if new message
        if (u != null) {
            String r = null; // Call decrypt using Kab of u

            // Split r, r contains m, idx_n and tag_n

            // Overwrite idx_ab with idx_n and tag_ab with tag_n

            // Generate new symmetric key

            return "Should return m part of r";
        }

        return null;
    }

    private int addContact(String name, KeyStore keyStore) {
        // TODO: return 0 if failed (maybe duplicate name or something else)
        
        this.contacts.put(name, keyStore);

        return 1;
    }

    // TODO: String is temporary, should be Hash Object of some kind
    private String generateNewTag() {
        return null;
    }

    private int generateNewIdx() {
        return 0;
    }
}

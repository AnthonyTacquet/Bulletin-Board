package org.example;

import java.security.Key;

public class Main {
    static void main() {
        // TODO: is persistence required? If yes maybe we should store tag, id and secretkey for each user in a crypto keystore
        int n = 2;

        Client client1 = new Client(n);
        Client client2 = new Client(n);

        // Create contact for both
        KeyStore ks1 = KeyStore.generateRandom(n);
        KeyStore ks2 = KeyStore.generateInverse(ks1);

        client1.addContact("Alice", ks1);
        client2.addContact("Bob", ks2);


        // TODO do some tests, the tests wont work until they are connected to the same server, can be object atm but should be rmi later on
    }
}

package org.example;

import java.util.ArrayList;
import java.util.List;

public class Server {
    public record Cell(String ciphertext, String tag) {}

    private final int n;
    private List<List<Cell>> cells;

    // n is the numer of cells, this remains contant
    public Server(int n) {
        this.n = n;
        this.cells = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            this.cells.add(new ArrayList<>());
        }
    }

    // idx index of the cell, u is the ciphertext, tag is a hash
    // TODO: temporary return 0 if fails and 1 if succeeds
    public int write(int idx, String u, String tag) {
        if (idx > n || idx < 0)
            return 0;

        cells.get(idx).add(new Cell(u, tag));
        return 1;
    }

    // TODO: temporary returns String as result and null if failed
    public String get(int idx, String tag) {
        if (idx > n || idx < 0)
            return null;

        // Return null if no message with corresponding tag

        // Return message and remove cell if there is a cell with corresponding tag

        return null;
    }

}

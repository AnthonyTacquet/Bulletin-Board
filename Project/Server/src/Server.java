import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;

public class Server extends UnicastRemoteObject implements IServer {
    public record Cell(byte[] ciphertext, byte[] tag) {}

    private final int n;
    private List<List<Cell>> cells;

    // n is the numer of cells, this remains contant
    public Server(int n) throws RemoteException {
        this.n = n;
        this.cells = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            this.cells.add(new ArrayList<>());
        }
    }

    // idx index of the cell, u is the ciphertext, tag is a hash
    // TODO: temporary return 1 if fails and 0 if succeeds
    @Override
    public int write(int idx, byte[] u, byte[] tag) throws RemoteException {
        if (idx > n || idx < 0)
            return 1;

        cells.get(idx).add(new Cell(u, tag));
        return 0;
    }

    // TODO: temporary returns String as result and null if failed
    @Override
    public byte[] get(int idx, byte[] tag) throws RemoteException  {
        if (idx > n || idx < 0)
            return null;

        // Return null if no message with corresponding tag

        // Return message and remove cell if there is a cell with corresponding tag

        return null;
    }

}

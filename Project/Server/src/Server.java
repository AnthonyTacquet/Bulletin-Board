import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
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

    // try SHA-256 hash algorithm
    private byte[] hashTag(byte[] tag) throws RemoteException {
        if (tag == null){
            return  null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(tag);
        } catch (NoSuchAlgorithmException e) {
            throw new RemoteException("Hash algoritme SHA-256 not available", e);
        }
    }

    // idx: index of the cell
    // u: ciphertext
    // tag: tag of previous tag
    @Override
    public int write(int idx, byte[] u, byte[] tag) throws RemoteException {
        if (idx < 0 || idx >= n || u == null || tag == null) {
            return 1;
        }

        List<Cell> bucket = cells.get(idx);
        synchronized (bucket) {
            bucket.add(new Cell(
                Arrays.copyOf(u, u.length),
                Arrays.copyOf(tag, tag.length)
            ));
        }
        return 0;
    }

    // idx: index of the cell
    // tag: unhashed tag secret used to derive the stored hash
    @Override
    public byte[] get(int idx, byte[] tag) throws RemoteException  {
        if (idx < 0 || idx >= n || tag == null){
            return null;
        }
        
        byte[] expectedHash = hashTag(tag);
        List<Cell> bucket = cells.get(idx);

        synchronized (bucket) {
            Iterator<Cell> iterator = bucket.iterator();
            while (iterator.hasNext()) {
                Cell cell = iterator.next();
                if (Arrays.equals(cell.tag, expectedHash)) {
                    iterator.remove();
                    return cell.ciphertext();
                }
            }
        }
        return null;
    }
}

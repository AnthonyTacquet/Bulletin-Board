package server;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class Server extends UnicastRemoteObject implements IServer {
    private final int n;
    private final int partition;
    private final int partitionCount;
    private final Map<Integer, List<Cell>> cells = new HashMap<>();

    // Each server stores only the cells assigned to its partition.
    public Server(int n, int partition, int partitionCount) throws RemoteException {
        super(Integer.getInteger("board.objectPort", 0));
        if (n <= 0 || partitionCount <= 0 || partition < 0 || partition >= partitionCount) {
            throw new IllegalArgumentException("Invalid cell or partition configuration");
        }
        this.n = n;
        this.partition = partition;
        this.partitionCount = partitionCount;
        for (int idx = partition; idx < n; idx += partitionCount) {
            cells.put(idx, new ArrayList<>());
        }
    }

    @Override
    public int partition() {
        return partition;
    }

    @Override
    public int partitionCount() {
        return partitionCount;
    }

    @Override
    public int cellCount() {
        return n;
    }

    // try SHA-256 hash algorithm
    private byte[] hashTag(byte[] tag) throws RemoteException {
        if (tag == null){
            return  null;
        }
        return Crypto.hashTag(tag);
    }

    // idx: index of the cell
    // u: ciphertext
    // tag: tag of previous tag
    @Override
    public int write(int idx, byte[] u, byte[] tag, int lifetime) throws RemoteException {
        if (idx < 0 || idx >= n || u == null || tag == null) {
            return 1;
        }

        if (lifetime == 0)
            return 0;

        List<Cell> bucket = bucketFor(idx);
        if (bucket == null) {
            return 1;
        }
        synchronized (bucket) {
            bucket.add(new Cell(
                Arrays.copyOf(u, u.length),
                Arrays.copyOf(tag, tag.length),
                lifetime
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
        List<Cell> bucket = bucketFor(idx);
        if (bucket == null) {
            return null;
        }

        synchronized (bucket) {
            Iterator<Cell> iterator = bucket.iterator();
            while (iterator.hasNext()) {
                Cell cell = iterator.next();
                if (Arrays.equals(cell.tag, expectedHash)) {
                    // Reduce lifetime
                    cell.lifetime--;
                    if (cell.lifetime == 0)
                        iterator.remove();
                    return cell.ciphertext;
                }
            }
        }
        return null;
    }

    private List<Cell> bucketFor(int idx) {
        if (idx < 0 || idx >= n || Math.floorMod(idx, partitionCount) != partition) {
            return null;
        }
        return cells.get(idx);
    }
}

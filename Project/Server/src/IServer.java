import java.rmi.Remote;
import java.rmi.RemoteException;

public interface IServer extends Remote {
    int write(int idx, byte[] u, byte[] tag) throws RemoteException;
    byte[] get(int idx, byte[] tag) throws RemoteException ;
}

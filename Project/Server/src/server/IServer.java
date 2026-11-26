package server;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface IServer extends Remote {
    int partition() throws RemoteException;
    int partitionCount() throws RemoteException;
    int cellCount() throws RemoteException;
    int write(int idx, byte[] u, byte[] tag, int lifetime) throws RemoteException;
    byte[] get(int idx, byte[] tag) throws RemoteException;
}

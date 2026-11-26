package bump;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface IBump extends Remote {
    ContactInfo exchange(ContactInfo contactInfo) throws RemoteException;
}

package bump;

import server.ClusterConfig;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.concurrent.Exchanger;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class Bump extends UnicastRemoteObject implements IBump {
    private final Exchanger<ContactInfo> exchanger = new Exchanger<>();

    public Bump() throws RemoteException { super(Integer.getInteger("board.objectPort", 0)); }

    @Override
    public ContactInfo exchange(ContactInfo contactInfo) throws RemoteException {
        try {
            return exchanger.exchange(contactInfo, ClusterConfig.BUMP_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException("Interrupted while waiting for partner", e);
        } catch (TimeoutException e) {
            throw new RemoteException("No partner showed up in time", e);
        }
    }
}

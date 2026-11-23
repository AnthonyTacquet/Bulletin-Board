import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class ServerMain {
    public static void main(String[] args) {
        try {
            // create on port 1099
            Registry registry = LocateRegistry.createRegistry(1099);
            registry.rebind("ServerService", new Server(100));
        } catch (Exception e) {
            e.printStackTrace();
        }
        System.out.println("system is ready");
    }
}

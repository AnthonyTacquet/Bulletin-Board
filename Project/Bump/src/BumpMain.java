import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class BumpMain {
    public static void main(String[] args) {
        try {
            // create on port 1099
            Registry registry = LocateRegistry.createRegistry(1092);
            registry.rebind("BumpService", new Bump());
        } catch (Exception e) {
            e.printStackTrace();
        }
        System.out.println("system is ready");
    }
}
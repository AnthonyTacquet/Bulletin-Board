package bump;

import server.ClusterConfig;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class BumpMain {
    public static void main(String[] args) {
        try {
            Registry registry = LocateRegistry.createRegistry(ClusterConfig.BUMP_REGISTRY_PORT);
            registry.rebind(ClusterConfig.BUMP_BINDING, new Bump());
            System.out.printf("BumpService ready on port %d%n", ClusterConfig.BUMP_REGISTRY_PORT);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}

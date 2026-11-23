import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class ServerMain {
    public static void main(String[] args) {
        try {
            int partition = args.length > 0 ? Integer.parseInt(args[0]) : 0;
            int partitionCount = args.length > 1 ? Integer.parseInt(args[1]) : 1;
            int cellCount = args.length > 2 ? Integer.parseInt(args[2]) : 100;
            int registryPort = args.length > 3 ? Integer.parseInt(args[3]) : 1099;

            Registry registry = LocateRegistry.createRegistry(registryPort);
            registry.rebind("ServerService", new Server(cellCount, partition, partitionCount));
            System.out.printf("Partition %d/%d ready on port %d%n", partition, partitionCount, registryPort);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

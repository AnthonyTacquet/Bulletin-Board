import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.ExportException;

public class ServerMain {
    private static final int DEFAULT_PARTITION_COUNT = 3;
    private static final int DEFAULT_CELL_COUNT = 100;
    private static final int FIRST_REGISTRY_PORT = 1099;

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            startNextPartition();
            return;
        }

        int partition = Integer.parseInt(args[0]);
        int partitionCount = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_PARTITION_COUNT;
        int cellCount = args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_CELL_COUNT;
        int registryPort = args.length > 3 ? Integer.parseInt(args[3]) : FIRST_REGISTRY_PORT + partition;

        Registry registry = LocateRegistry.createRegistry(registryPort);
        registry.rebind("ServerService", new Server(cellCount, partition, partitionCount));
        System.out.printf("Partition %d/%d ready on port %d%n", partition, partitionCount, registryPort);
    }

    private static void startNextPartition() throws Exception {
        for (int partition = 0; partition < DEFAULT_PARTITION_COUNT; partition++) {
            int registryPort = FIRST_REGISTRY_PORT + partition;
            Registry registry;
            try {
                registry = LocateRegistry.createRegistry(registryPort);
            } catch (ExportException portInUse) {
                continue;
            }

            registry.rebind("ServerService",
                    new Server(DEFAULT_CELL_COUNT, partition, DEFAULT_PARTITION_COUNT));
            System.out.printf("Partition %d/%d ready on port %d%n",
                    partition, DEFAULT_PARTITION_COUNT, registryPort);
            return;
        }

        throw new IllegalStateException("All default partition ports 1099-1101 are already in use");
    }
}

package server;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.ExportException;

public class ServerMain {
    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            startNextPartition();
            return;
        }

        int partition = Integer.parseInt(args[0]);
        int partitionCount = args.length > 1 ? Integer.parseInt(args[1]) : ClusterConfig.DEFAULT_PARTITION_COUNT;
        int cellCount = args.length > 2 ? Integer.parseInt(args[2]) : ClusterConfig.DEFAULT_CELL_COUNT;
        int registryPort = args.length > 3 ? Integer.parseInt(args[3])
                : ClusterConfig.FIRST_REGISTRY_PORT + partition;

        Registry registry = LocateRegistry.createRegistry(registryPort);
        registry.rebind(ClusterConfig.SERVER_BINDING, new Server(cellCount, partition, partitionCount));
        System.out.printf("Partition %d/%d ready on port %d%n", partition+1, partitionCount, registryPort);
    }

    private static void startNextPartition() throws Exception {
        for (int partition = 0; partition < ClusterConfig.DEFAULT_PARTITION_COUNT; partition++) {
            int registryPort = ClusterConfig.FIRST_REGISTRY_PORT + partition;
            Registry registry;
            try {
                registry = LocateRegistry.createRegistry(registryPort);
            } catch (ExportException portInUse) {
                continue;
            }

            registry.rebind(ClusterConfig.SERVER_BINDING,
                    new Server(ClusterConfig.DEFAULT_CELL_COUNT, partition,
                            ClusterConfig.DEFAULT_PARTITION_COUNT));
            System.out.printf("Partition %d/%d ready on port %d%n",
                    partition, ClusterConfig.DEFAULT_PARTITION_COUNT, registryPort);
            return;
        }

        int lastPort = ClusterConfig.FIRST_REGISTRY_PORT + ClusterConfig.DEFAULT_PARTITION_COUNT - 1;
        throw new IllegalStateException("All default partition ports "
                + ClusterConfig.FIRST_REGISTRY_PORT + "-" + lastPort + " are already in use");
    }
}

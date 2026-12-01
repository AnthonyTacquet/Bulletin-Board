package server;

public final class ClusterConfig {
    public static final String DEFAULT_HOST = "localhost";
    public static final String SERVER_BINDING = "ServerService";
    public static final String BUMP_BINDING = "BumpService";
    public static final int DEFAULT_PARTITION_COUNT = 3;
    public static final int DEFAULT_CELL_COUNT = 100;
    public static final int FIRST_REGISTRY_PORT = 1099;
    public static final int BUMP_REGISTRY_PORT = 1092;
    public static final int BUMP_TIMEOUT_SECONDS = 60;

    private ClusterConfig() {}

    public static String defaultServerList() {
        StringBuilder servers = new StringBuilder();
        for (int partition = 0; partition < DEFAULT_PARTITION_COUNT; partition++) {
            if (partition > 0) {
                servers.append(',');
            }
            servers.append(DEFAULT_HOST).append(':').append(FIRST_REGISTRY_PORT + partition);
        }
        return servers.toString();
    }
}

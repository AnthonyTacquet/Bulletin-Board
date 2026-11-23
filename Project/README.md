# How to start
## Edit configuration
1. Make an application to start the BumpService, use BumpMain as Main class
2. Make a separate application configuration for each ServerService, use ServerMain as Main class, and set its program arguments as shown below. The partition argument is required so a server cannot silently start as partition 0.
3. Make an application to start the Client, enable "allow multiple instances"

# How it works
1. Start one ServerService for each partition. Pass each server its partition index, the total number of partitions, and the total number of cells. Registry ports default to `1099 + partition index`; for three partitions:
   - `ServerMain 0 3 100` (port 1099)
   - `ServerMain 1 3 100` (port 1100)
   - `ServerMain 2 3 100` (port 1101)
   You can pass a fourth argument to choose a different registry port.
   In IntelliJ, use a separate run configuration for each line. Running one configuration multiple times reuses its arguments and would start duplicate partition indexes.
2. Start the BumpService
3. Start clients with the comma-separated registry endpoints in partition order, followed by the cell count. For example: `Client localhost:1099,localhost:1100,localhost:1101 100`
4. Start two Clients
5. For each client choose a name, for example: Alice and Bob
6. For both enter 'lookup' so that they can exchange information with each other
7. Now you can send and receive message to and from each other

# Idea on how to make the partitions work
## Problem
We have multiple instances of the ServerService each having a different "partition"

Clients have to access the cell in a ServerService but should also access the correct "partition"

Cell `i` belongs to partition `i mod partitionCount`. Each server accepts writes and reads only for its own cells. The client routes each operation to that partition. The server list must be ordered by partition index.

The current servers keep data in memory. Restarting a server therefore does not restore its previous cells; persistence or replication is a separate feature.

-> Take a closer look at lab session 3?
